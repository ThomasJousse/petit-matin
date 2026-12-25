package com.petitmatin.app.timer

import com.petitmatin.app.data.local.RoutineWithActions

data class TimerStep(
    val id: Long,
    val title: String,
    val emoji: String,
    val plannedDurationSeconds: Int,
    val note: String,
)

data class StepOutcome(
    val actionTitle: String,
    val actionEmoji: String,
    val plannedDurationSeconds: Int,
    val actualDurationSeconds: Int,
    val wasSkipped: Boolean,
)

enum class StepStatus {
    IDLE,
    RUNNING,
    PAUSED,
    WAITING_NEXT,
    COMPLETED,
}

data class TimerSessionState(
    val routineId: Long = 0L,
    val routineName: String = "",
    val routineEmoji: String = "☀️",
    val steps: List<TimerStep> = emptyList(),
    val currentIndex: Int = 0,
    val currentStepDurationSeconds: Int = 0,
    val currentStepElapsedSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val overtimeSeconds: Int = 0,
    val totalElapsedSeconds: Int = 0,
    val completedStepsCount: Int = 0,
    val recordedSteps: List<StepOutcome> = emptyList(),
    val status: StepStatus = StepStatus.IDLE,
    val autoAdvance: Boolean = false,
) {
    val isActive: Boolean
        get() = status == StepStatus.RUNNING || status == StepStatus.PAUSED || status == StepStatus.WAITING_NEXT

    val currentStep: TimerStep?
        get() = steps.getOrNull(currentIndex)

    val nextStep: TimerStep?
        get() = steps.getOrNull(currentIndex + 1)

    val totalRemainingRoutineSeconds: Int
        get() {
            if (status == StepStatus.IDLE || status == StepStatus.COMPLETED) return 0
            val upcomingSeconds = if (currentIndex + 1 < steps.size) {
                steps.subList(currentIndex + 1, steps.size).sumOf { it.plannedDurationSeconds }
            } else {
                0
            }
            return remainingSeconds.coerceAtLeast(0) + upcomingSeconds
        }

    val currentStepProgress: Float
        get() {
            if (currentStepDurationSeconds <= 0) return 1f
            if (status == StepStatus.WAITING_NEXT || status == StepStatus.COMPLETED) return 1f
            val done = (currentStepDurationSeconds - remainingSeconds).coerceIn(0, currentStepDurationSeconds)
            return done.toFloat() / currentStepDurationSeconds.toFloat()
        }
}

data class TimerTransition(
    val state: TimerSessionState,
    val stepFinishedChime: Boolean = false,
    val routineCompletedNow: Boolean = false,
)

object TimerStateReducer {
    fun start(
        routineWithActions: RoutineWithActions,
        autoAdvance: Boolean,
    ): TimerSessionState {
        val steps = routineWithActions.enabledActions.map {
            TimerStep(
                id = it.id,
                title = it.title,
                emoji = it.emoji,
                plannedDurationSeconds = it.durationSeconds.coerceAtLeast(1),
                note = it.note,
            )
        }
        return startFromSteps(
            routineId = routineWithActions.routine.id,
            routineName = routineWithActions.routine.name,
            routineEmoji = routineWithActions.routine.emoji,
            steps = steps,
            autoAdvance = autoAdvance,
        )
    }

    fun startFromSteps(
        routineId: Long,
        routineName: String,
        routineEmoji: String,
        steps: List<TimerStep>,
        autoAdvance: Boolean,
    ): TimerSessionState {
        if (steps.isEmpty()) return TimerSessionState()
        val first = steps.first()
        return TimerSessionState(
            routineId = routineId,
            routineName = routineName,
            routineEmoji = routineEmoji,
            steps = steps,
            currentIndex = 0,
            currentStepDurationSeconds = first.plannedDurationSeconds,
            currentStepElapsedSeconds = 0,
            remainingSeconds = first.plannedDurationSeconds,
            overtimeSeconds = 0,
            totalElapsedSeconds = 0,
            completedStepsCount = 0,
            recordedSteps = emptyList(),
            status = StepStatus.RUNNING,
            autoAdvance = autoAdvance,
        )
    }

    fun tickOneSecond(state: TimerSessionState): TimerTransition {
        return advanceBySeconds(state, 1)
    }

    /**
     * Advances the timer by [elapsedSeconds] (drift-free catch-up if the OS delayed a tick).
     */
    fun advanceBySeconds(state: TimerSessionState, elapsedSeconds: Int): TimerTransition {
        if (elapsedSeconds <= 0) return TimerTransition(state)
        var current = state
        var chimeTriggered = false
        var completedNow = false

        repeat(elapsedSeconds) {
            if (current.status != StepStatus.RUNNING && current.status != StepStatus.WAITING_NEXT) {
                return@repeat
            }
            val single = tickSingleSecond(current)
            current = single.state
            if (single.stepFinishedChime) chimeTriggered = true
            if (single.routineCompletedNow) completedNow = true
        }

        return TimerTransition(
            state = current,
            stepFinishedChime = chimeTriggered,
            routineCompletedNow = completedNow,
        )
    }

    private fun tickSingleSecond(state: TimerSessionState): TimerTransition {
        return when (state.status) {
            StepStatus.RUNNING -> {
                val newElapsed = state.totalElapsedSeconds + 1
                val newStepElapsed = state.currentStepElapsedSeconds + 1
                val newRemaining = (state.remainingSeconds - 1).coerceAtLeast(0)
                if (newRemaining > 0) {
                    TimerTransition(
                        state = state.copy(
                            remainingSeconds = newRemaining,
                            currentStepElapsedSeconds = newStepElapsed,
                            totalElapsedSeconds = newElapsed,
                        ),
                    )
                } else {
                    // Step just hit 0
                    if (state.autoAdvance) {
                        val currentStep = state.currentStep
                        val updatedOutcomes = if (currentStep != null) {
                            state.recordedSteps + StepOutcome(
                                actionTitle = currentStep.title,
                                actionEmoji = currentStep.emoji,
                                plannedDurationSeconds = currentStep.plannedDurationSeconds,
                                actualDurationSeconds = newStepElapsed,
                                wasSkipped = false,
                            )
                        } else {
                            state.recordedSteps
                        }

                        val nextIdx = state.currentIndex + 1
                        val newCompleted = state.completedStepsCount + 1
                        if (nextIdx >= state.steps.size) {
                            TimerTransition(
                                state = state.copy(
                                    remainingSeconds = 0,
                                    currentStepElapsedSeconds = newStepElapsed,
                                    totalElapsedSeconds = newElapsed,
                                    completedStepsCount = newCompleted,
                                    recordedSteps = updatedOutcomes,
                                    status = StepStatus.COMPLETED,
                                ),
                                stepFinishedChime = true,
                                routineCompletedNow = true,
                            )
                        } else {
                            val nextStep = state.steps[nextIdx]
                            TimerTransition(
                                state = state.copy(
                                    currentIndex = nextIdx,
                                    currentStepDurationSeconds = nextStep.plannedDurationSeconds,
                                    currentStepElapsedSeconds = 0,
                                    remainingSeconds = nextStep.plannedDurationSeconds,
                                    overtimeSeconds = 0,
                                    totalElapsedSeconds = newElapsed,
                                    completedStepsCount = newCompleted,
                                    recordedSteps = updatedOutcomes,
                                    status = StepStatus.RUNNING,
                                ),
                                stepFinishedChime = true,
                            )
                        }
                    } else {
                        TimerTransition(
                            state = state.copy(
                                remainingSeconds = 0,
                                overtimeSeconds = 0,
                                currentStepElapsedSeconds = newStepElapsed,
                                totalElapsedSeconds = newElapsed,
                                status = StepStatus.WAITING_NEXT,
                            ),
                            stepFinishedChime = true,
                        )
                    }
                }
            }

            StepStatus.WAITING_NEXT -> {
                TimerTransition(
                    state = state.copy(
                        overtimeSeconds = state.overtimeSeconds + 1,
                        currentStepElapsedSeconds = state.currentStepElapsedSeconds + 1,
                        totalElapsedSeconds = state.totalElapsedSeconds + 1,
                    ),
                )
            }

            else -> TimerTransition(state = state)
        }
    }

    fun togglePause(state: TimerSessionState): TimerSessionState {
        return when (state.status) {
            StepStatus.RUNNING -> state.copy(status = StepStatus.PAUSED)
            StepStatus.PAUSED -> state.copy(status = StepStatus.RUNNING)
            else -> state
        }
    }

    fun addSeconds(state: TimerSessionState, extraSeconds: Int): TimerSessionState {
        if (!state.isActive || extraSeconds <= 0) return state
        return when (state.status) {
            StepStatus.WAITING_NEXT -> state.copy(
                currentStepDurationSeconds = state.currentStepDurationSeconds + extraSeconds,
                remainingSeconds = extraSeconds,
                overtimeSeconds = 0,
                status = StepStatus.RUNNING,
            )

            StepStatus.RUNNING, StepStatus.PAUSED -> state.copy(
                currentStepDurationSeconds = state.currentStepDurationSeconds + extraSeconds,
                remainingSeconds = state.remainingSeconds + extraSeconds,
            )

            else -> state
        }
    }

    fun advanceStep(state: TimerSessionState, skipped: Boolean): TimerTransition {
        if (!state.isActive) return TimerTransition(state)
        val currentStep = state.currentStep
        val updatedOutcomes = if (currentStep != null) {
            state.recordedSteps + StepOutcome(
                actionTitle = currentStep.title,
                actionEmoji = currentStep.emoji,
                plannedDurationSeconds = currentStep.plannedDurationSeconds,
                actualDurationSeconds = state.currentStepElapsedSeconds,
                wasSkipped = skipped,
            )
        } else {
            state.recordedSteps
        }

        val newCompleted = if (skipped) state.completedStepsCount else state.completedStepsCount + 1
        val nextIdx = state.currentIndex + 1
        return if (nextIdx >= state.steps.size) {
            TimerTransition(
                state = state.copy(
                    remainingSeconds = 0,
                    overtimeSeconds = 0,
                    completedStepsCount = newCompleted,
                    recordedSteps = updatedOutcomes,
                    status = StepStatus.COMPLETED,
                ),
                routineCompletedNow = true,
            )
        } else {
            val nextStep = state.steps[nextIdx]
            TimerTransition(
                state = state.copy(
                    currentIndex = nextIdx,
                    currentStepDurationSeconds = nextStep.plannedDurationSeconds,
                    currentStepElapsedSeconds = 0,
                    remainingSeconds = nextStep.plannedDurationSeconds,
                    overtimeSeconds = 0,
                    completedStepsCount = newCompleted,
                    recordedSteps = updatedOutcomes,
                    status = StepStatus.RUNNING,
                ),
            )
        }
    }

    fun updateAutoAdvance(state: TimerSessionState, autoAdvance: Boolean): TimerSessionState {
        return state.copy(autoAdvance = autoAdvance)
    }

    fun reset(): TimerSessionState = TimerSessionState()
}
