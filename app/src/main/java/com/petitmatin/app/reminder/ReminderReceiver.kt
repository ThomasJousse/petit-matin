package com.petitmatin.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.petitmatin.app.PetitMatinApplication
import com.petitmatin.app.timer.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "ReminderReceiver"
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_ROUTINE_NAME = "extra_routine_name"
        const val EXTRA_ROUTINE_EMOJI = "extra_routine_emoji"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val routineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L)
        if (routineId <= 0L) return

        val kind = ReminderPolicy.classifyIntentAction(intent.action)
        if (kind == ReminderIntentKind.UNKNOWN) return

        val fallbackName = intent.getStringExtra(EXTRA_ROUTINE_NAME).orEmpty().ifEmpty { "Ma routine" }
        val fallbackEmoji = intent.getStringExtra(EXTRA_ROUTINE_EMOJI).orEmpty().ifEmpty { "☀️" }
        val snoozeMinutes = intent.getIntExtra(
            EXTRA_SNOOZE_MINUTES,
            ReminderTimeCalculator.DEFAULT_SNOOZE_MINUTES,
        )

        if (kind == ReminderIntentKind.SNOOZE_REQUEST) {
            // Dismiss immediately so the user gets instant feedback when tapping "Dans 15 min"
            NotificationHelper.cancelMorningReminder(context, routineId)
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? PetitMatinApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app == null) return@launch
                val prefs = app.preferencesRepository.preferences.first()
                val routine = app.routineRepository.getRoutine(routineId)?.routine
                val decision = ReminderPolicy.decideOnReceive(
                    kind = kind,
                    routineExists = routine != null,
                    routineReminderEnabled = routine?.reminderEnabled == true,
                    remindersPaused = prefs.remindersPaused,
                )

                if (decision.dismissCurrentNotification) {
                    NotificationHelper.cancelMorningReminder(context, routineId)
                }
                if (decision.cancelRoutineAlarms) {
                    app.reminderScheduler.cancelForRoutine(routineId)
                }
                if (decision.showNotification) {
                    val name = routine?.name?.ifBlank { fallbackName } ?: fallbackName
                    val emoji = routine?.emoji?.ifBlank { fallbackEmoji } ?: fallbackEmoji
                    NotificationHelper.showMorningReminder(
                        context = context,
                        routineId = routineId,
                        routineName = name,
                        routineEmoji = emoji,
                        isSnoozed = decision.notificationIsSnoozed,
                    )
                }
                if (decision.rescheduleRegularAlarm && routine != null) {
                    app.reminderScheduler.scheduleForRoutine(
                        routine = routine,
                        remindersPaused = false,
                    )
                }
                if (decision.scheduleSnoozeAlarm) {
                    val name = routine?.name?.ifBlank { fallbackName } ?: fallbackName
                    val emoji = routine?.emoji?.ifBlank { fallbackEmoji } ?: fallbackEmoji
                    app.reminderScheduler.scheduleSnoozeForRoutine(
                        routineId = routineId,
                        routineName = name,
                        routineEmoji = emoji,
                        snoozeMinutes = snoozeMinutes,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed handling reminder broadcast", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
