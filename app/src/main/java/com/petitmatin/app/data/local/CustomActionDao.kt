package com.petitmatin.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomActionDao {
    @Query("SELECT * FROM custom_actions WHERE isDeleted = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CustomActionEntity>>

    @Query("SELECT * FROM custom_actions")
    suspend fun getAllIncludingDeleted(): List<CustomActionEntity>

    @Query("SELECT * FROM custom_actions WHERE LOWER(TRIM(title)) = LOWER(TRIM(:title)) AND isDeleted = 0 LIMIT 1")
    suspend fun findByTitle(title: String): CustomActionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(action: CustomActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(actions: List<CustomActionEntity>)

    @Update
    suspend fun update(action: CustomActionEntity)

    @Delete
    suspend fun delete(action: CustomActionEntity)

    @Query("DELETE FROM custom_actions")
    suspend fun deleteAll()
}
