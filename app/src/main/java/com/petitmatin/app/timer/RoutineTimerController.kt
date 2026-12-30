package com.petitmatin.app.timer

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import com.petitmatin.app.data.repository.RoutineRepository
import com.petitmatin.app.util.SessionDatePolicy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime

private const val TIMER_CONTROLLER_TAG = "RoutineTimerController"

class RoutineTimerController(
    private val appContext: Context,
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val chimePlayer: ChimePlayer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val stateLock = Any()
    private val checkInMutex = Mutex()

    @Volatile
    private var completionLogIdDeferred: CompletableDeferred<Long>? = null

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
            completionLogIdDeferred = null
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
            completionLogIdDeferred = null
            _state.value = TimerStateReducer.reset()
        }
        NotificationHelper.cancelStepFinishedAlert(appContext)
        stopService()
    }

    fun saveCompletedCheckIn(mood: SessionMood?, note: String?) {
        val deferred = synchronized(stateLock) { completionLogIdDeferred } ?: return
        persistCheckIn(deferred, mood, note)
    }

    fun updateCompletedDate(newDate: LocalDate) {
        val deferred = synchronized(stateLock) {
            val current = _state.value
            val calendarDate = current.completedCalendarDate ?: LocalDate.now()
            if (current.status != StepStatus.COMPLETED || !SessionDatePolicy.isValidCompletionDate(newDate, calendarDate)) {
                return
            }
            if (current.completedDate == newDate) return
            _state.value = current.copy(completedDate = newDate)
            completionLogIdDeferred
        } ?: return

        scope.launch {
            checkInMutex.withLock {
                try {
                    val logId = deferred.await()
                    routineRepository.updateCompletionDate(
                        logId = logId,
                        newDate = newDate,
                        today = LocalDate.now(),
                    )
                } catch (e: Exception) {
                    Log.e(TIMER_CONTROLLER_TAG, "Failed to update completion date", e)
                }
            }
        }
    }

    fun dismissCompletedScreen(
        mood: SessionMood? = null,
        note: String? = null,
        saveCheckIn: Boolean = false,
    ) {
        val deferred = synchronized(stateLock) {
            val existing = completionLogIdDeferred
            if (_state.value.status == StepStatus.COMPLETED) {
                _state.value = TimerStateReducer.reset()
                completionLogIdDeferred = null
            }
            existing
        }
        if (saveCheckIn && deferred != null) {
            persistCheckIn(deferred, mood, note)
        }
    }

    private fun persistCheckIn(
        deferred: CompletableDeferred<Long>,
        mood: SessionMood?,
        note: String?,
    ) {
        val sanitizedNote = SessionMood.sanitizeNote(note)
        scope.launch {
            checkInMutex.withLock {
                try {
                    val logId = deferred.await()
                    routineRepository.updateCompletionCheckIn(
                        logId = logId,
                        mood = mood,
                        note = sanitizedNote,
                    )
                } catch (e: Exception) {
                    Log.e(TIMER_CONTROLLER_TAG, "Failed to update completion check-in", e)
                }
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
        val now = LocalDateTime.now()
        val calendarDate = now.toLocalDate()
        val isLateNight = SessionDatePolicy.isLateNightWindow(now.toLocalTime())
        val effectiveDate = SessionDatePolicy.defaultCompletionDate(completedState.routineMoment, now)

        val deferred = CompletableDeferred<Long>()
        synchronized(stateLock) {
            completionLogIdDeferred = deferred
            if (_state.value.status == StepStatus.COMPLETED) {
                _state.value = _state.value.copy(
                    completedDate = effectiveDate,
                    completedCalendarDate = calendarDate,
                    completedAtLateNight = isLateNight,
                )
            }
        }
        scope.launch {
            try {
                val logId = routineRepository.recordCompletion(
                    routineId = completedState.routineId,
                    routineName = completedState.routineName,
                    routineEmoji = completedState.routineEmoji,
                    totalDurationSeconds = completedState.totalElapsedSeconds.coerceAtLeast(1),
                    completedStepsCount = completedState.completedStepsCount,
                    totalStepsCount = completedState.steps.size,
                    stepOutcomes = completedState.recordedSteps,
                    date = effectiveDate,
                )
                deferred.complete(logId)
            } catch (e: Exception) {
                Log.e(TIMER_CONTROLLER_TAG, "Failed to record routine completion", e)
                deferred.completeExceptionally(e)
            }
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
