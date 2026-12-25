package com.petitmatin.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CompletionDao {
    @Query("SELECT * FROM completion_logs WHERE completedDate LIKE :yearMonthPrefix || '%' ORDER BY completedAtMillis DESC")
    fun observeLogsForMonth(yearMonthPrefix: String): Flow<List<CompletionLogEntity>>

    @Query("SELECT * FROM completion_logs ORDER BY completedAtMillis DESC")
    fun observeAllLogs(): Flow<List<CompletionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CompletionLogEntity): Long
}
