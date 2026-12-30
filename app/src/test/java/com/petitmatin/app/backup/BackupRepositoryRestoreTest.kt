package com.petitmatin.app.backup

import com.petitmatin.app.data.local.CompletionDao
import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.data.local.CustomActionDao
import com.petitmatin.app.data.local.CustomActionEntity
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineActionWithSubActions
import com.petitmatin.app.data.local.RoutineDao
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineSubActionEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.repository.RoutineRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRepositoryRestoreTest {

    private class InMemoryRoutineDao : RoutineDao {
        val routines = mutableListOf<RoutineEntity>()
        val actions = mutableListOf<RoutineActionEntity>()
        val subActions = mutableListOf<RoutineSubActionEntity>()
        private var nextRoutineId = 100L
        private var nextActionId = 200L
        private var nextSubId = 300L

        override fun observeRoutinesWithActions(): Flow<List<RoutineWithActions>> = MutableStateFlow(emptyList())
        override fun observeRoutineWithActions(routineId: Long): Flow<RoutineWithActions?> = MutableStateFlow(null)
        override suspend fun getRoutineWithActions(routineId: Long): RoutineWithActions? =
            getAllRoutinesWithActions().firstOrNull { it.routine.id == routineId }

        override suspend fun getAllRoutines(): List<RoutineEntity> =
            routines.sortedWith(compareByDescending<RoutineEntity> { it.isDefault }.thenBy { it.sortOrder }.thenBy { it.id })

        override suspend fun getAllRoutinesWithActions(): List<RoutineWithActions> =
            getAllRoutines().map { r ->
                val acts = actions.filter { it.routineId == r.id }.map { a ->
                    RoutineActionWithSubActions(
                        action = a,
                        subActions = subActions.filter { it.actionId == a.id },
                    )
                }
                RoutineWithActions(routine = r, actionsWithSubActions = acts)
            }

        override suspend fun deleteAllSubActions() = subActions.clear()
        override suspend fun deleteAllActions() = actions.clear()
        override suspend fun deleteAllRoutines() = routines.clear()
        override suspend fun getRoutinesWithReminders(): List<RoutineEntity> = routines.filter { it.reminderEnabled }
        override suspend fun getRoutineCount(): Int = routines.size
        override suspend fun insertRoutine(routine: RoutineEntity): Long {
            val id = if (routine.id == 0L) nextRoutineId++ else routine.id
            routines.add(routine.copy(id = id))
            return id
        }
        override suspend fun updateRoutine(routine: RoutineEntity) {}
        override suspend fun deleteRoutine(routine: RoutineEntity) {
            routines.removeAll { it.id == routine.id }
        }
        override suspend fun clearDefaultRoutines() {}
        override suspend fun markDefaultRoutine(routineId: Long) {}
        override suspend fun insertAction(action: RoutineActionEntity): Long {
            val id = if (action.id == 0L) nextActionId++ else action.id
            actions.add(action.copy(id = id))
            return id
        }
        override suspend fun insertActions(actions: List<RoutineActionEntity>) {
            actions.forEach { insertAction(it) }
        }
        override suspend fun updateAction(action: RoutineActionEntity) {}
        override suspend fun updateActions(actions: List<RoutineActionEntity>) {}
        override suspend fun deleteAction(action: RoutineActionEntity) {}
        override suspend fun getMaxActionSortOrder(routineId: Long): Int =
            actions.filter { it.routineId == routineId }.maxOfOrNull { it.sortOrder } ?: -1
        override suspend fun insertSubAction(subAction: RoutineSubActionEntity): Long {
            val id = if (subAction.id == 0L) nextSubId++ else subAction.id
            subActions.add(subAction.copy(id = id))
            return id
        }
        override suspend fun insertSubActions(subActions: List<RoutineSubActionEntity>) {
            subActions.forEach { insertSubAction(it) }
        }
        override suspend fun deleteSubActionsForAction(actionId: Long) {
            subActions.removeAll { it.actionId == actionId }
        }
        override suspend fun renameActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {}
        override suspend fun renameSubActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {}
        override suspend fun getAllRoutineActions(): List<RoutineActionEntity> = actions.toList()
    }

    private class InMemoryCustomActionDao : CustomActionDao {
        val items = mutableListOf<CustomActionEntity>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<CustomActionEntity>> =
            MutableStateFlow(items.filter { !it.isDeleted })
        override suspend fun getAllIncludingDeleted(): List<CustomActionEntity> = items.toList()
        override suspend fun findByTitle(title: String): CustomActionEntity? =
            items.firstOrNull { !it.isDeleted && it.title.trim().equals(title.trim(), ignoreCase = true) }
        override suspend fun insert(action: CustomActionEntity): Long {
            val id = if (action.id == 0L) nextId++ else action.id
            items.add(action.copy(id = id))
            return id
        }
        override suspend fun insertAll(actions: List<CustomActionEntity>) {
            actions.forEach { insert(it) }
        }
        override suspend fun update(action: CustomActionEntity) {
            val idx = items.indexOfFirst { it.id == action.id }
            if (idx >= 0) items[idx] = action
        }
        override suspend fun delete(action: CustomActionEntity) {
            items.removeAll { it.id == action.id }
        }
        override suspend fun deleteAll() = items.clear()
    }

    private class InMemoryCompletionDao : CompletionDao {
        val logs = mutableListOf<CompletionLogEntity>()
        val stepLogs = mutableListOf<CompletionStepLogEntity>()
        private var nextLogId = 500L
        private var nextStepId = 600L

        override fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> =
            MutableStateFlow(emptyList())
        override fun observeAllLogs(): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> = MutableStateFlow(emptyList())
        override suspend fun getAllLogsWithSteps(): List<CompletionLogWithSteps> =
            logs.sortedByDescending { it.completedAtMillis }.map { log ->
                CompletionLogWithSteps(
                    log = log,
                    steps = stepLogs.filter { it.completionLogId == log.id },
                )
            }
        override suspend fun deleteAllStepLogs() = stepLogs.clear()
        override suspend fun deleteAllLogs() = logs.clear()
        override suspend fun insertLog(log: CompletionLogEntity): Long {
            val id = if (log.id == 0L) nextLogId++ else log.id
            logs.add(log.copy(id = id))
            return id
        }
        override suspend fun insertStepLogs(steps: List<CompletionStepLogEntity>) {
            steps.forEach { step ->
                val id = if (step.id == 0L) nextStepId++ else step.id
                stepLogs.add(step.copy(id = id))
            }
        }
        override suspend fun renameStepLogsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {}
        override suspend fun renameStepLogParentTitles(oldTitle: String, newTitle: String) {}
        override suspend fun setStepSkipped(stepLogId: Long, wasSkipped: Boolean) {}
        override suspend fun countCompletedMainSteps(logId: Long): Int = 0
        override suspend fun updateCompletedStepsCount(logId: Long, completedStepsCount: Int) {}
        override suspend fun updateLogCheckIn(logId: Long, mood: String?, note: String?) {
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) logs[idx] = logs[idx].copy(mood = mood, note = note)
        }
        override suspend fun updateLogDate(logId: Long, completedDate: String) {
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) logs[idx] = logs[idx].copy(completedDate = completedDate)
        }
        override suspend fun deleteLogById(logId: Long) {
            logs.removeAll { it.id == logId }
            stepLogs.removeAll { it.completionLogId == logId }
        }
    }

    @Test
    fun exportAndRestoreReplacesDataAtomicallyRemapsIdsAndPreservesDeletedBuiltIns() = runTest {
        val routineDao = InMemoryRoutineDao()
        val customDao = InMemoryCustomActionDao()
        val completionDao = InMemoryCompletionDao()
        var transactionCalls = 0
        val repo = RoutineRepository(
            routineDao = routineDao,
            customActionDao = customDao,
            completionDao = completionDao,
            runInTransaction = { block ->
                transactionCalls++
                block()
            },
        )

        // Seed existing data that should be completely replaced by restore
        val oldRoutineId = routineDao.insertRoutine(RoutineEntity(name = "Ancienne routine", isDefault = true))
        routineDao.insertAction(RoutineActionEntity(routineId = oldRoutineId, title = "Ancienne étape", durationSeconds = 60))
        customDao.insert(CustomActionEntity(title = "Ancienne action", category = ActionCategory.ESPRIT.name))
        completionDao.insertLog(
            CompletionLogEntity(
                routineId = oldRoutineId,
                routineName = "Ancienne routine",
                routineEmoji = "☀️",
                completedDate = "2026-01-01",
                completedAtMillis = 100L,
                totalDurationSeconds = 60,
                completedStepsCount = 1,
                totalStepsCount = 1,
            ),
        )

        val backupRoutines = listOf(
            BackupRoutine(
                id = 7L,
                name = "Matin restauré",
                emoji = "🌅",
                isDefault = false, // none marked default -> first should be normalized to default
                reminderEnabled = true,
                reminderHour = 7,
                reminderMinute = 45,
                reminderDaysMask = 31,
                sortOrder = 0,
                moment = RoutineMoment.MORNING.name,
                actions = listOf(
                    BackupRoutineAction(
                        title = "Marche",
                        emoji = "🚶",
                        durationSeconds = 900,
                        note = "Au calme",
                        sortOrder = 0,
                        isEnabled = true,
                        subActions = listOf(
                            BackupRoutineSubAction(title = "Podcast", emoji = "🎧", sortOrder = 0),
                        ),
                    ),
                ),
            ),
            BackupRoutine(
                id = 8L,
                name = "Soir restauré",
                emoji = "🌙",
                isDefault = false,
                reminderEnabled = false,
                sortOrder = 1,
                moment = RoutineMoment.EVENING.name,
                actions = emptyList(),
            ),
        )
        val backupLibrary = listOf(
            BackupLibraryAction(
                title = "Faire son lit",
                emoji = "🛏️",
                defaultDurationSeconds = 120,
                category = ActionCategory.MAISON.name,
                sourceBuiltInId = "make_bed",
                isDeleted = true,
            ),
            BackupLibraryAction(
                title = "Matcha",
                emoji = "🍵",
                defaultDurationSeconds = 180,
                category = ActionCategory.HYDRATATION.name,
                sourceBuiltInId = null,
                isDeleted = false,
            ),
        )
        val backupLogs = listOf(
            BackupCompletionLog(
                routineId = 7L,
                routineName = "Matin restauré",
                routineEmoji = "🌅",
                completedDate = "2026-12-27",
                completedAtMillis = 9_999L,
                totalDurationSeconds = 900,
                completedStepsCount = 1,
                totalStepsCount = 1,
                mood = SessionMood.PEACEFUL.name,
                note = "  Matin calme et reposant  ",
                steps = listOf(
                    BackupCompletionStepLog(
                        actionTitle = "Marche",
                        actionEmoji = "🚶",
                        plannedDurationSeconds = 900,
                        actualDurationSeconds = 900,
                        wasSkipped = false,
                        stepOrder = 0,
                    ),
                ),
            ),
        )

        val restoredRoutines = repo.restoreBackupSnapshot(backupRoutines, backupLibrary, backupLogs)

        assertEquals(1, transactionCalls)
        assertEquals(2, restoredRoutines.size)
        assertTrue(restoredRoutines[0].isDefault)
        assertFalse(restoredRoutines[1].isDefault)
        assertTrue(restoredRoutines[0].reminderEnabled)
        assertEquals("Matin restauré", restoredRoutines[0].name)

        // Old data was wiped
        assertFalse(routineDao.routines.any { it.name == "Ancienne routine" })
        assertFalse(customDao.items.any { it.title == "Ancienne action" })
        assertFalse(completionDao.logs.any { it.routineName == "Ancienne routine" })

        // Completion log routineId was remapped from old backup id (7L) to new generated routine id
        val restoredLog = completionDao.logs.single()
        assertEquals(restoredRoutines[0].id, restoredLog.routineId)
        assertEquals(SessionMood.PEACEFUL, restoredLog.sessionMood)
        assertEquals("Matin calme et reposant", restoredLog.note)
        assertEquals(1, completionDao.stepLogs.size)
        assertEquals(restoredLog.id, completionDao.stepLogs.single().completionLogId)

        // Deleted built-in tombstone survives ensureBuiltInLibrarySeeded()
        repo.ensureBuiltInLibrarySeeded()
        assertFalse(customDao.items.filter { !it.isDeleted }.any { it.sourceBuiltInId == "make_bed" })
        assertTrue(customDao.items.any { it.sourceBuiltInId == "make_bed" && it.isDeleted })
        assertTrue(customDao.items.any { it.title == "Matcha" && !it.isDeleted })

        // Export snapshot reflects restored state cleanly
        val snapshot = repo.exportBackupSnapshot()
        assertEquals(2, snapshot.routines.size)
        assertEquals("Podcast", snapshot.routines.first().actions.single().subActions.single().title)
        assertEquals(1, snapshot.completionLogs.size)
        assertEquals(SessionMood.PEACEFUL.name, snapshot.completionLogs.single().mood)
        assertEquals("Matin calme et reposant", snapshot.completionLogs.single().note)
        assertTrue(snapshot.actionLibrary.any { it.sourceBuiltInId == "make_bed" && it.isDeleted })
    }
}
