package com.petitmatin.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.petitmatin.app.PetitMatinApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        if (intent.action !in validActions) {
            return
        }
        val pendingResult = goAsync()
        val app = context.applicationContext as? PetitMatinApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val prefs = app.preferencesRepository.preferences.first()
                    val routines = app.routineRepository.getAllRoutines()
                    app.reminderScheduler.syncAllRoutines(
                        routines = routines,
                        remindersPaused = prefs.remindersPaused,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed syncing reminders after system broadcast", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
