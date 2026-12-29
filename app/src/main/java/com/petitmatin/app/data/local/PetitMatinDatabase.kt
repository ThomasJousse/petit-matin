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
        RoutineSubActionEntity::class,
        CustomActionEntity::class,
        CompletionLogEntity::class,
        CompletionStepLogEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class PetitMatinDatabase : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun customActionDao(): CustomActionDao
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routine_sub_actions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `actionId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        FOREIGN KEY(`actionId`) REFERENCES `routine_actions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_routine_sub_actions_actionId` ON `routine_sub_actions` (`actionId`)",
                )
                db.execSQL(
                    "ALTER TABLE `completion_step_logs` ADD COLUMN `isSubAction` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `completion_step_logs` ADD COLUMN `parentActionTitle` TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_actions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `defaultDurationSeconds` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `custom_actions` ADD COLUMN `sourceBuiltInId` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `custom_actions` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `completion_logs` ADD COLUMN `mood` TEXT DEFAULT NULL",
                )
                db.execSQL(
                    "ALTER TABLE `completion_logs` ADD COLUMN `note` TEXT DEFAULT NULL",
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
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
