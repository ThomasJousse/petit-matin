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
        assertEquals(2, completedLast.state.recordedSteps.size)
        assertTrue(completedLast.state.recordedSteps[0].wasSkipped)
        assertFalse(completedLast.state.recordedSteps[1].wasSkipped)
    }

    @Test
    fun advanceBySecondsCatchesUpAcrossZeroInManualMode() {
        val state = TimerStateReducer.startFromSteps(1L, "Matin", "☀️", sampleSteps(), autoAdvance = false)
        // Jump 7 seconds on a 3-second step -> hits 0 and counts 4s overtime
        val tr = TimerStateReducer.advanceBySeconds(state, 7)
        assertTrue(tr.stepFinishedChime)
        assertFalse(tr.routineCompletedNow)
        assertEquals(StepStatus.WAITING_NEXT, tr.state.status)
        assertEquals(0, tr.state.remainingSeconds)
        assertEquals(4, tr.state.overtimeSeconds)
        assertEquals(7, tr.state.totalElapsedSeconds)
    }

    @Test
    fun advanceBySecondsCatchesUpAcrossStepsInAutoAdvanceMode() {
        val state = TimerStateReducer.startFromSteps(1L, "Express", "⚡", sampleSteps(), autoAdvance = true)
        // Total duration is 3 + 5 = 8s; jump 5s -> now 2s into step 2 (3s left)
        val mid = TimerStateReducer.advanceBySeconds(state, 5)
        assertTrue(mid.stepFinishedChime)
        assertFalse(mid.routineCompletedNow)
        assertEquals(1, mid.state.currentIndex)
        assertEquals(3, mid.state.remainingSeconds)
        assertEquals(1, mid.state.completedStepsCount)

        // Jump 10s -> completes routine cleanly at exactly 8s elapsed
        val end = TimerStateReducer.advanceBySeconds(mid.state, 10)
        assertTrue(end.stepFinishedChime)
        assertTrue(end.routineCompletedNow)
        assertEquals(StepStatus.COMPLETED, end.state.status)
        assertEquals(2, end.state.completedStepsCount)
        assertEquals(8, end.state.totalElapsedSeconds)
    }

    @Test
    fun subActionsToggleAndRecordOutcomesForHistoryAndHabits() {
        val walkStep = TimerStep(
            id = 10,
            title = "Marche sur tapis",
            emoji = "🚶",
            plannedDurationSeconds = 1800,
            note = "",
            subActions = listOf(
                TimerSubAction(id = 101, title = "Lire un livre", emoji = "📖"),
                TimerSubAction(id = 102, title = "Regarder une vidéo", emoji = "🎬"),
            ),
        )
        var state = TimerStateReducer.startFromSteps(1L, "Sport", "🚶", listOf(walkStep), autoAdvance = false)
        // Check only "Lire un livre"
        state = TimerStateReducer.toggleSubAction(state, 101)
        assertTrue(state.currentStep!!.subActions[0].isChecked)
        assertFalse(state.currentStep!!.subActions[1].isChecked)

        val finished = TimerStateReducer.advanceStep(state, skipped = false)
        assertTrue(finished.routineCompletedNow)
        assertEquals(1, finished.state.completedStepsCount)
        // Parent + 2 sub-actions recorded
        assertEquals(3, finished.state.recordedSteps.size)
        val parentOut = finished.state.recordedSteps[0]
        val bookOut = finished.state.recordedSteps[1]
        val videoOut = finished.state.recordedSteps[2]

        assertFalse(parentOut.isSubAction)
        assertFalse(parentOut.wasSkipped)

        assertTrue(bookOut.isSubAction)
        assertEquals("Marche sur tapis", bookOut.parentActionTitle)
        assertFalse(bookOut.wasSkipped)

        assertTrue(videoOut.isSubAction)
        assertEquals("Marche sur tapis", videoOut.parentActionTitle)
        assertTrue(videoOut.wasSkipped)
    }

    @Test
    fun emojiCatalogHasAtLeast50UniqueIcons() {
        val all = com.petitmatin.app.data.model.ActionCatalog.allActionEmojis
        assertTrue("Expected >= 50 emojis, found ${all.size}", all.size >= 50)
        assertEquals(all.size, all.distinct().size)
    }
}
