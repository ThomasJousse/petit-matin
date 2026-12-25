package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStatsCalculatorTest {

    @Test
    fun aggregatesCompletedAndSkippedStepsAccurately() {
        val log1 = CompletionLogWithSteps(
            log = CompletionLogEntity(
                id = 1,
                routineId = 1,
                routineName = "Matin doux",
                routineEmoji = "☀️",
                completedDate = "2026-12-25",
                completedAtMillis = 1000L,
                totalDurationSeconds = 360,
                completedStepsCount = 1,
                totalStepsCount = 2,
            ),
            steps = listOf(
                CompletionStepLogEntity(1, 1, "Boire un verre d'eau", "💧", 60, 50, wasSkipped = false, stepOrder = 0),
                CompletionStepLogEntity(2, 1, "S'étirer", "🧘", 300, 0, wasSkipped = true, stepOrder = 1),
            ),
        )
        val log2 = CompletionLogWithSteps(
            log = CompletionLogEntity(
                id = 2,
                routineId = 1,
                routineName = "Matin doux",
                routineEmoji = "☀️",
                completedDate = "2026-12-26",
                completedAtMillis = 2000L,
                totalDurationSeconds = 360,
                completedStepsCount = 1,
                totalStepsCount = 2,
            ),
            steps = listOf(
                CompletionStepLogEntity(3, 2, "Boire un verre d'eau", "💧", 60, 70, wasSkipped = false, stepOrder = 0),
                CompletionStepLogEntity(4, 2, "S'étirer", "🧘", 300, 0, wasSkipped = true, stepOrder = 1),
            ),
        )

        val stats = HistoryStatsCalculator.computeActionStats(listOf(log1, log2))
        assertEquals(2, stats.size)

        // Frequently skipped action is surfaced first
        val stretch = stats[0]
        assertEquals("S'étirer", stretch.title)
        assertEquals(2, stretch.totalCount)
        assertEquals(0, stretch.completedCount)
        assertEquals(2, stretch.skippedCount)
        assertEquals(0, stretch.completionPercent)
        assertTrue(stretch.isFrequentlySkipped)

        val water = stats[1]
        assertEquals("Boire un verre d'eau", water.title)
        assertEquals(2, water.completedCount)
        assertEquals(0, water.skippedCount)
        assertEquals(100, water.completionPercent)
        assertEquals(60, water.averageActualSeconds)
        assertFalse(water.isFrequentlySkipped)
    }
}
