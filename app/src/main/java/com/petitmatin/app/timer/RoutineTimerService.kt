package com.petitmatin.app.timer

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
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
        private const val WAKE_LOCK_TIMEOUT_MS = 2 * 60 * 60 * 1000L // 2 hours safety cap
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var isForegroundStarted = false
    private var wakeLock: PowerManager.WakeLock? = null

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
            // Avoid ForegroundServiceDidNotStartInTimeException on Android 12+ if started via startForegroundService
            if (!isForegroundStarted) {
                startOrUpdateForeground(currentState)
            }
            stopForegroundSafely()
            releaseWakeLock()
            stopSelf()
            return START_NOT_STICKY
        }

        startOrUpdateForeground(currentState)
        updateWakeLock(currentState)
        ensureTickerRunning()
        return START_NOT_STICKY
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

    private fun updateWakeLock(state: TimerSessionState) {
        val needsWake = state.status == StepStatus.RUNNING || state.status == StepStatus.WAITING_NEXT
        if (needsWake) {
            acquireWakeLock()
        } else {
            releaseWakeLock()
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val wl = wakeLock ?: (getSystemService(Context.POWER_SERVICE) as? PowerManager)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PetitMatin:RoutineTimer")
                ?.apply { setReferenceCounted(false) }
                ?.also { wakeLock = it }
            if (wl != null && !wl.isHeld) {
                wl.acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            var lastTickElapsed = SystemClock.elapsedRealtime()
            while (isActive) {
                val nowBeforeDelay = SystemClock.elapsedRealtime()
                val nextTarget = lastTickElapsed + 1000L
                val waitMs = (nextTarget - nowBeforeDelay).coerceIn(50L, 1000L)
                delay(waitMs)

                val now = SystemClock.elapsedRealtime()
                val deltaSeconds = ((now - lastTickElapsed) / 1000L).toInt()
                if (deltaSeconds <= 0) continue
                lastTickElapsed += deltaSeconds * 1000L

                val before = controller.state.value
                if (!before.isActive) {
                    stopForegroundSafely()
                    releaseWakeLock()
                    stopSelf()
                    break
                }

                if (before.status == StepStatus.RUNNING || before.status == StepStatus.WAITING_NEXT) {
                    controller.onSecondsElapsed(deltaSeconds)
                }

                val after = controller.state.value
                if (!after.isActive) {
                    stopForegroundSafely()
                    releaseWakeLock()
                    stopSelf()
                    break
                }
                updateWakeLock(after)
                startOrUpdateForeground(after)
            }
        }
    }

    private fun stopForegroundSafely() {
        if (isForegroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        releaseWakeLock()
        stopForegroundSafely()
        serviceScope.cancel()
        super.onDestroy()
    }
}
