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
