package com.petitmatin.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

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
)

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
)

data class RoutineWithActions(
    @Embedded val routine: RoutineEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "routineId",
    )
    val actions: List<RoutineActionEntity>,
) {
    val sortedActions: List<RoutineActionEntity>
        get() = actions.sortedBy { it.sortOrder }

    val enabledActions: List<RoutineActionEntity>
        get() = sortedActions.filter { it.isEnabled }

    val totalEnabledDurationSeconds: Int
        get() = enabledActions.sumOf { it.durationSeconds }
}
