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
import com.petitmatin.app.data.local.RoutineSubActionEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.ActionCategory
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomActionSyncTest {

    private class FakeCustomActionDao : CustomActionDao {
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
        override suspend fun deleteAll() {
            items.clear()
        }
    }

    private class FakeRoutineDao : RoutineDao {
        val renamedActions = mutableListOf<Triple<String, String, String>>()
        val renamedSubActions = mutableListOf<Triple<String, String, String>>()
        val existingActions = mutableListOf<RoutineActionEntity>()
        val routinesWithActions = mutableListOf<RoutineWithActions>()

        override fun observeRoutinesWithActions(): Flow<List<RoutineWithActions>> = MutableStateFlow(routinesWithActions)
        override fun observeRoutineWithActions(routineId: Long): Flow<RoutineWithActions?> = MutableStateFlow(null)
        override suspend fun getRoutineWithActions(routineId: Long): RoutineWithActions? = null
        override suspend fun getAllRoutines(): List<RoutineEntity> = routinesWithActions.map { it.routine }
        override suspend fun getAllRoutinesWithActions(): List<RoutineWithActions> = routinesWithActions.toList()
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
        override suspend fun renameActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {
            renamedActions.add(Triple(oldTitle, newTitle, newEmoji))
        }
        override suspend fun renameSubActionsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {
            renamedSubActions.add(Triple(oldTitle, newTitle, newEmoji))
        }
        override suspend fun getAllRoutineActions(): List<RoutineActionEntity> = existingActions
    }

    private class FakeCompletionDao : CompletionDao {
        val logs = mutableListOf<CompletionLogEntity>()
        val stepLogs = mutableListOf<CompletionStepLogEntity>()
        val renamedStepLogs = mutableListOf<Triple<String, String, String>>()
        val renamedParentTitles = mutableListOf<Pair<String, String>>()
        private var nextLogId = 1L
        private var nextStepId = 1L

        override fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogs(): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> = MutableStateFlow(emptyList())
        override suspend fun getAllLogsWithSteps(): List<CompletionLogWithSteps> = emptyList()
        override suspend fun deleteAllStepLogs() {
            stepLogs.clear()
        }
        override suspend fun deleteAllLogs() {
            logs.clear()
        }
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
        override suspend fun renameStepLogsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {
            renamedStepLogs.add(Triple(oldTitle, newTitle, newEmoji))
        }
        override suspend fun renameStepLogParentTitles(oldTitle: String, newTitle: String) {
            renamedParentTitles.add(oldTitle to newTitle)
        }
        override suspend fun setStepSkipped(stepLogId: Long, wasSkipped: Boolean) {
            val idx = stepLogs.indexOfFirst { it.id == stepLogId }
            if (idx >= 0) stepLogs[idx] = stepLogs[idx].copy(wasSkipped = wasSkipped)
        }
        override suspend fun countCompletedMainSteps(logId: Long): Int =
            stepLogs.count { it.completionLogId == logId && !it.isSubAction && !it.wasSkipped }
        override suspend fun updateCompletedStepsCount(logId: Long, completedStepsCount: Int) {
            val idx = logs.indexOfFirst { it.id == logId }
            if (idx >= 0) logs[idx] = logs[idx].copy(completedStepsCount = completedStepsCount)
        }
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
    fun deduplicatesCaseInsensitivelyAndSyncsRenameEverywhere() = runTest {
        val routineDao = FakeRoutineDao()
        val customDao = FakeCustomActionDao()
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(routineDao, customDao, completionDao)

        repo.saveCustomActionToCatalog("Boire un matcha", "🍵", 180, "", ActionCategory.HYDRATATION)
        repo.saveCustomActionToCatalog("  boire un matcha ", "🧋", 240, "Avec lait d'avoine", ActionCategory.HYDRATATION)
        assertEquals(1, customDao.items.size)
        assertEquals("🧋", customDao.items.first().emoji)
        assertEquals(240, customDao.items.first().defaultDurationSeconds)

        val saved = customDao.items.first()
        repo.updateCustomActionAndSync(
            original = saved,
            newTitle = "Matcha glacé",
            newEmoji = "🍵",
            newDefaultDurationSeconds = 300,
            newNote = "",
            newCategory = ActionCategory.HYDRATATION,
        )

        assertEquals("Matcha glacé", customDao.items.first().title)
        assertEquals(listOf(Triple("boire un matcha", "Matcha glacé", "🍵")), routineDao.renamedActions)
        assertEquals(listOf(Triple("boire un matcha", "Matcha glacé", "🍵")), routineDao.renamedSubActions)
        assertEquals(listOf(Triple("boire un matcha", "Matcha glacé", "🍵")), completionDao.renamedStepLogs)
        assertEquals(listOf("boire un matcha" to "Matcha glacé"), completionDao.renamedParentTitles)
    }

    @Test
    fun backfillImportsOnlyNonBuiltInActions() = runTest {
        val routineDao = FakeRoutineDao().apply {
            existingActions.add(RoutineActionEntity(1, 1, "Boire un grand verre d'eau", "💧", 60))
            existingActions.add(RoutineActionEntity(2, 1, "Câlin au chat", "🐱", 180))
        }
        val customDao = FakeCustomActionDao()
        val repo = RoutineRepository(routineDao, customDao, FakeCompletionDao())

        repo.backfillExistingCustomActionsIfNeeded()
        assertEquals(1, customDao.items.size)
        assertEquals("Câlin au chat", customDao.items.first().title)
    }

    @Test
    fun deletedBuiltInNeverReappearsAndCustomEditsSurviveUpdateSeed() = runTest {
        val customDao = FakeCustomActionDao()
        val repo = RoutineRepository(FakeRoutineDao(), customDao, FakeCompletionDao())

        // Initial seed
        repo.ensureBuiltInLibrarySeeded()
        val initialActiveCount = customDao.items.count { !it.isDeleted }
        assertTrue(initialActiveCount >= 25)

        // Delete a built-in action ("Faire son lit")
        val makeBed = customDao.items.first { it.sourceBuiltInId == "make_bed" }
        repo.deleteCustomActionFromCatalog(makeBed)
        assertFalse(customDao.items.filter { !it.isDeleted }.any { it.sourceBuiltInId == "make_bed" })

        // Edit a built-in action ("water")
        val water = customDao.items.first { it.sourceBuiltInId == "water" }
        repo.updateCustomActionAndSync(water, "Ma grande gourde d'eau", "💧", 120, "", ActionCategory.HYDRATATION)

        // Create a user custom action
        repo.saveCustomActionToCatalog("Câlin au chat", "🐱", 180, "", ActionCategory.MAISON)

        // Simulate future app update running seed again
        repo.ensureBuiltInLibrarySeeded()

        val activeAfterUpdate = customDao.items.filter { !it.isDeleted }
        // Deleted built-in did NOT come back
        assertFalse(activeAfterUpdate.any { it.sourceBuiltInId == "make_bed" })
        // Edited built-in kept user's title and did NOT duplicate original "Boire un grand verre d'eau"
        assertTrue(activeAfterUpdate.any { it.title == "Ma grande gourde d'eau" })
        assertFalse(activeAfterUpdate.any { it.title == "Boire un grand verre d'eau" })
        // User's custom action is still preserved
        assertTrue(activeAfterUpdate.any { it.title == "Câlin au chat" })
        assertEquals(initialActiveCount, activeAfterUpdate.size) // -1 deleted +1 custom
    }

    @Test
    fun historyStepToggleRecountsMainStepsAndDeleteRemovesSession() = runTest {
        val completionDao = FakeCompletionDao()
        val repo = RoutineRepository(FakeRoutineDao(), FakeCustomActionDao(), completionDao)

        val logId = completionDao.insertLog(
            CompletionLogEntity(
                routineId = 1L,
                routineName = "Matin doux",
                routineEmoji = "☀️",
                completedDate = "2026-12-25",
                completedAtMillis = 1000L,
                totalDurationSeconds = 600,
                completedStepsCount = 2,
                totalStepsCount = 2,
            ),
        )
        completionDao.insertStepLogs(
            listOf(
                CompletionStepLogEntity(
                    completionLogId = logId,
                    actionTitle = "Boire un verre d'eau",
                    actionEmoji = "💧",
                    plannedDurationSeconds = 60,
                    actualDurationSeconds = 60,
                    wasSkipped = false,
                    stepOrder = 0,
                    isSubAction = false,
                ),
                CompletionStepLogEntity(
                    completionLogId = logId,
                    actionTitle = "Marche sur tapis",
                    actionEmoji = "🚶‍♀️",
                    plannedDurationSeconds = 540,
                    actualDurationSeconds = 540,
                    wasSkipped = false,
                    stepOrder = 1,
                    isSubAction = false,
                ),
                CompletionStepLogEntity(
                    completionLogId = logId,
                    actionTitle = "Lire un livre",
                    actionEmoji = "📖",
                    plannedDurationSeconds = 0,
                    actualDurationSeconds = 0,
                    wasSkipped = false,
                    stepOrder = 2,
                    isSubAction = true,
                    parentActionTitle = "Marche sur tapis",
                ),
            ),
        )

        // Toggle main step from Fait -> Passée: completedStepsCount drops from 2 to 1
        repo.toggleHistoryStepSkipped(completionDao.stepLogs[0])
        assertTrue(completionDao.stepLogs[0].wasSkipped)
        assertEquals(1, completionDao.logs.first().completedStepsCount)

        // Toggle sub-action from Fait -> Passée: main completedStepsCount stays 1
        repo.toggleHistoryStepSkipped(completionDao.stepLogs[2])
        assertTrue(completionDao.stepLogs[2].wasSkipped)
        assertEquals(1, completionDao.logs.first().completedStepsCount)

        // Toggle main step back Passée -> Fait: completedStepsCount returns to 2
        repo.toggleHistoryStepSkipped(completionDao.stepLogs[0])
        assertFalse(completionDao.stepLogs[0].wasSkipped)
        assertEquals(2, completionDao.logs.first().completedStepsCount)

        // Delete session removes log and its steps
        repo.deleteCompletionLog(logId)
        assertTrue(completionDao.logs.isEmpty())
        assertTrue(completionDao.stepLogs.isEmpty())
    }

    @Test
    fun concurrentSeedingProducesNoDuplicatesAndCleansLegacyDuplicates() = runTest {
        val customDao = FakeCustomActionDao()
        val repo = RoutineRepository(FakeRoutineDao(), customDao, FakeCompletionDao())

        // Simulate two parallel callers racing on app startup
        listOf(
            async { repo.ensureBuiltInLibrarySeeded() },
            async { repo.ensureBuiltInLibrarySeeded() },
        ).awaitAll()

        assertEquals(ActionCatalog.items.size, customDao.items.size)

        // Simulate duplicate rows from an earlier build (including one deleted tombstone)
        val water = customDao.items.first { it.sourceBuiltInId == "water" }
        customDao.insert(water.copy(id = 0L, isDeleted = true))
        assertEquals(ActionCatalog.items.size + 1, customDao.items.size)

        repo.ensureBuiltInLibrarySeeded()
        val waterRows = customDao.items.filter { it.sourceBuiltInId == "water" }
        assertEquals(1, waterRows.size)
        assertTrue(waterRows.first().isDeleted)
    }

    @Test
    fun activeHabitKeysReflectsLibraryAndRoutineAdditionsAndRemovals() = runTest {
        val routineDao = FakeRoutineDao().apply {
            routinesWithActions.add(
                RoutineWithActions(
                    routine = RoutineEntity(id = 1L, name = "Matin doux", emoji = "☀️"),
                    actionsWithSubActions = listOf(
                        RoutineActionWithSubActions(
                            action = RoutineActionEntity(id = 10L, routineId = 1L, title = "Marche sur tapis", emoji = "🚶", durationSeconds = 900),
                            subActions = listOf(
                                RoutineSubActionEntity(id = 100L, actionId = 10L, title = "Podcast inspirant", emoji = "🎧"),
                            ),
                        ),
                    ),
                ),
            )
        }
        val customDao = FakeCustomActionDao()
        val repo = RoutineRepository(routineDao, customDao, FakeCompletionDao())

        repo.saveCustomActionToCatalog("Lire quelques pages", "📖", 600, "", ActionCategory.ESPRIT)
        val builtIn = CustomActionEntity(
            id = 0L,
            title = "Faire son lit",
            emoji = "🛏️",
            defaultDurationSeconds = 120,
            category = ActionCategory.MAISON.name,
            sourceBuiltInId = "make_bed",
            isDeleted = false,
        )
        val builtInId = customDao.insert(builtIn)

        val keysBefore = repo.getActiveHabitKeys()
        assertEquals(
            setOf("marche sur tapis", "podcast inspirant", "lire quelques pages", "faire son lit"),
            keysBefore,
        )

        // Soft-delete built-in from library and remove routine
        repo.deleteCustomActionFromCatalog(builtIn.copy(id = builtInId))
        routineDao.routinesWithActions.clear()

        val keysAfter = repo.getActiveHabitKeys()
        assertEquals(setOf("lire quelques pages"), keysAfter)
    }
}
