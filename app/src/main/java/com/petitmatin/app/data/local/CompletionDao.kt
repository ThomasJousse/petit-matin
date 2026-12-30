package com.petitmatin.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CompletionDao {
    @Query("SELECT * FROM completion_logs WHERE completedDate LIKE :yearMonthPrefix || '%' ORDER BY completedAtMillis DESC")
    fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>>

    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    fun observeAllLogs(): Flow<List<CompletionLogEntity>>

    @Transaction
    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    fun observeAllLogsWithSteps(): Flow<List<CompletionLogWithSteps>>

    @Transaction
    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    suspend fun getAllLogsWithSteps(): List<CompletionLogWithSteps>

    @Query("DELETE FROM completion_step_logs")
    suspend fun deleteAllStepLogs()

    @Query("DELETE FROM completion_logs")
    suspend fun deleteAllLogs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CompletionLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStepLogs(steps: List<CompletionStepLogEntity>)

    @Query(
        "UPDATE completion_step_logs SET actionTitle = :newTitle, actionEmoji = :newEmoji WHERE LOWER(TRIM(actionTitle)) = LOWER(TRIM(:oldTitle))",
    )
    suspend fun renameStepLogsByTitle(oldTitle: String, newTitle: String, newEmoji: String)

    @Query(
        "UPDATE completion_step_logs SET parentActionTitle = :newTitle WHERE LOWER(TRIM(parentActionTitle)) = LOWER(TRIM(:oldTitle))",
    )
    suspend fun renameStepLogParentTitles(oldTitle: String, newTitle: String)

    @Query("UPDATE completion_step_logs SET wasSkipped = :wasSkipped WHERE id = :stepLogId")
    suspend fun setStepSkipped(stepLogId: Long, wasSkipped: Boolean)

    @Query(
        "SELECT COUNT(*) FROM completion_step_logs WHERE completionLogId = :logId AND isSubAction = 0 AND wasSkipped = 0",
    )
    suspend fun countCompletedMainSteps(logId: Long): Int

    @Query("UPDATE completion_logs SET completedStepsCount = :completedStepsCount WHERE id = :logId")
    suspend fun updateCompletedStepsCount(logId: Long, completedStepsCount: Int)

    @Query("UPDATE completion_logs SET mood = :mood, note = :note WHERE id = :logId")
    suspend fun updateLogCheckIn(logId: Long, mood: String?, note: String?)

    @Query("UPDATE completion_logs SET completedDate = :completedDate WHERE id = :logId")
    suspend fun updateLogDate(logId: Long, completedDate: String)

    @Query("DELETE FROM completion_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)

    @Transaction
    suspend fun toggleStepSkippedAndRecount(step: CompletionStepLogEntity) {
        setStepSkipped(step.id, !step.wasSkipped)
        if (!step.isSubAction) {
            val completedCount = countCompletedMainSteps(step.completionLogId)
            updateCompletedStepsCount(step.completionLogId, completedCount)
        }
    }

    @Transaction
    suspend fun insertLogWithSteps(
        log: CompletionLogEntity,
        steps: List<CompletionStepLogEntity>,
    ): Long {
        val logId = insertLog(log)
        if (steps.isNotEmpty()) {
            insertStepLogs(steps.map { it.copy(completionLogId = logId) })
        }
        return logId
    }
}
