package com.petitmatin.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RoutineEntity::class,
        RoutineActionEntity::class,
        CompletionLogEntity::class,
        CompletionStepLogEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class PetitMatinDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun completionDao(): CompletionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `completion_step_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `completionLogId` INTEGER NOT NULL,
                        `actionTitle` TEXT NOT NULL,
                        `actionEmoji` TEXT NOT NULL,
                        `plannedDurationSeconds` INTEGER NOT NULL,
                        `actualDurationSeconds` INTEGER NOT NULL,
                        `wasSkipped` INTEGER NOT NULL,
                        `stepOrder` INTEGER NOT NULL,
                        FOREIGN KEY(`completionLogId`) REFERENCES `completion_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_completion_step_logs_completionLogId` ON `completion_step_logs` (`completionLogId`)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `routines` ADD COLUMN `moment` TEXT NOT NULL DEFAULT 'ANYTIME'",
                )
            }
        }

        @Volatile
        private var INSTANCE: PetitMatinDatabase? = null

        fun getInstance(context: Context): PetitMatinDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PetitMatinDatabase::class.java,
                    "petit_matin.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
