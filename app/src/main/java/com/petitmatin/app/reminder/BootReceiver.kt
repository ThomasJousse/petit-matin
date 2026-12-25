package com.petitmatin.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.petitmatin.app.PetitMatinApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val pendingResult = goAsync()
        val app = context.applicationContext as? PetitMatinApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app != null) {
                    val routines = app.routineRepository.getRoutinesWithReminders()
                    routines.forEach { routine ->
                        app.reminderScheduler.scheduleForRoutine(routine)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
