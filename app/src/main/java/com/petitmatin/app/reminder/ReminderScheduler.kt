package com.petitmatin.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.petitmatin.app.data.local.RoutineEntity
import java.time.DayOfWeek
import java.time.ZonedDateTime

object ReminderTimeCalculator {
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
}

class ReminderScheduler(private val context: Context) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleForRoutine(routine: RoutineEntity) {
        cancelForRoutine(routine.id)
        if (!routine.reminderEnabled) return

        val triggerAtMillis = ReminderTimeCalculator.computeNextTriggerMillis(
            hour = routine.reminderHour,
            minute = routine.reminderMinute,
            daysMask = routine.reminderDaysMask,
        ) ?: return

        val pending = buildPendingIntent(routine.id, routine.name, routine.emoji)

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
        }
    }

    fun cancelForRoutine(routineId: Long) {
        val pending = buildPendingIntent(routineId, "", "☀️")
        alarmManager.cancel(pending)
        pending.cancel()
    }

    private fun buildPendingIntent(routineId: Long, routineName: String, routineEmoji: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_NAME, routineName)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_EMOJI, routineEmoji)
        }
        return PendingIntent.getBroadcast(
            context,
            3000 + routineId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
