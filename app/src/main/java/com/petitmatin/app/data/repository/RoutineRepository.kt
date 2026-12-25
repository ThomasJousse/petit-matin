package com.petitmatin.app.data.repository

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
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.model.CatalogAction
import com.petitmatin.app.timer.StepOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class RoutineRepository(
    private val routineDao: RoutineDao,
    private val customActionDao: CustomActionDao,
    private val completionDao: CompletionDao,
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

    fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> =
        completionDao.observeLogsForMonth(yearMonthPrefix)

    fun observeAllLogs(): Flow<List<CompletionLogEntity>> =
        completionDao.observeAllLogs()

    fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> =
        completionDao.observeAllLogsWithSteps()

    fun observeCustomActions(): Flow<List<CustomActionEntity>> =
        customActionDao.observeAll()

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
        date: LocalDate = LocalDate.now(),
        completedAtMillis: Long = System.currentTimeMillis(),
    ) {
        val log = CompletionLogEntity(
            routineId = routineId,
            routineName = routineName,
            routineEmoji = routineEmoji,
            completedDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE),
            completedAtMillis = completedAtMillis,
            totalDurationSeconds = totalDurationSeconds,
            completedStepsCount = completedStepsCount,
            totalStepsCount = totalStepsCount,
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
        completionDao.insertLogWithSteps(log, stepEntities)
    }

    suspend fun toggleHistoryStepSkipped(step: CompletionStepLogEntity) {
        completionDao.toggleStepSkippedAndRecount(step)
    }

    suspend fun deleteCompletionLog(logId: Long) {
        completionDao.deleteLogById(logId)
    }
}
