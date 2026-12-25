package com.petitmatin.app.timer

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import com.petitmatin.app.data.repository.RoutineRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RoutineTimerController(
    private val appContext: Context,
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val chimePlayer: ChimePlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stateLock = Any()

    @Volatile
    private var cachedAutoAdvance: Boolean = false

    @Volatile
    private var cachedChimeSound: ChimeSound = ChimeSound.CARILLON

    private val _state = MutableStateFlow(TimerSessionState())
    val state: StateFlow<TimerSessionState> = _state.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                cachedAutoAdvance = prefs.autoAdvance
                cachedChimeSound = prefs.chimeSound
                synchronized(stateLock) {
                    _state.value = TimerStateReducer.updateAutoAdvance(_state.value, prefs.autoAdvance)
                }
            }
        }
    }

    fun startRoutine(routineWithActions: RoutineWithActions) {
        if (routineWithActions.enabledActions.isEmpty()) return
        synchronized(stateLock) {
            _state.value = TimerStateReducer.start(routineWithActions, cachedAutoAdvance)
        }
        NotificationHelper.cancelStepFinishedAlert(appContext)
        startServiceCommand(RoutineTimerService.ACTION_START)
    }

    fun togglePause() {
        val isActive = synchronized(stateLock) {
            val next = TimerStateReducer.togglePause(_state.value)
            _state.value = next
            next.isActive
        }
        if (isActive) {
            startServiceCommand(RoutineTimerService.ACTION_SYNC)
        }
    }

    fun addOneMinute() {
        val isActive = synchronized(stateLock) {
            val next = TimerStateReducer.addSeconds(_state.value, 60)
            _state.value = next
            next.isActive
        }
        NotificationHelper.cancelStepFinishedAlert(appContext)
        if (isActive) {
            startServiceCommand(RoutineTimerService.ACTION_SYNC)
        }
    }

    fun completeCurrentStep() {
        advance(skipped = false)
    }

    fun skipCurrentStep() {
        advance(skipped = true)
    }

    fun toggleSubAction(subActionId: Long) {
        synchronized(stateLock) {
            _state.value = TimerStateReducer.toggleSubAction(_state.value, subActionId)
        }
    }

    fun stopAndReset() {
        synchronized(stateLock) {
            _state.value = TimerStateReducer.reset()
        }
        NotificationHelper.cancelStepFinishedAlert(appContext)
        stopService()
    }

    fun dismissCompletedScreen() {
        synchronized(stateLock) {
            if (_state.value.status == StepStatus.COMPLETED) {
                _state.value = TimerStateReducer.reset()
            }
        }
    }

    internal fun onSecondsElapsed(elapsedSeconds: Int) {
        if (elapsedSeconds <= 0) return
        val transition = synchronized(stateLock) {
            val tr = TimerStateReducer.advanceBySeconds(_state.value, elapsedSeconds)
            _state.value = tr.state
            tr
        }

        if (transition.stepFinishedChime) {
            chimePlayer.play(cachedChimeSound, isPreview = false)
            if (transition.state.status == StepStatus.WAITING_NEXT) {
                NotificationHelper.showStepFinishedAlert(appContext, transition.state)
            }
        }

        if (transition.routineCompletedNow) {
            onRoutineCompleted(transition.state)
        }
    }

    private fun advance(skipped: Boolean) {
        NotificationHelper.cancelStepFinishedAlert(appContext)
        val transition = synchronized(stateLock) {
            val tr = TimerStateReducer.advanceStep(_state.value, skipped = skipped)
            _state.value = tr.state
            tr
        }

        if (transition.routineCompletedNow) {
            chimePlayer.play(cachedChimeSound, isPreview = false)
            onRoutineCompleted(transition.state)
        } else if (transition.state.isActive) {
            startServiceCommand(RoutineTimerService.ACTION_SYNC)
        }
    }

    private fun onRoutineCompleted(completedState: TimerSessionState) {
        stopService()
        scope.launch {
            routineRepository.recordCompletion(
                routineId = completedState.routineId,
                routineName = completedState.routineName,
                routineEmoji = completedState.routineEmoji,
                totalDurationSeconds = completedState.totalElapsedSeconds.coerceAtLeast(1),
                completedStepsCount = completedState.completedStepsCount,
                totalStepsCount = completedState.steps.size,
                stepOutcomes = completedState.recordedSteps,
            )
        }
    }

    private fun startServiceCommand(action: String) {
        val intent = Intent(appContext, RoutineTimerService::class.java).apply {
            this.action = action
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    private fun stopService() {
        val stopIntent = Intent(appContext, RoutineTimerService::class.java)
        runCatching {
            appContext.stopService(stopIntent)
        }
    }
}
