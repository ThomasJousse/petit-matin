package com.petitmatin.app.data.repository

import com.petitmatin.app.data.local.CompletionDao
import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineDao
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineSubActionEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.CatalogAction
import com.petitmatin.app.timer.StepOutcome
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class RoutineRepository(
    private val routineDao: RoutineDao,
    private val completionDao: CompletionDao,
) {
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
}
