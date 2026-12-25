package com.petitmatin.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.petitmatin.app.timer.NotificationHelper
import com.petitmatin.app.ui.PetitMatinApp

class MainActivity : ComponentActivity() {
    private var pendingOpenTimer by mutableStateOf(false)
    private var pendingStartRoutineId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIntent(intent)
        }

        val app = application as PetitMatinApplication
        setContent {
            PetitMatinApp(
                app = app,
                pendingOpenTimer = pendingOpenTimer,
                pendingStartRoutineId = pendingStartRoutineId,
                onConsumedPendingNavigation = {
                    pendingOpenTimer = false
                    pendingStartRoutineId = null
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_TIMER, false)) {
            pendingOpenTimer = true
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_TIMER)
        }
        val routineId = intent.getLongExtra(NotificationHelper.EXTRA_START_ROUTINE_ID, -1L)
        if (routineId > 0L) {
            pendingStartRoutineId = routineId
            intent.removeExtra(NotificationHelper.EXTRA_START_ROUTINE_ID)
        }
    }
}
