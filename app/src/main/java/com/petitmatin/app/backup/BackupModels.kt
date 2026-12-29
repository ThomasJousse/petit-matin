package com.petitmatin.app.backup

import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.ThemeMode

const val BACKUP_FORMAT_ID = "cocon-backup"
const val BACKUP_SCHEMA_VERSION = 4
const val MAX_SUPPORTED_BACKUP_SCHEMA_VERSION = 4
const val MAX_BACKUP_FILE_BYTES = 10 * 1024 * 1024 // 10 MB

data class BackupDocument(
    val format: String = BACKUP_FORMAT_ID,
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val appVersion: String,
    val routines: List<BackupRoutine>,
    val actionLibrary: List<BackupLibraryAction>,
    val completionLogs: List<BackupCompletionLog>,
    val preferences: BackupPreferences,
)

data class BackupRoutine(
    val id: Long = 0L,
    val name: String,
    val emoji: String = "☀️",
    val isDefault: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 30,
    val reminderDaysMask: Int = 31,
    val sortOrder: Int = 0,
    val moment: String = RoutineMoment.ANYTIME.name,
    val actions: List<BackupRoutineAction> = emptyList(),
)

data class BackupRoutineAction(
    val title: String,
    val emoji: String = "✨",
    val durationSeconds: Int,
    val note: String = "",
    val sortOrder: Int = 0,
    val isEnabled: Boolean = true,
    val subActions: List<BackupRoutineSubAction> = emptyList(),
)

data class BackupRoutineSubAction(
    val title: String,
    val emoji: String = "✨",
    val sortOrder: Int = 0,
)

data class BackupLibraryAction(
    val title: String,
    val emoji: String = "✨",
    val defaultDurationSeconds: Int = 5 * 60,
    val note: String = "",
    val category: String = ActionCategory.ESPRIT.name,
    val createdAtMillis: Long = 0L,
    val sourceBuiltInId: String? = null,
    val isDeleted: Boolean = false,
)

data class BackupCompletionLog(
    val routineId: Long = 0L,
    val routineName: String,
    val routineEmoji: String,
    /** ISO local date: YYYY-MM-DD */
    val completedDate: String,
    val completedAtMillis: Long,
    val totalDurationSeconds: Int,
    val completedStepsCount: Int,
    val totalStepsCount: Int,
    val mood: String? = null,
    val note: String? = null,
    val steps: List<BackupCompletionStepLog> = emptyList(),
)

data class BackupCompletionStepLog(
    val actionTitle: String,
    val actionEmoji: String,
    val plannedDurationSeconds: Int,
    val actualDurationSeconds: Int,
    val wasSkipped: Boolean,
    val stepOrder: Int,
    val isSubAction: Boolean = false,
    val parentActionTitle: String = "",
)

data class BackupPreferences(
    val onboardingDone: Boolean = true,
    val autoAdvance: Boolean = false,
    val keepScreenOn: Boolean = true,
    val chimeSound: String = ChimeSound.CARILLON.name,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val colorPalette: String = AppColorPalette.AUBE_PECHE.name,
    val priorityHabits: List<String> = emptyList(),
    val remindersPaused: Boolean = false,
)

data class BackupSummary(
    val exportedAtMillis: Long,
    val appVersion: String,
    val routinesCount: Int,
    val routineStepsCount: Int,
    val libraryActionsCount: Int,
    val deletedBuiltInCount: Int,
    val completionLogsCount: Int,
    val activeRemindersCount: Int,
    val priorityHabitsCount: Int,
)

enum class BackupErrorReason {
    EMPTY_INPUT,
    FILE_TOO_LARGE,
    INVALID_JSON,
    INVALID_FORMAT,
    UNSUPPORTED_VERSION,
    MISSING_REQUIRED_FIELD,
    INVALID_DATA,
    IO_ERROR,
}

sealed interface BackupParseResult {
    data class Success(
        val document: BackupDocument,
        val summary: BackupSummary,
    ) : BackupParseResult

    data class Error(
        val reason: BackupErrorReason,
        val userMessage: String,
    ) : BackupParseResult
}

sealed interface BackupActionResult {
    data class Success(val message: String) : BackupActionResult
    data class Error(val message: String) : BackupActionResult
}
