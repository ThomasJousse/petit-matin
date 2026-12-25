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
import com.petitmatin.app.data.model.ActionCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomActionSyncTest {

    private class FakeCustomActionDao : CustomActionDao {
        val items = mutableListOf<CustomActionEntity>()
        private var nextId = 1L
        override fun observeAll(): Flow<List<CustomActionEntity>> = MutableStateFlow(items)
        override suspend fun findByTitle(title: String): CustomActionEntity? =
            items.firstOrNull { it.title.trim().equals(title.trim(), ignoreCase = true) }
        override suspend fun insert(action: CustomActionEntity): Long {
            val id = if (action.id == 0L) nextId++ else action.id
            items.add(action.copy(id = id))
            return id
        }
        override suspend fun update(action: CustomActionEntity) {
            val idx = items.indexOfFirst { it.id == action.id }
            if (idx >= 0) items[idx] = action
        }
        override suspend fun delete(action: CustomActionEntity) {
            items.removeAll { it.id == action.id }
        }
    }

    private class FakeRoutineDao : RoutineDao {
        val renamedActions = mutableListOf<Triple<String, String, String>>()
        val renamedSubActions = mutableListOf<Triple<String, String, String>>()
        val existingActions = mutableListOf<RoutineActionEntity>()

        override fun observeRoutinesWithActions(): Flow<List<RoutineWithActions>> = MutableStateFlow(emptyList())
        override fun observeRoutineWithActions(routineId: Long): Flow<RoutineWithActions?> = MutableStateFlow(null)
        override suspend fun getRoutineWithActions(routineId: Long): RoutineWithActions? = null
        override suspend fun getAllRoutines(): List<RoutineEntity> = emptyList()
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
        val renamedStepLogs = mutableListOf<Triple<String, String, String>>()
        val renamedParentTitles = mutableListOf<Pair<String, String>>()

        override fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogs(): Flow<List<CompletionLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>> = MutableStateFlow(emptyList())
        override suspend fun insertLog(log: CompletionLogEntity): Long = 1L
        override suspend fun insertStepLogs(steps: List<CompletionStepLogEntity>) {}
        override suspend fun renameStepLogsByTitle(oldTitle: String, newTitle: String, newEmoji: String) {
            renamedStepLogs.add(Triple(oldTitle, newTitle, newEmoji))
        }
        override suspend fun renameStepLogParentTitles(oldTitle: String, newTitle: String) {
            renamedParentTitles.add(oldTitle to newTitle)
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
}
