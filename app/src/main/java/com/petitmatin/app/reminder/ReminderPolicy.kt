package com.petitmatin.app.reminder

import com.petitmatin.app.data.local.RoutineEntity

enum class ReminderIntentKind {
    TRIGGER_REGULAR,
    TRIGGER_SNOOZE,
    SNOOZE_REQUEST,
    UNKNOWN,
}

data class ReminderReceiveDecision(
    val dismissCurrentNotification: Boolean = false,
    val showNotification: Boolean = false,
    val notificationIsSnoozed: Boolean = false,
    val rescheduleRegularAlarm: Boolean = false,
    val scheduleSnoozeAlarm: Boolean = false,
    val cancelRoutineAlarms: Boolean = false,
)

data class ReminderSyncPlan(
    val toSchedule: List<RoutineEntity>,
    val toCancelIds: List<Long>,
)

/**
 * Pure business logic for reminder firing, one-shot snooze, and vacation pause mode.
 * Kept free of Android framework dependencies so every branch is unit-tested on JVM.
 */
object ReminderPolicy {
    const val ACTION_TRIGGER_REMINDER = "com.petitmatin.app.reminder.ACTION_TRIGGER_REMINDER"
    const val ACTION_TRIGGER_SNOOZE = "com.petitmatin.app.reminder.ACTION_TRIGGER_SNOOZE"
    const val ACTION_SNOOZE_REMINDER = "com.petitmatin.app.reminder.ACTION_SNOOZE_REMINDER"

    fun classifyIntentAction(action: String?): ReminderIntentKind = when (action) {
        null, ACTION_TRIGGER_REMINDER -> ReminderIntentKind.TRIGGER_REGULAR
        ACTION_TRIGGER_SNOOZE -> ReminderIntentKind.TRIGGER_SNOOZE
        ACTION_SNOOZE_REMINDER -> ReminderIntentKind.SNOOZE_REQUEST
        else -> ReminderIntentKind.UNKNOWN
    }

    fun shouldScheduleRoutine(routine: RoutineEntity, remindersPaused: Boolean): Boolean =
        !remindersPaused && routine.reminderEnabled

    fun computeSyncPlan(
        routines: List<RoutineEntity>,
        remindersPaused: Boolean,
    ): ReminderSyncPlan {
        if (remindersPaused) {
            return ReminderSyncPlan(
                toSchedule = emptyList(),
                toCancelIds = routines.map { it.id },
            )
        }
        val (enabled, disabled) = routines.partition { it.reminderEnabled }
        return ReminderSyncPlan(
            toSchedule = enabled,
            toCancelIds = disabled.map { it.id },
        )
    }

    fun decideOnReceive(
        kind: ReminderIntentKind,
        routineExists: Boolean,
        routineReminderEnabled: Boolean,
        remindersPaused: Boolean,
    ): ReminderReceiveDecision {
        val canNotify = !remindersPaused && routineExists && routineReminderEnabled
        return when (kind) {
            ReminderIntentKind.UNKNOWN -> ReminderReceiveDecision()

            ReminderIntentKind.SNOOZE_REQUEST -> ReminderReceiveDecision(
                dismissCurrentNotification = true,
                scheduleSnoozeAlarm = canNotify,
            )

            ReminderIntentKind.TRIGGER_SNOOZE -> if (canNotify) {
                ReminderReceiveDecision(
                    showNotification = true,
                    notificationIsSnoozed = true,
                )
            } else {
                ReminderReceiveDecision(
                    cancelRoutineAlarms = true,
                )
            }

            ReminderIntentKind.TRIGGER_REGULAR -> if (canNotify) {
                ReminderReceiveDecision(
                    showNotification = true,
                    notificationIsSnoozed = false,
                    rescheduleRegularAlarm = true,
                )
            } else {
                ReminderReceiveDecision(
                    cancelRoutineAlarms = true,
                )
            }
        }
    }
}
