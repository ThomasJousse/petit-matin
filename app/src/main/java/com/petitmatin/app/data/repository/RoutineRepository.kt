package com.petitmatin.app.data.repository

import com.petitmatin.app.backup.BackupCompletionLog
import com.petitmatin.app.backup.BackupCompletionStepLog
import com.petitmatin.app.backup.BackupLibraryAction
import com.petitmatin.app.backup.BackupRoutine
import com.petitmatin.app.backup.BackupRoutineAction
import com.petitmatin.app.backup.BackupRoutineSubAction
import com.petitmatin.app.data.local.CompletionDao
import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.data.local.CustomActionDao
import com.petitmatin.app.data.local.CustomActionEntity
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineDao
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineSubActionEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.model.CatalogAction
import com.petitmatin.app.timer.StepOutcome
import com.petitmatin.app.util.SessionDatePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DatabaseBackupSnapshot(
    val routines: List<BackupRoutine>,
    val actionLibrary: List<BackupLibraryAction>,
    val completionLogs: List<BackupCompletionLog>,
)

class RoutineRepository(
    private val routineDao: RoutineDao,
    private val customActionDao: CustomActionDao,
    private val completionDao: CompletionDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
) {
    private val librarySeedMutex = Mutex()
    fun observeRoutines(): Flow<List<RoutineWithActions>> =
        routineDao.observeRoutinesWithActions()

    fun observeRoutine(routineId: Long): Flow<RoutineWithActions?> =
        routineDao.observeRoutineWithActions(routineId)

    suspend fun getRoutine(routineId: Long): RoutineWithActions? =
        routineDao.getRoutineWithActions(routineId)

    suspend fun getRoutinesWithReminders(): List<RoutineEntity> =
        routineDao.getRoutinesWithReminders()

    suspend fun getAllRoutines(): List<RoutineEntity> =
        routineDao.getAllRoutines()

    suspend fun getAllRoutineIds(): List<Long> =
        routineDao.getAllRoutines().map { it.id }

    suspend fun exportBackupSnapshot(): DatabaseBackupSnapshot {
        val routines = routineDao.getAllRoutinesWithActions().map { rwa ->
            BackupRoutine(
                id = rwa.routine.id,
                name = rwa.routine.name,
                emoji = rwa.routine.emoji,
                isDefault = rwa.routine.isDefault,
                reminderEnabled = rwa.routine.reminderEnabled,
                reminderHour = rwa.routine.reminderHour,
                reminderMinute = rwa.routine.reminderMinute,
                reminderDaysMask = rwa.routine.reminderDaysMask,
                sortOrder = rwa.routine.sortOrder,
                moment = rwa.routine.moment,
                actions = rwa.sortedActionsWithSubActions.map { act ->
                    BackupRoutineAction(
                        title = act.action.title,
                        emoji = act.action.emoji,
                        durationSeconds = act.action.durationSeconds,
                        note = act.action.note,
                        sortOrder = act.action.sortOrder,
                        isEnabled = act.action.isEnabled,
                        subActions = act.sortedSubActions.map { sub ->
                            BackupRoutineSubAction(
                                title = sub.title,
                                emoji = sub.emoji,
                                sortOrder = sub.sortOrder,
                            )
                        },
                    )
                },
            )
        }

        val actionLibrary = customActionDao.getAllIncludingDeleted().map { item ->
            BackupLibraryAction(
                title = item.title,
                emoji = item.emoji,
                defaultDurationSeconds = item.defaultDurationSeconds,
                note = item.note,
                category = item.category,
                createdAtMillis = item.createdAtMillis,
                sourceBuiltInId = item.sourceBuiltInId,
                isDeleted = item.isDeleted,
            )
        }

        val completionLogs = completionDao.getAllLogsWithSteps().map { logWithSteps ->
            BackupCompletionLog(
                routineId = logWithSteps.log.routineId,
                routineName = logWithSteps.log.routineName,
                routineEmoji = logWithSteps.log.routineEmoji,
                completedDate = logWithSteps.log.completedDate,
                completedAtMillis = logWithSteps.log.completedAtMillis,
                totalDurationSeconds = logWithSteps.log.totalDurationSeconds,
                completedStepsCount = logWithSteps.log.completedStepsCount,
                totalStepsCount = logWithSteps.log.totalStepsCount,
                mood = SessionMood.fromStored(logWithSteps.log.mood)?.name,
                note = SessionMood.sanitizeNote(logWithSteps.log.note),
                steps = logWithSteps.sortedSteps.map { step ->
                    BackupCompletionStepLog(
                        actionTitle = step.actionTitle,
                        actionEmoji = step.actionEmoji,
                        plannedDurationSeconds = step.plannedDurationSeconds,
                        actualDurationSeconds = step.actualDurationSeconds,
                        wasSkipped = step.wasSkipped,
                        stepOrder = step.stepOrder,
                        isSubAction = step.isSubAction,
                        parentActionTitle = step.parentActionTitle,
                    )
                },
            )
        }

        return DatabaseBackupSnapshot(
            routines = routines,
            actionLibrary = actionLibrary,
            completionLogs = completionLogs,
        )
    }

    /**
     * Atomically replaces all routines, steps, sub-actions, library actions (including tombstones),
     * and completion history with the provided backup snapshot.
     * Returns the newly inserted routines (with their generated IDs) for reminder rescheduling.
     */
    suspend fun restoreBackupSnapshot(
        routines: List<BackupRoutine>,
        actionLibrary: List<BackupLibraryAction>,
        completionLogs: List<BackupCompletionLog>,
    ): List<RoutineEntity> = librarySeedMutex.withLock {
        val insertedRoutines = mutableListOf<RoutineEntity>()
        runInTransaction {
            routineDao.deleteAllSubActions()
            routineDao.deleteAllActions()
            routineDao.deleteAllRoutines()
            customActionDao.deleteAll()
            completionDao.deleteAllStepLogs()
            completionDao.deleteAllLogs()

            val defaultIndex = routines.indexOfFirst { it.isDefault }
                .let { idx -> if (idx >= 0) idx else if (routines.isNotEmpty()) 0 else -1 }
            val routineIdMap = mutableMapOf<Long, Long>()

            routines.forEachIndexed { routineIdx, backupRoutine ->
                val entityToInsert = RoutineEntity(
                    id = 0L,
                    name = backupRoutine.name.trim().ifEmpty { "Ma routine" },
                    emoji = backupRoutine.emoji.ifBlank { "☀️" },
                    isDefault = routineIdx == defaultIndex,
                    reminderEnabled = backupRoutine.reminderEnabled,
                    reminderHour = backupRoutine.reminderHour.coerceIn(0, 23),
                    reminderMinute = backupRoutine.reminderMinute.coerceIn(0, 59),
                    reminderDaysMask = backupRoutine.reminderDaysMask and 0b1111111,
                    sortOrder = backupRoutine.sortOrder.coerceAtLeast(0),
                    moment = RoutineMoment.fromStored(backupRoutine.moment).name,
                )
                val newRoutineId = routineDao.insertRoutine(entityToInsert)
                insertedRoutines.add(entityToInsert.copy(id = newRoutineId))
                if (backupRoutine.id > 0L) {
                    routineIdMap[backupRoutine.id] = newRoutineId
                }

                backupRoutine.actions.forEachIndexed { actionIdx, backupAction ->
                    val newActionId = routineDao.insertAction(
                        RoutineActionEntity(
                            id = 0L,
                            routineId = newRoutineId,
                            title = backupAction.title.trim(),
                            emoji = backupAction.emoji.ifBlank { "✨" },
                            durationSeconds = backupAction.durationSeconds.coerceAtLeast(10),
                            note = backupAction.note.trim(),
                            sortOrder = backupAction.sortOrder.coerceAtLeast(0).let {
                                if (backupRoutine.actions.size > 1 && it == 0 && actionIdx > 0) actionIdx else it
                            },
                            isEnabled = backupAction.isEnabled,
                        ),
                    )
                    if (backupAction.subActions.isNotEmpty()) {
                        routineDao.insertSubActions(
                            backupAction.subActions.mapIndexed { subIdx, sub ->
                                RoutineSubActionEntity(
                                    id = 0L,
                                    actionId = newActionId,
                                    title = sub.title.trim(),
                                    emoji = sub.emoji.ifBlank { "✨" },
                                    sortOrder = sub.sortOrder.coerceAtLeast(0).let {
                                        if (backupAction.subActions.size > 1 && it == 0 && subIdx > 0) subIdx else it
                                    },
                                )
                            },
                        )
                    }
                }
            }

            if (actionLibrary.isNotEmpty()) {
                customActionDao.insertAll(
                    actionLibrary.map { item ->
                        CustomActionEntity(
                            id = 0L,
                            title = item.title.trim(),
                            emoji = item.emoji.ifBlank { "✨" },
                            defaultDurationSeconds = item.defaultDurationSeconds.coerceAtLeast(15),
                            note = item.note.trim(),
                            category = ActionCategory.entries
                                .firstOrNull { it.name == item.category }
                                ?.name
                                ?: ActionCategory.ESPRIT.name,
                            createdAtMillis = item.createdAtMillis.coerceAtLeast(0L),
                            sourceBuiltInId = item.sourceBuiltInId,
                            isDeleted = item.isDeleted,
                        )
                    },
                )
            }

            completionLogs.forEach { backupLog ->
                val mappedRoutineId = routineIdMap[backupLog.routineId] ?: backupLog.routineId
                val logEntity = CompletionLogEntity(
                    id = 0L,
                    routineId = mappedRoutineId,
                    routineName = backupLog.routineName.trim(),
                    routineEmoji = backupLog.routineEmoji.ifBlank { "☀️" },
                    completedDate = backupLog.completedDate,
                    completedAtMillis = backupLog.completedAtMillis.coerceAtLeast(0L),
                    totalDurationSeconds = backupLog.totalDurationSeconds.coerceAtLeast(0),
                    completedStepsCount = backupLog.completedStepsCount.coerceAtLeast(0),
                    totalStepsCount = backupLog.totalStepsCount.coerceAtLeast(0),
                    mood = SessionMood.fromStored(backupLog.mood)?.name,
                    note = SessionMood.sanitizeNote(backupLog.note),
                )
                val stepEntities = backupLog.steps.mapIndexed { idx, step ->
                    CompletionStepLogEntity(
                        id = 0L,
                        completionLogId = 0L,
                        actionTitle = step.actionTitle.trim(),
                        actionEmoji = step.actionEmoji.ifBlank { "✨" },
                        plannedDurationSeconds = step.plannedDurationSeconds.coerceAtLeast(0),
                        actualDurationSeconds = step.actualDurationSeconds.coerceAtLeast(0),
                        wasSkipped = step.wasSkipped,
                        stepOrder = step.stepOrder.coerceAtLeast(0).let {
                            if (backupLog.steps.size > 1 && it == 0 && idx > 0) idx else it
                        },
                        isSubAction = step.isSubAction,
                        parentActionTitle = step.parentActionTitle.trim(),
                    )
                }
                completionDao.insertLogWithSteps(logEntity, stepEntities)
            }
        }
        insertedRoutines
    }

    fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> =
        completionDao.observeLogsForMonth(yearMonthPrefix)

    fun observeAllLogs(): Flow<List<CompletionLogEntity>> =
        completionDao.observeAllLogs()

    fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> =
        completionDao.observeAllLogsWithSteps()

    fun observeCustomActions(): Flow<List<CustomActionEntity>> =
        customActionDao.observeAll()

    /**
     * Returns the normalized (trimmed, lowercase) titles of all currently active habits
     * across routines (actions + sub-actions) and the non-deleted action library.
     */
    suspend fun getActiveHabitKeys(): Set<String> {
        val routineTitles = routineDao.getAllRoutinesWithActions().flatMap { rwa ->
            rwa.actionsWithSubActions.flatMap { act ->
                buildList {
                    add(act.action.title)
                    act.subActions.forEach { add(it.title) }
                }
            }
        }
        val libraryTitles = customActionDao.getAllIncludingDeleted()
            .filter { !it.isDeleted }
            .map { it.title }
        return (routineTitles + libraryTitles)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    /**
     * Upserts a reusable custom action in the catalog (deduplicated case-insensitively by title).
     */
    suspend fun saveCustomActionToCatalog(
        title: String,
        emoji: String,
        defaultDurationSeconds: Int,
        note: String,
        category: ActionCategory,
    ) {
        val cleanedTitle = title.trim()
        if (cleanedTitle.isEmpty()) return
        val existing = customActionDao.findByTitle(cleanedTitle)
        if (existing != null) {
            customActionDao.update(
                existing.copy(
                    title = cleanedTitle,
                    emoji = emoji.ifEmpty { existing.emoji },
                    defaultDurationSeconds = defaultDurationSeconds.coerceAtLeast(15),
                    note = note.trim(),
                    category = category.name,
                ),
            )
        } else {
            customActionDao.insert(
                CustomActionEntity(
                    title = cleanedTitle,
                    emoji = emoji.ifEmpty { "✨" },
                    defaultDurationSeconds = defaultDurationSeconds.coerceAtLeast(15),
                    note = note.trim(),
                    category = category.name,
                ),
            )
        }
    }

    /**
     * Updates a custom action in the catalog AND synchronizes its title/emoji across
     * all routines, sub-actions, and past completion history so habit stats stay consistent.
     */
    suspend fun updateCustomActionAndSync(
        original: CustomActionEntity,
        newTitle: String,
        newEmoji: String,
        newDefaultDurationSeconds: Int,
        newNote: String,
        newCategory: ActionCategory,
    ) {
        val cleanedNewTitle = newTitle.trim().ifEmpty { original.title }
        val cleanedEmoji = newEmoji.ifEmpty { original.emoji }

        customActionDao.update(
            original.copy(
                title = cleanedNewTitle,
                emoji = cleanedEmoji,
                defaultDurationSeconds = newDefaultDurationSeconds.coerceAtLeast(15),
                note = newNote.trim(),
                category = newCategory.name,
            ),
        )

        if (!original.title.equals(cleanedNewTitle, ignoreCase = false) || original.emoji != cleanedEmoji) {
            routineDao.renameActionsByTitle(original.title, cleanedNewTitle, cleanedEmoji)
            routineDao.renameSubActionsByTitle(original.title, cleanedNewTitle, cleanedEmoji)
            completionDao.renameStepLogsByTitle(original.title, cleanedNewTitle, cleanedEmoji)
            completionDao.renameStepLogParentTitles(original.title, cleanedNewTitle)
        }
    }

    suspend fun deleteCustomActionFromCatalog(action: CustomActionEntity) {
        if (action.sourceBuiltInId != null) {
            // Soft-delete tombstone: ensures this built-in action NEVER reappears after an app update
            customActionDao.update(action.copy(isDeleted = true))
        } else {
            customActionDao.delete(action)
        }
    }

    /**
     * Ensures the persistent Room Action Library contains all built-in ideas that have NOT
     * already been added or deleted by the user. Safe to run on every app update:
     * - Never overwrites user edits.
     * - Never restores a deleted built-in action (thanks to isDeleted tombstone).
     * - Never removes user-created actions.
     */
    suspend fun ensureBuiltInLibrarySeeded() = librarySeedMutex.withLock {
        val existingAll = customActionDao.getAllIncludingDeleted()

        // Clean up any duplicate built-in rows created by an earlier startup race
        val byBuiltInId = existingAll
            .filter { it.sourceBuiltInId != null }
            .groupBy { it.sourceBuiltInId!! }
        for ((_, duplicates) in byBuiltInId) {
            if (duplicates.size > 1) {
                val sorted = duplicates.sortedWith(
                    compareByDescending<CustomActionEntity> { it.isDeleted }
                        .thenBy { it.id },
                )
                val keep = sorted.first()
                sorted.drop(1).forEach { extra ->
                    if (extra.id != keep.id) {
                        customActionDao.delete(extra)
                    }
                }
            }
        }

        val cleanedAll = customActionDao.getAllIncludingDeleted()
        val existingBuiltInIds = cleanedAll.mapNotNull { it.sourceBuiltInId }.toSet()
        val existingActiveTitles = cleanedAll
            .filter { !it.isDeleted }
            .map { it.title.trim().lowercase() }
            .toSet()

        val toInsert = ActionCatalog.items.mapNotNull { item ->
            if (item.id in existingBuiltInIds) return@mapNotNull null
            if (item.title.trim().lowercase() in existingActiveTitles) return@mapNotNull null
            CustomActionEntity(
                title = item.title,
                emoji = item.emoji,
                defaultDurationSeconds = item.defaultDurationSeconds,
                note = item.note,
                category = item.category.name,
                sourceBuiltInId = item.id,
                isDeleted = false,
            )
        }
        if (toInsert.isNotEmpty()) {
            customActionDao.insertAll(toInsert)
        }
    }

    /**
     * One-time backfill: imports any existing custom actions from existing routines that are not
     * already in the built-in catalog into custom_actions so users upgrading immediately see them.
     */
    suspend fun backfillExistingCustomActionsIfNeeded() {
        val builtInTitles = ActionCatalog.items.map { it.title.trim().lowercase() }.toSet()
        val existingRoutineActions = routineDao.getAllRoutineActions()
        for (act in existingRoutineActions) {
            val norm = act.title.trim().lowercase()
            if (norm.isEmpty() || norm in builtInTitles) continue
            if (customActionDao.findByTitle(act.title) == null) {
                customActionDao.insert(
                    CustomActionEntity(
                        title = act.title.trim(),
                        emoji = act.emoji,
                        defaultDurationSeconds = act.durationSeconds.coerceAtLeast(15),
                        note = act.note,
                        category = ActionCategory.ESPRIT.name,
                        sourceBuiltInId = null,
                        isDeleted = false,
                    ),
                )
            }
        }
    }

    suspend fun seedFromOnboarding(selectedActions: List<CatalogAction>) {
        if (routineDao.getRoutineCount() > 0) return

        val mainActions = selectedActions.ifEmpty {
            ActionCatalog.items.filter { it.id in setOf("water", "daylight", "stretch", "hot_drink", "skincare") }
        }

        val mainRoutineId = routineDao.insertRoutine(
            RoutineEntity(
                name = "Matin doux",
                emoji = "☀️",
                isDefault = true,
                reminderEnabled = false,
                reminderHour = 7,
                reminderMinute = 30,
                reminderDaysMask = 31, // Lun-Ven
                sortOrder = 0,
                moment = RoutineMoment.MORNING.name,
            ),
        )
        routineDao.insertActions(
            mainActions.mapIndexed { index, item ->
                RoutineActionEntity(
                    routineId = mainRoutineId,
                    title = item.title,
                    emoji = item.emoji,
                    durationSeconds = item.defaultDurationSeconds,
                    note = item.note,
                    sortOrder = index,
                    isEnabled = true,
                )
            },
        )

        // Also provide a cozy evening routine ready to customize
        val eveningId = routineDao.insertRoutine(
            RoutineEntity(
                name = "Soirée calme",
                emoji = "🌙",
                isDefault = false,
                reminderEnabled = false,
                reminderHour = 21,
                reminderMinute = 30,
                reminderDaysMask = 127,
                sortOrder = 1,
                moment = RoutineMoment.EVENING.name,
            ),
        )
        val eveningCatalog = listOf("herbal_tea", "evening_skincare", "prep_tomorrow", "read")
            .mapNotNull { id -> ActionCatalog.items.firstOrNull { it.id == id } }
        routineDao.insertActions(
            eveningCatalog.mapIndexed { index, item ->
                RoutineActionEntity(
                    routineId = eveningId,
                    title = item.title,
                    emoji = item.emoji,
                    durationSeconds = item.defaultDurationSeconds,
                    note = item.note,
                    sortOrder = index,
                    isEnabled = true,
                )
            },
        )
    }

    suspend fun createRoutine(
        name: String,
        emoji: String,
        moment: RoutineMoment = RoutineMoment.ANYTIME,
        setAsDefault: Boolean = false,
    ): Long {
        val count = routineDao.getRoutineCount()
        val isDef = setAsDefault || count == 0
        if (isDef) {
            routineDao.clearDefaultRoutines()
        }
        return routineDao.insertRoutine(
            RoutineEntity(
                name = name.trim().ifEmpty { "Ma routine" },
                emoji = emoji.ifEmpty { "✨" },
                isDefault = isDef,
                sortOrder = count,
                moment = moment.name,
            ),
        )
    }

    suspend fun updateRoutine(routine: RoutineEntity) {
        routineDao.updateRoutine(routine)
    }

    suspend fun setDefaultRoutine(routineId: Long) {
        routineDao.setDefaultRoutine(routineId)
    }

    suspend fun deleteRoutine(routine: RoutineEntity) {
        routineDao.deleteRoutine(routine)
        if (routine.isDefault) {
            val remaining = routineDao.getAllRoutines()
            remaining.firstOrNull()?.let { first ->
                routineDao.setDefaultRoutine(first.id)
            }
        }
    }

    suspend fun addAction(
        routineId: Long,
        title: String,
        emoji: String,
        durationSeconds: Int,
        note: String,
        subActions: List<Pair<String, String>> = emptyList(), // (emoji, title)
    ): Long {
        val nextOrder = routineDao.getMaxActionSortOrder(routineId) + 1
        val actionId = routineDao.insertAction(
            RoutineActionEntity(
                routineId = routineId,
                title = title.trim(),
                emoji = emoji.ifEmpty { "✨" },
                durationSeconds = durationSeconds.coerceAtLeast(10),
                note = note.trim(),
                sortOrder = nextOrder,
                isEnabled = true,
            ),
        )
        if (subActions.isNotEmpty()) {
            routineDao.replaceSubActionsForAction(
                actionId = actionId,
                subActions = subActions.mapIndexed { idx, (subEmoji, subTitle) ->
                    RoutineSubActionEntity(
                        actionId = actionId,
                        title = subTitle.trim(),
                        emoji = subEmoji.ifEmpty { "✨" },
                        sortOrder = idx,
                    )
                },
            )
        }
        return actionId
    }

    suspend fun updateAction(action: RoutineActionEntity) {
        routineDao.updateAction(action)
    }

    suspend fun updateActionWithSubActions(
        action: RoutineActionEntity,
        subActions: List<Pair<String, String>>,
    ) {
        routineDao.updateAction(action)
        routineDao.replaceSubActionsForAction(
            actionId = action.id,
            subActions = subActions.mapIndexed { idx, (subEmoji, subTitle) ->
                RoutineSubActionEntity(
                    actionId = action.id,
                    title = subTitle.trim(),
                    emoji = subEmoji.ifEmpty { "✨" },
                    sortOrder = idx,
                )
            },
        )
    }

    suspend fun deleteAction(action: RoutineActionEntity) {
        routineDao.deleteAction(action)
    }

    suspend fun reorderActions(actionsInNewOrder: List<RoutineActionEntity>) {
        val updated = actionsInNewOrder.mapIndexed { index, item ->
            item.copy(sortOrder = index)
        }
        routineDao.updateActions(updated)
    }

    suspend fun recordCompletion(
        routineId: Long,
        routineName: String,
        routineEmoji: String,
        totalDurationSeconds: Int,
        completedStepsCount: Int,
        totalStepsCount: Int,
        stepOutcomes: List<StepOutcome> = emptyList(),
        mood: SessionMood? = null,
        note: String? = null,
        date: LocalDate = LocalDate.now(),
        completedAtMillis: Long = System.currentTimeMillis(),
    ): Long {
        val log = CompletionLogEntity(
            routineId = routineId,
            routineName = routineName,
            routineEmoji = routineEmoji,
            completedDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE),
            completedAtMillis = completedAtMillis,
            totalDurationSeconds = totalDurationSeconds,
            completedStepsCount = completedStepsCount,
            totalStepsCount = totalStepsCount,
            mood = mood?.name,
            note = SessionMood.sanitizeNote(note),
        )
        val stepEntities = stepOutcomes.mapIndexed { index, outcome ->
            CompletionStepLogEntity(
                completionLogId = 0L,
                actionTitle = outcome.actionTitle,
                actionEmoji = outcome.actionEmoji,
                plannedDurationSeconds = outcome.plannedDurationSeconds,
                actualDurationSeconds = outcome.actualDurationSeconds,
                wasSkipped = outcome.wasSkipped,
                stepOrder = index,
                isSubAction = outcome.isSubAction,
                parentActionTitle = outcome.parentActionTitle,
            )
        }
        return completionDao.insertLogWithSteps(log, stepEntities)
    }

    /**
     * Records a routine completed manually ("without the timer") for [date], allowing the user
     * to mark specific main steps or sub-actions as skipped and optionally attach a mood and note.
     *
     * Returns the inserted log ID, or null if [date] is in the future or the routine has no enabled steps.
     */
    suspend fun recordManualCompletion(
        routineWithActions: RoutineWithActions,
        date: LocalDate = LocalDate.now(),
        skippedActionIds: Set<Long> = emptySet(),
        skippedSubActionIds: Set<Long> = emptySet(),
        mood: SessionMood? = null,
        note: String? = null,
        today: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        preserveActualTimestamp: Boolean = false,
    ): Long? {
        if (!SessionDatePolicy.isValidCompletionDate(date, today)) return null

        val enabledActions = routineWithActions.enabledActionsWithSubActions
        if (enabledActions.isEmpty()) return null

        val outcomes = mutableListOf<StepOutcome>()
        var completedMainCount = 0
        var totalDurationSeconds = 0

        for (actionWithSubs in enabledActions) {
            val action = actionWithSubs.action
            val plannedSeconds = action.durationSeconds.coerceAtLeast(0)
            val actionSkipped = action.id in skippedActionIds
            if (!actionSkipped) {
                completedMainCount += 1
                totalDurationSeconds += plannedSeconds
            }

            outcomes.add(
                StepOutcome(
                    actionTitle = action.title,
                    actionEmoji = action.emoji,
                    plannedDurationSeconds = plannedSeconds,
                    actualDurationSeconds = if (actionSkipped) 0 else plannedSeconds,
                    wasSkipped = actionSkipped,
                    isSubAction = false,
                    parentActionTitle = "",
                ),
            )

            for (sub in actionWithSubs.sortedSubActions) {
                val subSkipped = actionSkipped || (sub.id in skippedSubActionIds)
                outcomes.add(
                    StepOutcome(
                        actionTitle = sub.title,
                        actionEmoji = sub.emoji,
                        plannedDurationSeconds = 0,
                        actualDurationSeconds = 0,
                        wasSkipped = subSkipped,
                        isSubAction = true,
                        parentActionTitle = action.title,
                    ),
                )
            }
        }

        val routine = routineWithActions.routine
        val completedAtMillis = if (date == today || preserveActualTimestamp) {
            nowMillis
        } else {
            val fallbackTime = if (routine.reminderEnabled) {
                LocalTime.of(
                    routine.reminderHour.coerceIn(0, 23),
                    routine.reminderMinute.coerceIn(0, 59),
                )
            } else {
                when (routine.routineMoment) {
                    RoutineMoment.MORNING -> LocalTime.of(8, 30)
                    RoutineMoment.DAY -> LocalTime.of(13, 0)
                    RoutineMoment.EVENING -> LocalTime.of(21, 0)
                    RoutineMoment.ANYTIME -> LocalTime.of(12, 0)
                }
            }
            date.atTime(fallbackTime).atZone(zoneId).toInstant().toEpochMilli()
        }

        return recordCompletion(
            routineId = routine.id,
            routineName = routine.name,
            routineEmoji = routine.emoji,
            totalDurationSeconds = totalDurationSeconds,
            completedStepsCount = completedMainCount,
            totalStepsCount = enabledActions.size,
            stepOutcomes = outcomes,
            mood = mood,
            note = note,
            date = date,
            completedAtMillis = completedAtMillis,
        )
    }

    suspend fun updateCompletionCheckIn(
        logId: Long,
        mood: SessionMood?,
        note: String?,
    ) {
        if (logId <= 0L) return
        completionDao.updateLogCheckIn(
            logId = logId,
            mood = mood?.name,
            note = SessionMood.sanitizeNote(note),
        )
    }

    suspend fun updateCompletionDate(
        logId: Long,
        newDate: LocalDate,
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        if (logId <= 0L) return false
        if (!SessionDatePolicy.isValidCompletionDate(newDate, today)) return false
        completionDao.updateLogDate(
            logId = logId,
            completedDate = newDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
        )
        return true
    }

    suspend fun toggleHistoryStepSkipped(step: CompletionStepLogEntity) {
        completionDao.toggleStepSkippedAndRecount(step)
    }

    suspend fun deleteCompletionLog(logId: Long) {
        completionDao.deleteLogById(logId)
    }
}
