package com.petitmatin.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RoutineEntity::class,
        RoutineActionEntity::class,
        CompletionLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PetitMatinDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun completionDao(): CompletionDao

    companion object {
        @Volatile
        private var INSTANCE: PetitMatinDatabase? = null

        fun getInstance(context: Context): PetitMatinDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PetitMatinDatabase::class.java,
                    "petit_matin.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
