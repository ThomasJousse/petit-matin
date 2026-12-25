package com.petitmatin.app.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateReducerTest {

    private fun sampleSteps() = listOf(
        TimerStep(id = 1, title = "Eau", emoji = "💧", plannedDurationSeconds = 3, note = ""),
        TimerStep(id = 2, title = "Étirements", emoji = "🧘", plannedDurationSeconds = 5, note = ""),
    )

    @Test
    fun manualModeWaitsAtZeroAndCountsOvertime() {
        var state = TimerStateReducer.startFromSteps(1L, "Matin doux", "☀️", sampleSteps(), autoAdvance = false)
        assertEquals(3, state.remainingSeconds)
        assertEquals(8, state.totalRemainingRoutineSeconds)

        var tr = TimerStateReducer.tickOneSecond(state)
        state = tr.state
        assertFalse(tr.stepFinishedChime)
        assertEquals(2, state.remainingSeconds)

        tr = TimerStateReducer.tickOneSecond(state)
        state = tr.state
        assertEquals(1, state.remainingSeconds)

        tr = TimerStateReducer.tickOneSecond(state)
        state = tr.state
        assertTrue(tr.stepFinishedChime)
        assertFalse(tr.routineCompletedNow)
        assertEquals(StepStatus.WAITING_NEXT, state.status)
        assertEquals(0, state.remainingSeconds)
        assertEquals(5, state.totalRemainingRoutineSeconds)

        // Next tick counts overtime gently
        tr = TimerStateReducer.tickOneSecond(state)
        state = tr.state
        assertEquals(1, state.overtimeSeconds)
        assertEquals(4, state.totalElapsedSeconds)

        // Adding 60 seconds resumes running on current step
        state = TimerStateReducer.addSeconds(state, 60)
        assertEquals(StepStatus.RUNNING, state.status)
        assertEquals(60, state.remainingSeconds)
        assertEquals(0, state.overtimeSeconds)
        assertEquals(65, state.totalRemainingRoutineSeconds)
    }

    @Test
    fun autoAdvanceMovesToNextStepAndCompletesRoutine() {
        var state = TimerStateReducer.startFromSteps(1L, "Express", "⚡", sampleSteps(), autoAdvance = true)

        repeat(2) {
            state = TimerStateReducer.tickOneSecond(state).state
        }
        val toSecond = TimerStateReducer.tickOneSecond(state)
        assertTrue(toSecond.stepFinishedChime)
        assertFalse(toSecond.routineCompletedNow)
        state = toSecond.state
        assertEquals(1, state.currentIndex)
        assertEquals(5, state.remainingSeconds)
        assertEquals(1, state.completedStepsCount)

        repeat(4) {
            state = TimerStateReducer.tickOneSecond(state).state
        }
        val finish = TimerStateReducer.tickOneSecond(state)
        assertTrue(finish.stepFinishedChime)
        assertTrue(finish.routineCompletedNow)
        assertEquals(StepStatus.COMPLETED, finish.state.status)
        assertEquals(2, finish.state.completedStepsCount)
        assertEquals(8, finish.state.totalElapsedSeconds)
    }

    @Test
    fun pausePreventsTicksAndSkipDoesNotIncrementCompletedSteps() {
        var state = TimerStateReducer.startFromSteps(1L, "Matin", "☀️", sampleSteps(), autoAdvance = false)
        state = TimerStateReducer.togglePause(state)
        assertEquals(StepStatus.PAUSED, state.status)

        val tickedWhilePaused = TimerStateReducer.tickOneSecond(state)
        assertEquals(3, tickedWhilePaused.state.remainingSeconds)

        val skipped = TimerStateReducer.advanceStep(state, skipped = true)
        assertEquals(1, skipped.state.currentIndex)
        assertEquals(0, skipped.state.completedStepsCount)
        assertEquals(StepStatus.RUNNING, skipped.state.status)

        val completedLast = TimerStateReducer.advanceStep(skipped.state, skipped = false)
        assertTrue(completedLast.routineCompletedNow)
        assertEquals(1, completedLast.state.completedStepsCount)
    }
}
