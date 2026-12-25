package com.petitmatin.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.petitmatin.app.PetitMatinApplication
import com.petitmatin.app.timer.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_ROUTINE_NAME = "extra_routine_name"
        const val EXTRA_ROUTINE_EMOJI = "extra_routine_emoji"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val routineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L)
        if (routineId <= 0L) return
        val routineName = intent.getStringExtra(EXTRA_ROUTINE_NAME).orEmpty().ifEmpty { "Ma routine" }
        val routineEmoji = intent.getStringExtra(EXTRA_ROUTINE_EMOJI).orEmpty().ifEmpty { "☀️" }

        NotificationHelper.showMorningReminder(context, routineId, routineName, routineEmoji)

        val pendingResult = goAsync()
        val app = context.applicationContext as? PetitMatinApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val routine = app.routineRepository.getRoutine(routineId)?.routine
                    if (routine != null && routine.reminderEnabled) {
                        app.reminderScheduler.scheduleForRoutine(routine)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
