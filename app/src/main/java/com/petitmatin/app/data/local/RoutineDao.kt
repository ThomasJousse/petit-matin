package com.petitmatin.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routines ORDER BY isDefault DESC, sortOrder ASC, id ASC")
    fun observeRoutinesWithActions(): Flow<List<RoutineWithActions>>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :routineId")
    fun observeRoutineWithActions(routineId: Long): Flow<RoutineWithActions?>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :routineId")
    suspend fun getRoutineWithActions(routineId: Long): RoutineWithActions?

    @Query("SELECT * FROM routines ORDER BY isDefault DESC, sortOrder ASC, id ASC")
    suspend fun getAllRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routines WHERE reminderEnabled = 1")
    suspend fun getRoutinesWithReminders(): List<RoutineEntity>

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun getRoutineCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(routine: RoutineEntity)

    @Delete
    suspend fun deleteRoutine(routine: RoutineEntity)

    @Query("UPDATE routines SET isDefault = 0")
    suspend fun clearDefaultRoutines()

    @Query("UPDATE routines SET isDefault = 1 WHERE id = :routineId")
    suspend fun markDefaultRoutine(routineId: Long)

    @Transaction
    suspend fun setDefaultRoutine(routineId: Long) {
        clearDefaultRoutines()
        markDefaultRoutine(routineId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAction(action: RoutineActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActions(actions: List<RoutineActionEntity>)

    @Update
    suspend fun updateAction(action: RoutineActionEntity)

    @Update
    suspend fun updateActions(actions: List<RoutineActionEntity>)

    @Delete
    suspend fun deleteAction(action: RoutineActionEntity)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM routine_actions WHERE routineId = :routineId")
    suspend fun getMaxActionSortOrder(routineId: Long): Int
}
