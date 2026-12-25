package com.petitmatin.app.timer

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import com.petitmatin.app.PetitMatinApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RoutineTimerService : Service() {
    companion object {
        const val ACTION_START = "com.petitmatin.app.action.START"
        const val ACTION_SYNC = "com.petitmatin.app.action.SYNC"
        const val ACTION_TOGGLE_PAUSE = "com.petitmatin.app.action.TOGGLE_PAUSE"
        const val ACTION_NEXT_STEP = "com.petitmatin.app.action.NEXT_STEP"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var isForegroundStarted = false

    private val controller: RoutineTimerController
        get() = (application as PetitMatinApplication).timerController

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> controller.togglePause()
            ACTION_NEXT_STEP -> controller.completeCurrentStep()
        }

        val currentState = controller.state.value
        if (!currentState.isActive) {
            stopSelf()
            return START_NOT_STICKY
        }

        startOrUpdateForeground(currentState)
        ensureTickerRunning()
        return START_STICKY
    }

    private fun startOrUpdateForeground(state: TimerSessionState) {
        val notification = NotificationHelper.buildTimerNotification(this, state)
        if (!isForegroundStarted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.TIMER_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NotificationHelper.TIMER_NOTIFICATION_ID, notification)
            }
            isForegroundStarted = true
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NotificationHelper.TIMER_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            var nextTickAt = SystemClock.elapsedRealtime() + 1000L
            while (isActive) {
                val waitMs = (nextTickAt - SystemClock.elapsedRealtime()).coerceAtLeast(50L)
                delay(waitMs)
                nextTickAt += 1000L
                val now = SystemClock.elapsedRealtime()
                if (now - nextTickAt > 2000L) {
                    // Catch up anchor after deep doze pause
                    nextTickAt = now + 1000L
                }

                val before = controller.state.value
                if (!before.isActive) {
                    stopSelf()
                    break
                }

                if (before.status == StepStatus.RUNNING || before.status == StepStatus.WAITING_NEXT) {
                    controller.onSecondTick()
                }

                val after = controller.state.value
                if (!after.isActive) {
                    stopSelf()
                    break
                }
                startOrUpdateForeground(after)
            }
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
