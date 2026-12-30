package com.petitmatin.app.data.repository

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
import com.petitmatin.app.history.HabitAnalyticsCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ManualCompletionRepositoryTest {

    private class FakeCompletionDao : CompletionDao {
        val logs = mutableListOf<CompletionLogEntity>()
        val stepLogs = mutableListOf<CompletionStepLogEntity>()
        private var nextLogId = 1L
        private var nextStepId = 1L

        override fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> =
            MutableStateFlow(emptyList())

        override fun observeAllLogs(): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())

        override fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> =
            MutableStateFlow(getAllLogsWithStepsSnapshot())

        override suspend fun getAllLogsWithSteps(): List<CompletionLogWithSteps> =
            getAllLogsWithStepsSnapshot()

        fun getAllLogsWithStepsSnapshot(): List<CompletionLogWithSteps> =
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
        override suspend fun countCompletedMainSteps(logId: Long): Int =
            stepLogs.count { it.completionLogId == logId && !it.isSubAction && !it.wasSkipped }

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

    private fun sampleRoutine(
        moment: RoutineMoment = RoutineMoment.MORNING,
        reminderEnabled: Boolean = false,
        reminderHour: Int = 7,
        reminderMinute: Int = 45,
    ): RoutineWithActions {
        val routine = RoutineEntity(
            id = 42L,
            name = "Matin doux",
            emoji = "☀️",
            moment = moment.name,
            reminderEnabled = reminderEnabled,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
        )
        return RoutineWithActions(
            routine = routine,
            actionsWithSubActions = listOf(
                RoutineActionWithSubActions(
                    action = RoutineActionEntity(
                        id = 10L,
                        routineId = 42L,
                        title = "Boire un verre d'eau",
                        emoji = "💧",
                        durationSeconds = 60,
                        sortOrder = 0,
                        isEnabled = true,
                    ),
                    subActions = emptyList(),
                ),
                RoutineActionWithSubActions(
                    action = RoutineActionEntity(
                        id = 11L,
                        routineId = 42L,
                        title = "Marche sur tapis",
                        emoji = "🚶‍♀️",
                        durationSeconds = 600,
                        sortOrder = 1,
                        isEnabled = true,
                    ),
                    subActions = listOf(
                        RoutineSubActionEntity(
                            id = 101L,
                            actionId = 11L,
                            title = "Lire un livre",
                            emoji = "📖",
                            sortOrder = 1,
                        ),
                        RoutineSubActionEntity(
                            id = 100L,
                            actionId = 11L,
                            title = "Écouter un podcast",
                            emoji = "🎧",
                            sortOrder = 0,
                        ),
                    ),
                ),
                RoutineActionWithSubActions(
                    action = RoutineActionEntity(
                        id = 12L,
                        routineId = 42L,
                        title = "Étirements",
                        emoji = "🧘",
                        durationSeconds = 300,
                        sortOrder = 2,
                        isEnabled = true,
                    ),
                    subActions = emptyList(),
                ),
                RoutineActionWithSubActions(
                    action = RoutineActionEntity(
                        id = 13L,
                        routineId = 42L,
                        title = "Action désactivée",
                        emoji = "⏸️",
                        durationSeconds = 120,
                        sortOrder = 3,
                        isEnabled = false,
                    ),
                    subActions = emptyList(),
                ),
            ),
        )
    }

    @Test
    fun recordsAllEnabledStepsAndSortedSubActionsForToday() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val today = LocalDate.of(2026, 12, 29)
        val nowMillis = 1_798_542_000_000L

        val logId = repo.recordManualCompletion(
            routineWithActions = sampleRoutine(),
            date = today,
            today = today,
            nowMillis = nowMillis,
            zoneId = ZoneId.of("Europe/Paris"),
        )

        assertNotNull(logId)
        assertEquals(1, completionDao.logs.size)
        val log = completionDao.logs.first()
        assertEquals(42L, log.routineId)
        assertEquals("Matin doux", log.routineName)
        assertEquals("☀️", log.routineEmoji)
        assertEquals("2026-12-29", log.completedDate)
        assertEquals(nowMillis, log.completedAtMillis)
        assertEquals(3, log.completedStepsCount)
        assertEquals(3, log.totalStepsCount)
        assertEquals(960, log.totalDurationSeconds)

        // 3 enabled main steps + 2 sub-actions = 5 step logs (disabled action excluded)
        assertEquals(5, completionDao.stepLogs.size)
        assertEquals(
            listOf(
                "Boire un verre d'eau",
                "Marche sur tapis",
                "Écouter un podcast",
                "Lire un livre",
                "Étirements",
            ),
            completionDao.stepLogs.sortedBy { it.stepOrder }.map { it.actionTitle },
        )
        assertTrue(completionDao.stepLogs.none { it.wasSkipped })
        val subLogs = completionDao.stepLogs.filter { it.isSubAction }
        assertEquals(2, subLogs.size)
        assertTrue(subLogs.all { it.parentActionTitle == "Marche sur tapis" && it.plannedDurationSeconds == 0 })
    }

    @Test
    fun recordsSkippedMainStepsCascadingToSubActionsAndIndividualSkippedSubActions() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val today = LocalDate.of(2026, 12, 29)

        // Case 1: Skip a single sub-action (101 = "Lire un livre") and a standalone main step (12 = "Étirements")
        repo.recordManualCompletion(
            routineWithActions = sampleRoutine(),
            date = today,
            skippedActionIds = setOf(12L),
            skippedSubActionIds = setOf(101L),
            today = today,
            nowMillis = 1_000_000L,
        )

        val log = completionDao.logs.first()
        assertEquals(2, log.completedStepsCount)
        assertEquals(3, log.totalStepsCount)
        assertEquals(660, log.totalDurationSeconds) // 60 + 600 (Étirements skipped)

        val byTitle = completionDao.stepLogs.associateBy { it.actionTitle }
        assertFalse(byTitle.getValue("Boire un verre d'eau").wasSkipped)
        assertEquals(60, byTitle.getValue("Boire un verre d'eau").actualDurationSeconds)
        assertFalse(byTitle.getValue("Marche sur tapis").wasSkipped)
        assertFalse(byTitle.getValue("Écouter un podcast").wasSkipped)
        assertTrue(byTitle.getValue("Lire un livre").wasSkipped)
        assertTrue(byTitle.getValue("Étirements").wasSkipped)
        assertEquals(0, byTitle.getValue("Étirements").actualDurationSeconds)

        // Verify habit analytics picks up completed vs skipped accurately
        val insights = HabitAnalyticsCalculator.computeHabitInsights(
            logs = completionDao.getAllLogsWithStepsSnapshot(),
            today = today,
        ).associateBy { it.title }
        assertTrue(insights.getValue("Boire un verre d'eau").strengthPercent > 0)
        assertEquals(1, insights.getValue("Écouter un podcast").completedCount)
        assertEquals(1, insights.getValue("Lire un livre").skippedCount)
        assertEquals(0, insights.getValue("Étirements").completedCount)
        assertEquals(1, insights.getValue("Étirements").skippedCount)

        // Case 2: Skipping parent main step (11 = "Marche sur tapis") cascades to all its sub-actions
        completionDao.deleteAllStepLogs()
        completionDao.deleteAllLogs()
        repo.recordManualCompletion(
            routineWithActions = sampleRoutine(),
            date = today,
            skippedActionIds = setOf(11L),
            skippedSubActionIds = emptySet(),
            today = today,
            nowMillis = 2_000_000L,
        )
        val byTitle2 = completionDao.stepLogs.associateBy { it.actionTitle }
        assertTrue(byTitle2.getValue("Marche sur tapis").wasSkipped)
        assertTrue(byTitle2.getValue("Écouter un podcast").wasSkipped)
        assertTrue(byTitle2.getValue("Lire un livre").wasSkipped)
        assertEquals(2, completionDao.logs.first().completedStepsCount)
        assertEquals(360, completionDao.logs.first().totalDurationSeconds)
    }

    @Test
    fun pastDateUsesCoherentTimestampFromReminderOrRoutineMoment() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val zone = ZoneId.of("Europe/Paris")
        val today = LocalDate.of(2026, 12, 29)
        val pastDate = LocalDate.of(2026, 12, 24)

        // With reminder enabled -> uses reminderHour:reminderMinute on pastDate
        repo.recordManualCompletion(
            routineWithActions = sampleRoutine(reminderEnabled = true, reminderHour = 7, reminderMinute = 15),
            date = pastDate,
            today = today,
            zoneId = zone,
        )
        val reminderLog = completionDao.logs.last()
        assertEquals("2026-12-24", reminderLog.completedDate)
        val reminderLocalTime = Instant.ofEpochMilli(reminderLog.completedAtMillis).atZone(zone).toLocalTime()
        assertEquals(LocalTime.of(7, 15), reminderLocalTime)

        // Without reminder -> evening moment falls back to 21:00 on pastDate
        repo.recordManualCompletion(
            routineWithActions = sampleRoutine(moment = RoutineMoment.EVENING, reminderEnabled = false),
            date = pastDate,
            today = today,
            zoneId = zone,
        )
        val eveningLog = completionDao.logs.last()
        val eveningLocalTime = Instant.ofEpochMilli(eveningLog.completedAtMillis).atZone(zone).toLocalTime()
        assertEquals(LocalTime.of(21, 0), eveningLocalTime)
    }

    @Test
    fun rejectsFutureDateAndRoutineWithNoEnabledActions() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val today = LocalDate.of(2026, 12, 29)

        val futureResult = repo.recordManualCompletion(
            routineWithActions = sampleRoutine(),
            date = today.plusDays(1),
            today = today,
        )
        assertNull(futureResult)
        assertTrue(completionDao.logs.isEmpty())

        val emptyRoutine = RoutineWithActions(
            routine = RoutineEntity(id = 99L, name = "Vide", emoji = "✨"),
            actionsWithSubActions = listOf(
                RoutineActionWithSubActions(
                    action = RoutineActionEntity(
                        id = 1L,
                        routineId = 99L,
                        title = "Off",
                        emoji = "⏸️",
                        durationSeconds = 60,
                        isEnabled = false,
                    ),
                    subActions = emptyList(),
                ),
            ),
        )
        val emptyResult = repo.recordManualCompletion(
            routineWithActions = emptyRoutine,
            date = today,
            today = today,
        )
        assertNull(emptyResult)
        assertTrue(completionDao.logs.isEmpty())
    }

    @Test
    fun manualCompletionStoresOptionalMoodAndSanitizedNoteAndSupportsLaterEdit() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val today = LocalDate.of(2026, 12, 29)

        val logId = repo.recordManualCompletion(
            routineWithActions = sampleRoutine(),
            date = today,
            mood = SessionMood.GENTLE,
            note = "  Fait tranquillement après le petit déjeuner  ",
            today = today,
            nowMillis = 1_500_000L,
        )

        assertNotNull(logId)
        val inserted = completionDao.logs.single()
        assertEquals(SessionMood.GENTLE, inserted.sessionMood)
        assertEquals("Fait tranquillement après le petit déjeuner", inserted.note)

        repo.updateCompletionCheckIn(
            logId = inserted.id,
            mood = SessionMood.ENERGIZED,
            note = "   ",
        )
        val updated = completionDao.logs.single()
        assertEquals(SessionMood.ENERGIZED, updated.sessionMood)
        assertNull(updated.note)
    }

    @Test
    fun lateNightManualCompletionPreservesActualTimestampWhenRequested() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val zone = ZoneId.of("Europe/Paris")
        val today = LocalDate.of(2026, 12, 30)
        val yesterday = LocalDate.of(2026, 12, 29)
        val zeroThirtyMillis = today.atTime(0, 30).atZone(zone).toInstant().toEpochMilli()

        val logId = repo.recordManualCompletion(
            routineWithActions = sampleRoutine(moment = RoutineMoment.EVENING),
            date = yesterday,
            today = today,
            nowMillis = zeroThirtyMillis,
            zoneId = zone,
            preserveActualTimestamp = true,
        )

        assertNotNull(logId)
        val log = completionDao.logs.single()
        assertEquals("2026-12-29", log.completedDate)
        assertEquals(zeroThirtyMillis, log.completedAtMillis)
    }

    @Test
    fun updateCompletionDateMovesLogToValidPastDateAndRejectsFutureOrInvalidId() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(StubRoutineDao(), StubCustomActionDao(), completionDao)
        val today = LocalDate.of(2026, 12, 30)
        val yesterday = LocalDate.of(2026, 12, 29)
        val originalMillis = 1_798_587_000_000L

        val logId = repo.recordManualCompletion(
            routineWithActions = sampleRoutine(moment = RoutineMoment.EVENING),
            date = today,
            mood = SessionMood.PEACEFUL,
            note = "Routine du soir à 00h30",
            today = today,
            nowMillis = originalMillis,
        )!!

        // Future date is rejected
        val futureMoved = repo.updateCompletionDate(
            logId = logId,
            newDate = today.plusDays(1),
            today = today,
        )
        assertFalse(futureMoved)
        assertEquals("2026-12-30", completionDao.logs.single().completedDate)

        // Non-positive ID is rejected
        assertFalse(repo.updateCompletionDate(logId = 0L, newDate = yesterday, today = today))

        // Valid move to yesterday updates completedDate while preserving timestamp, check-in, and steps
        val moved = repo.updateCompletionDate(
            logId = logId,
            newDate = yesterday,
            today = today,
        )
        assertTrue(moved)
        val updated = completionDao.logs.single()
        assertEquals("2026-12-29", updated.completedDate)
        assertEquals(originalMillis, updated.completedAtMillis)
        assertEquals(SessionMood.PEACEFUL, updated.sessionMood)
        assertEquals("Routine du soir à 00h30", updated.note)
        assertEquals(5, completionDao.stepLogs.size)
    }
}
