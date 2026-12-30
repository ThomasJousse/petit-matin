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
import com.petitmatin.app.data.local.RoutineSubActionEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SessionCheckInTest {

    private class FakeCompletionDao : CompletionDao {
        val logs = mutableListOf<CompletionLogEntity>()
        private var nextLogId = 1L

        override fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> =
            MutableStateFlow(emptyList())

        override fun observeAllLogs(): Flow<List<CompletionLogEntity>> = MutableStateFlow(logs.toList())
        override fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> = MutableStateFlow(emptyList())
        override suspend fun getAllLogsWithSteps(): List<CompletionLogWithSteps> = emptyList()
        override suspend fun deleteAllStepLogs() {}
        override suspend fun deleteAllLogs() = logs.clear()
        override suspend fun insertLog(log: CompletionLogEntity): Long {
            val id = if (log.id == 0L) nextLogId++ else log.id
            logs.add(log.copy(id = id))
            return id
        }

        override suspend fun insertStepLogs(steps: List<CompletionStepLogEntity>) {}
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
        }
    }

    private class StubRoutineDao : RoutineDao {
        override fun observeRoutinesWithActions(): Flow<List<RoutineWithActions>> = MutableStateFlow(emptyList())
        override fun observeRoutineWithActions(routineId: Long): Flow<RoutineWithActions?> = MutableStateFlow(null)
        override suspend fun getRoutineWithActions(routineId: Long): RoutineWithActions? = null
        override suspend fun getAllRoutines(): List<RoutineEntity> = emptyList()
        override suspend fun getAllRoutinesWithActions(): List<RoutineWithActions> = emptyList()
        override suspend fun deleteAllSubActions() {}
        override suspend fun deleteAllActions() {}
        override suspend fun deleteAllRoutines() {}
        override suspend fun getRoutinesWithReminders(): List<RoutineEntity> = emptyList()
        override suspend fun getRoutineCount(): Int = 0
        override suspend fun insertRoutine(routine: RoutineEntity): Long = 1L
        override suspend fun updateRoutine(routine: RoutineEntity) {}
        override suspend fun deleteRoutine(routine: RoutineEntity) {}
        override suspend fun clearDefaultRoutines() {}
        override suspend fun markDefaultRoutine(routineId: Long) {}
        override suspend fun insertAction(action: RoutineActionEntity): Long = 1L
        override suspend fun insertActions(actions: List<RoutineActionEntity>) {}
        override suspend fun updateAction(action: RoutineActionEntity) {}
        override suspend fun updateActions(actions: List<RoutineActionEntity>) {}
        override suspend fun deleteAction(action: RoutineActionEntity) {}
        override suspend fun getMaxActionSortOrder(routineId: Long): Int = 0
        override suspend fun insertSubAction(subAction: RoutineSubActionEntity): Long = 1L
        override suspend fun insertSubActions(subActions: List<RoutineSubActionEntity>) {}
        override suspend fun deleteSubActionsForAction(actionId: Long) {}
        override suspend fun renameActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {}
        override suspend fun renameSubActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {}
        override suspend fun getAllRoutineActions(): List<RoutineActionEntity> = emptyList()
    }

    private class StubCustomActionDao : CustomActionDao {
        override fun observeAll(): Flow<List<CustomActionEntity>> = MutableStateFlow(emptyList())
        override suspend fun getAllIncludingDeleted(): List<CustomActionEntity> = emptyList()
        override suspend fun findByTitle(title: String): CustomActionEntity? = null
        override suspend fun insert(action: CustomActionEntity): Long = 1L
        override suspend fun insertAll(actions: List<CustomActionEntity>) {}
        override suspend fun update(action: CustomActionEntity) {}
        override suspend fun delete(action: CustomActionEntity) {}
        override suspend fun deleteAll() {}
    }

    @Test
    fun parsesValidAndInvalidMoodValuesSafely() {
        assertEquals(SessionMood.PEACEFUL, SessionMood.fromStored("PEACEFUL"))
        assertEquals(SessionMood.ENERGIZED, SessionMood.fromStored("  ENERGIZED  "))
        assertEquals(SessionMood.TIRED, SessionMood.fromStored("TIRED"))
        assertEquals(SessionMood.GENTLE, SessionMood.fromStored("GENTLE"))
        assertNull(SessionMood.fromStored(null))
        assertNull(SessionMood.fromStored(""))
        assertNull(SessionMood.fromStored("   "))
        assertNull(SessionMood.fromStored("UNKNOWN_MOOD"))
    }

    @Test
    fun sanitizesNoteByTrimmingNormalizingBlankToNullAndEnforcingMaxLength() {
        assertNull(SessionMood.sanitizeNote(null))
        assertNull(SessionMood.sanitizeNote(""))
        assertNull(SessionMood.sanitizeNote("   \n\t  "))
        assertEquals("Calme et reposée", SessionMood.sanitizeNote("  Calme et reposée \n"))

        val oversized = "a".repeat(SessionMood.MAX_NOTE_LENGTH + 50)
        val sanitized = SessionMood.sanitizeNote(oversized)
        assertEquals(SessionMood.MAX_NOTE_LENGTH, sanitized?.length)
    }

    @Test
    fun recordAndUpdateCompletionCheckInHandlesAddEditClearAndInvalidId() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)

        val logId = repo.recordCompletion(
            routineId = 1L,
            routineName = "Matin doux",
            routineEmoji = "☀️",
            totalDurationSeconds = 600,
            completedStepsCount = 3,
            totalStepsCount = 3,
            date = LocalDate.of(2026, 12, 29),
            completedAtMillis = 10_000L,
        )

        assertNull(completionDao.logs.single().mood)
        assertNull(completionDao.logs.single().note)

        // Add mood and note after completion
        repo.updateCompletionCheckIn(
            logId = logId,
            mood = SessionMood.PEACEFUL,
            note = "  Belle lumière ce matin ☀️  ",
        )
        assertEquals(SessionMood.PEACEFUL, completionDao.logs.single().sessionMood)
        assertEquals("Belle lumière ce matin ☀️", completionDao.logs.single().note)

        // Edit mood and keep note
        repo.updateCompletionCheckIn(
            logId = logId,
            mood = SessionMood.TIRED,
            note = "Un peu fatiguée mais contente de l'avoir fait",
        )
        assertEquals(SessionMood.TIRED, completionDao.logs.single().sessionMood)
        assertEquals("Un peu fatiguée mais contente de l'avoir fait", completionDao.logs.single().note)

        // Clear both
        repo.updateCompletionCheckIn(logId = logId, mood = null, note = "   ")
        assertNull(completionDao.logs.single().mood)
        assertNull(completionDao.logs.single().note)

        // Non-positive ID is safely ignored
        repo.updateCompletionCheckIn(logId = 0L, mood = SessionMood.ENERGIZED, note = "Ignoré")
        assertNull(completionDao.logs.single().mood)
    }
}
