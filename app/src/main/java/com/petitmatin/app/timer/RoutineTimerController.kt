package com.petitmatin.app.timer

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import com.petitmatin.app.data.repository.RoutineRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RoutineTimerController(
    private val appContext: Context,
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val chimePlayer: ChimePlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(TimerSessionState())
    val state: StateFlow<TimerSessionState> = _state.asStateFlow()

    init {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _state.value = TimerStateReducer.updateAutoAdvance(_state.value, prefs.autoAdvance)
            }
        }
    }

    fun startRoutine(routineWithActions: RoutineWithActions) {
        if (routineWithActions.enabledActions.isEmpty()) return
        scope.launch {
            val prefs = preferencesRepository.preferences.first()
            _state.value = TimerStateReducer.start(routineWithActions, prefs.autoAdvance)
            NotificationHelper.cancelStepFinishedAlert(appContext)
            startServiceCommand(RoutineTimerService.ACTION_START)
        }
    }

    fun togglePause() {
        _state.value = TimerStateReducer.togglePause(_state.value)
        if (_state.value.isActive) {
            startServiceCommand(RoutineTimerService.ACTION_SYNC)
        }
    }

    fun addOneMinute() {
        _state.value = TimerStateReducer.addSeconds(_state.value, 60)
        NotificationHelper.cancelStepFinishedAlert(appContext)
        if (_state.value.isActive) {
            startServiceCommand(RoutineTimerService.ACTION_SYNC)
        }
    }

    fun completeCurrentStep() {
        advance(skipped = false)
    }

    fun skipCurrentStep() {
        advance(skipped = true)
    }

    fun stopAndReset() {
        _state.value = TimerStateReducer.reset()
        NotificationHelper.cancelStepFinishedAlert(appContext)
        stopService()
    }

    fun dismissCompletedScreen() {
        if (_state.value.status == StepStatus.COMPLETED) {
            _state.value = TimerStateReducer.reset()
        }
    }

    internal fun onSecondTick() {
        val transition = TimerStateReducer.tickOneSecond(_state.value)
        _state.value = transition.state

        if (transition.stepFinishedChime) {
            scope.launch {
                val prefs = preferencesRepository.preferences.first()
                chimePlayer.play(prefs.chimeSound, isPreview = false)
            }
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
        val transition = TimerStateReducer.advanceStep(_state.value, skipped = skipped)
        _state.value = transition.state
        if (transition.routineCompletedNow) {
            scope.launch {
                val prefs = preferencesRepository.preferences.first()
                chimePlayer.play(prefs.chimeSound, isPreview = false)
            }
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
        runCatching {
            appContext.stopService(Intent(appContext, RoutineTimerService::class.java))
        }
    }
}
