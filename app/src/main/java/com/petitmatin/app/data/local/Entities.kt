package com.petitmatin.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class RoutineMoment(
    val label: String,
    val emoji: String,
) {
    MORNING("Matin", "☀️"),
    DAY("Journée", "🌤️"),
    EVENING("Soir", "🌙"),
    ANYTIME("Libre", "✨"),
    ;

    companion object {
        fun fromStored(value: String?): RoutineMoment {
            return entries.firstOrNull { it.name == value } ?: ANYTIME
        }
    }
}

enum class SessionMood(
    val label: String,
    val emoji: String,
) {
    PEACEFUL("Apaisé", "😌"),
    ENERGIZED("En forme", "🌟"),
    TIRED("Fatigué", "😴"),
    GENTLE("Doucement", "☁️"),
    ;

    companion object {
        const val MAX_NOTE_LENGTH = 280

        fun fromStored(value: String?): SessionMood? {
            if (value.isNullOrBlank()) return null
            val normalized = value.trim()
            return entries.firstOrNull { it.name == normalized }
        }

        fun sanitizeNote(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            return trimmed.take(MAX_NOTE_LENGTH)
        }
    }
}

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val emoji: String = "☀️",
    val isDefault: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 7,
    val reminderMinute: Int = 30,
    /** Bitmask for days of week: bit 0 = Monday .. bit 6 = Sunday. Default Mon-Fri (0b0011111 = 31). */
    val reminderDaysMask: Int = 31,
    val sortOrder: Int = 0,
    val moment: String = RoutineMoment.ANYTIME.name,
) {
    val routineMoment: RoutineMoment
        get() = RoutineMoment.fromStored(moment)
}

@Entity(
    tableName = "routine_actions",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["routineId"])],
)
data class RoutineActionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routineId: Long,
    val title: String,
    val emoji: String = "✨",
    val durationSeconds: Int,
    val note: String = "",
    val sortOrder: Int = 0,
    val isEnabled: Boolean = true,
)

@Entity(
    tableName = "routine_sub_actions",
    foreignKeys = [
        ForeignKey(
            entity = RoutineActionEntity::class,
            parentColumns = ["id"],
            childColumns = ["actionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["actionId"])],
)
data class RoutineSubActionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val actionId: Long,
    val title: String,
    val emoji: String = "✨",
    val sortOrder: Int = 0,
)

@Entity(tableName = "custom_actions")
data class CustomActionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val emoji: String = "✨",
    val defaultDurationSeconds: Int = 5 * 60,
    val note: String = "",
    /** ActionCategory.name */
    val category: String = "ESPRIT",
    val createdAtMillis: Long = System.currentTimeMillis(),
    /** Non-null for actions originally seeded from ActionCatalog; prevents re-seeding after edits or deletion. */
    val sourceBuiltInId: String? = null,
    /** Soft-delete tombstone so a deleted built-in action NEVER reappears on future app updates. */
    val isDeleted: Boolean = false,
)

@Entity(tableName = "completion_logs")
data class CompletionLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val routineId: Long,
    val routineName: String,
    val routineEmoji: String,
    /** ISO local date: YYYY-MM-DD */
    val completedDate: String,
    val completedAtMillis: Long,
    val totalDurationSeconds: Int,
    val completedStepsCount: Int,
    val totalStepsCount: Int,
    /** Optional SessionMood.name */
    val mood: String? = null,
    /** Optional short user note about the session */
    val note: String? = null,
) {
    val sessionMood: SessionMood?
        get() = SessionMood.fromStored(mood)
}

@Entity(
    tableName = "completion_step_logs",
    foreignKeys = [
        ForeignKey(
            entity = CompletionLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["completionLogId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["completionLogId"])],
)
data class CompletionStepLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val completionLogId: Long,
    val actionTitle: String,
    val actionEmoji: String,
    val plannedDurationSeconds: Int,
    val actualDurationSeconds: Int,
    val wasSkipped: Boolean,
    val stepOrder: Int,
    val isSubAction: Boolean = false,
    val parentActionTitle: String = "",
)

data class CompletionLogWithSteps(
    @Embedded val log: CompletionLogEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "completionLogId",
    )
    val steps: List<CompletionStepLogEntity>,
) {
    val sortedSteps: List<CompletionStepLogEntity>
        get() = steps.sortedBy { it.stepOrder }
}

data class RoutineActionWithSubActions(
    @Embedded val action: RoutineActionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "actionId",
    )
    val subActions: List<RoutineSubActionEntity>,
) {
    val sortedSubActions: List<RoutineSubActionEntity>
        get() = subActions.sortedBy { it.sortOrder }
}

data class RoutineWithActions(
    @Embedded val routine: RoutineEntity,
    @Relation(
        entity = RoutineActionEntity::class,
        parentColumn = "id",
        entityColumn = "routineId",
    )
    val actionsWithSubActions: List<RoutineActionWithSubActions>,
) {
    val sortedActionsWithSubActions: List<RoutineActionWithSubActions>
        get() = actionsWithSubActions.sortedBy { it.action.sortOrder }

    val enabledActionsWithSubActions: List<RoutineActionWithSubActions>
        get() = sortedActionsWithSubActions.filter { it.action.isEnabled }

    val sortedActions: List<RoutineActionEntity>
        get() = sortedActionsWithSubActions.map { it.action }

    val enabledActions: List<RoutineActionEntity>
        get() = enabledActionsWithSubActions.map { it.action }

    val totalEnabledDurationSeconds: Int
        get() = enabledActions.sumOf { it.durationSeconds }
}
