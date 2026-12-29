package com.petitmatin.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.timer.NotificationHelper
import java.time.DayOfWeek
import java.time.ZonedDateTime

object ReminderTimeCalculator {
    const val DEFAULT_SNOOZE_MINUTES = 15

    /**
     * Bit 0 = Monday .. Bit 6 = Sunday.
     */
    fun isDayEnabled(daysMask: Int, dayOfWeek: DayOfWeek): Boolean {
        val bitIndex = dayOfWeek.value - 1 // DayOfWeek.MONDAY.value == 1
        return (daysMask and (1 shl bitIndex)) != 0
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        daysMask: Int,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): Long? {
        if ((daysMask and 0b1111111) == 0) return null
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        for (dayOffset in 0L..7L) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset)
            if (!isDayEnabled(daysMask, candidateDate.dayOfWeek)) continue
            val candidate = candidateDate
                .atTime(safeHour, safeMinute)
                .atZone(now.zone)
            if (candidate.isAfter(now)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun computeSnoozeTriggerMillis(
        nowMillis: Long,
        snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    ): Long {
        val safeMinutes = snoozeMinutes.coerceAtLeast(1)
        return nowMillis + safeMinutes * 60_000L
    }

    fun computeSnoozeTriggerMillis(
        now: ZonedDateTime,
        snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    ): Long = computeSnoozeTriggerMillis(now.toInstant().toEpochMilli(), snoozeMinutes)
}

class ReminderScheduler(private val context: Context) {
    companion object {
        private const val TAG = "ReminderScheduler"
        private const val REGULAR_ALARM_REQUEST_BASE = 3000
        private const val SNOOZE_ALARM_REQUEST_BASE = 4000
    }

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleForRoutine(routine: RoutineEntity, remindersPaused: Boolean = false) {
        cancelRegularAlarm(routine.id)
        if (!ReminderPolicy.shouldScheduleRoutine(routine, remindersPaused)) {
            cancelSnoozeForRoutine(routine.id)
            NotificationHelper.cancelMorningReminder(context, routine.id)
            return
        }

        val triggerAtMillis = ReminderTimeCalculator.computeNextTriggerMillis(
            hour = routine.reminderHour,
            minute = routine.reminderMinute,
            daysMask = routine.reminderDaysMask,
        ) ?: return

        val pending = buildRegularPendingIntent(routine.id, routine.name, routine.emoji)
        scheduleAlarmAt(triggerAtMillis, pending)
    }

    fun scheduleSnoozeForRoutine(
        routineId: Long,
        routineName: String,
        routineEmoji: String,
        snoozeMinutes: Int = ReminderTimeCalculator.DEFAULT_SNOOZE_MINUTES,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? {
        if (routineId <= 0L) return null
        cancelSnoozeForRoutine(routineId)

        val triggerAtMillis = ReminderTimeCalculator.computeSnoozeTriggerMillis(
            nowMillis = nowMillis,
            snoozeMinutes = snoozeMinutes,
        )
        val pending = buildSnoozeFirePendingIntent(routineId, routineName, routineEmoji)
        scheduleAlarmAt(triggerAtMillis, pending)
        return triggerAtMillis
    }

    fun cancelSnoozeForRoutine(routineId: Long) {
        val pending = buildSnoozeFirePendingIntent(routineId, "", "☀️")
        alarmManager.cancel(pending)
        pending.cancel()
    }

    fun cancelForRoutine(routineId: Long) {
        cancelRegularAlarm(routineId)
        cancelSnoozeForRoutine(routineId)
        NotificationHelper.cancelMorningReminder(context, routineId)
    }

    fun syncAllRoutines(routines: List<RoutineEntity>, remindersPaused: Boolean) {
        val plan = ReminderPolicy.computeSyncPlan(routines, remindersPaused)
        plan.toCancelIds.forEach { routineId ->
            cancelForRoutine(routineId)
        }
        plan.toSchedule.forEach { routine ->
            scheduleForRoutine(routine, remindersPaused = false)
        }
    }

    private fun cancelRegularAlarm(routineId: Long) {
        val regularPending = buildRegularPendingIntent(routineId, "", "☀️")
        alarmManager.cancel(regularPending)
        regularPending.cancel()

        // Also cancel any legacy PendingIntent scheduled without an explicit Intent action
        val legacyPending = buildLegacyRegularPendingIntent(routineId)
        alarmManager.cancel(legacyPending)
        legacyPending.cancel()
    }

    private fun scheduleAlarmAt(triggerAtMillis: Long, pending: PendingIntent) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        }.onFailure { e ->
            Log.w(TAG, "Unable to schedule reminder alarm", e)
        }
    }

    private fun buildRegularPendingIntent(routineId: Long, routineName: String, routineEmoji: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderPolicy.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_NAME, routineName)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_EMOJI, routineEmoji)
        }
        return PendingIntent.getBroadcast(
            context,
            REGULAR_ALARM_REQUEST_BASE + routineId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildLegacyRegularPendingIntent(routineId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_NAME, "")
            putExtra(ReminderReceiver.EXTRA_ROUTINE_EMOJI, "☀️")
        }
        return PendingIntent.getBroadcast(
            context,
            REGULAR_ALARM_REQUEST_BASE + routineId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildSnoozeFirePendingIntent(routineId: Long, routineName: String, routineEmoji: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderPolicy.ACTION_TRIGGER_SNOOZE
            putExtra(ReminderReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_NAME, routineName)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_EMOJI, routineEmoji)
        }
        return PendingIntent.getBroadcast(
            context,
            SNOOZE_ALARM_REQUEST_BASE + routineId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
