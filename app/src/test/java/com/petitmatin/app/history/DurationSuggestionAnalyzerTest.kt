package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineActionWithSubActions
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineWithActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationSuggestionAnalyzerTest {

    private fun makeRoutine(
        routineId: Long = 1L,
        actions: List<RoutineActionEntity>,
    ): RoutineWithActions {
        return RoutineWithActions(
            routine = RoutineEntity(
                id = routineId,
                name = "Matin doux",
                emoji = "☀️",
            ),
            actionsWithSubActions = actions.mapIndexed { idx, action ->
                RoutineActionWithSubActions(
                    action = action.copy(routineId = routineId, sortOrder = idx),
                    subActions = emptyList(),
                )
            },
        )
    }

    private fun makeLog(
        id: Long,
        routineId: Long = 1L,
        completedAtMillis: Long,
        steps: List<CompletionStepLogEntity>,
    ): CompletionLogWithSteps {
        return CompletionLogWithSteps(
            log = CompletionLogEntity(
                id = id,
                routineId = routineId,
                routineName = "Matin doux",
                routineEmoji = "☀️",
                completedDate = "2026-04-01",
                completedAtMillis = completedAtMillis,
                totalDurationSeconds = steps.filter { !it.wasSkipped }.sumOf { it.actualDurationSeconds },
                completedStepsCount = steps.count { !it.isSubAction && !it.wasSkipped },
                totalStepsCount = steps.count { !it.isSubAction },
            ),
            steps = steps.mapIndexed { idx, step ->
                step.copy(completionLogId = id, stepOrder = idx)
            },
        )
    }

    private fun makeStep(
        title: String,
        plannedSeconds: Int,
        actualSeconds: Int,
        wasSkipped: Boolean = false,
        isSubAction: Boolean = false,
        emoji: String = "🧘",
    ): CompletionStepLogEntity {
        return CompletionStepLogEntity(
            completionLogId = 0L,
            actionTitle = title,
            actionEmoji = emoji,
            plannedDurationSeconds = plannedSeconds,
            actualDurationSeconds = actualSeconds,
            wasSkipped = wasSkipped,
            stepOrder = 0,
            isSubAction = isSubAction,
        )
    }

    @Test
    fun roundSuggestedDurationSeconds_usesExpectedGranularity() {
        assertEquals(15, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(8))
        assertEquals(30, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(25))
        assertEquals(45, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(48))
        assertEquals(60, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(55))
        assertEquals(90, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(82))
        assertEquals(120, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(110))
        assertEquals(150, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(160))
        assertEquals(240, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(230))
        assertEquals(420, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(435))
        assertEquals(1200, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(1250))
        assertEquals(1500, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(1380))
        assertEquals(5400, DurationSuggestionAnalyzer.roundSuggestedDurationSeconds(9999))
    }

    @Test
    fun analyzeRoutine_detectsConsistentlyLongerStep() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Étirements", emoji = "🧘", durationSeconds = 300),
                RoutineActionEntity(id = 11L, routineId = 1L, title = "Verre d'eau", emoji = "💧", durationSeconds = 60),
            ),
        )
        val logs = listOf(
            makeLog(1L, completedAtMillis = 1000L, steps = listOf(makeStep("Étirements", 300, 440), makeStep("Verre d'eau", 60, 58))),
            makeLog(2L, completedAtMillis = 2000L, steps = listOf(makeStep("Étirements", 300, 470), makeStep("Verre d'eau", 60, 62))),
            makeLog(3L, completedAtMillis = 3000L, steps = listOf(makeStep("Étirements", 300, 460), makeStep("Verre d'eau", 60, 60))),
        )

        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, logs)

        assertEquals(1, suggestions.size)
        val suggestion = suggestions.first()
        assertEquals(10L, suggestion.actionId)
        assertEquals("Étirements", suggestion.actionTitle)
        assertEquals(300, suggestion.currentDurationSeconds)
        assertEquals(480, suggestion.suggestedDurationSeconds) // median 460 -> 8 min
        assertEquals(460, suggestion.medianActualSeconds)
        assertEquals(3, suggestion.sampleCount)
        assertTrue(suggestion.isLonger)
    }

    @Test
    fun analyzeRoutine_detectsConsistentlyShorterStep() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Méditation", emoji = "🕯️", durationSeconds = 600),
            ),
        )
        val logs = listOf(
            makeLog(1L, completedAtMillis = 1000L, steps = listOf(makeStep("Méditation", 600, 350))),
            makeLog(2L, completedAtMillis = 2000L, steps = listOf(makeStep("Méditation", 600, 370))),
            makeLog(3L, completedAtMillis = 3000L, steps = listOf(makeStep("Méditation", 600, 360))),
            makeLog(4L, completedAtMillis = 4000L, steps = listOf(makeStep("Méditation", 600, 345))),
        )

        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, logs)

        assertEquals(1, suggestions.size)
        val suggestion = suggestions.first()
        assertEquals(360, suggestion.suggestedDurationSeconds) // 6 min
        assertFalse(suggestion.isLonger)
        assertEquals(-240, suggestion.deltaSeconds)
    }

    @Test
    fun analyzeRoutine_ignoresSkippedStepsAndSubActionsAndOtherRoutines() {
        val routine = makeRoutine(
            routineId = 1L,
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Lecture", emoji = "📖", durationSeconds = 300),
            ),
        )
        val logs = listOf(
            // 2 real non-skipped samples on routine 1 (below minimum of 3)
            makeLog(1L, routineId = 1L, completedAtMillis = 1000L, steps = listOf(makeStep("Lecture", 300, 480))),
            makeLog(2L, routineId = 1L, completedAtMillis = 2000L, steps = listOf(makeStep("Lecture", 300, 500))),
            // 3rd is skipped -> must be ignored
            makeLog(3L, routineId = 1L, completedAtMillis = 3000L, steps = listOf(makeStep("Lecture", 300, 520, wasSkipped = true))),
            // 4th is a sub-action -> must be ignored
            makeLog(4L, routineId = 1L, completedAtMillis = 4000L, steps = listOf(makeStep("Lecture", 300, 540, isSubAction = true))),
            // 5th belongs to another routine -> must be ignored
            makeLog(5L, routineId = 2L, completedAtMillis = 5000L, steps = listOf(makeStep("Lecture", 300, 540))),
        )

        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, logs)

        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun analyzeRoutine_ignoresIsolatedOutlierAndInconsistentDurations() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Café", emoji = "☕", durationSeconds = 300),
                RoutineActionEntity(id = 11L, routineId = 1L, title = "Journal", emoji = "📓", durationSeconds = 300),
            ),
        )
        val logs = listOf(
            // Café: 1 huge outlier (user forgot timer) and 2 normal sessions -> median is 305 -> no suggestion
            makeLog(1L, completedAtMillis = 1000L, steps = listOf(makeStep("Café", 300, 2400), makeStep("Journal", 300, 150))),
            makeLog(2L, completedAtMillis = 2000L, steps = listOf(makeStep("Café", 300, 305), makeStep("Journal", 300, 480))),
            makeLog(3L, completedAtMillis = 3000L, steps = listOf(makeStep("Café", 300, 298), makeStep("Journal", 300, 140))),
            makeLog(4L, completedAtMillis = 4000L, steps = listOf(makeStep("Café", 300, 300), makeStep("Journal", 300, 470))),
            makeLog(5L, completedAtMillis = 5000L, steps = listOf(makeStep("Café", 300, 302), makeStep("Journal", 300, 460))),
        )

        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, logs)

        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun analyzeRoutine_usesMostRecentWindowAndIgnoresOldHistory() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Douche", emoji = "🚿", durationSeconds = 300),
            ),
        )
        // Old logs (timestamps 1..10): took 8 min (480s)
        val oldLogs = (1L..10L).map { idx ->
            makeLog(idx, completedAtMillis = idx * 1000L, steps = listOf(makeStep("Douche", 300, 480)))
        }
        // 10 most recent logs (timestamps 101..110): right on time at 5 min (300s)
        val recentLogs = (11L..20L).map { idx ->
            makeLog(idx, completedAtMillis = (idx + 100L) * 1000L, steps = listOf(makeStep("Douche", 300, 300)))
        }

        // Deliberately pass unsorted logs to ensure analyzer sorts by completedAtMillis descending
        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, oldLogs + recentLogs)

        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun analyzeRoutine_ignoresDisabledActionsAndDuplicateTitles() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Pause", emoji = "😮‍💨", durationSeconds = 120, isEnabled = false),
                RoutineActionEntity(id = 11L, routineId = 1L, title = "Respiration", emoji = "🌬️", durationSeconds = 120),
                RoutineActionEntity(id = 12L, routineId = 1L, title = "respiration", emoji = "🌬️", durationSeconds = 120),
            ),
        )
        val logs = (1L..4L).map { idx ->
            makeLog(
                idx,
                completedAtMillis = idx * 1000L,
                steps = listOf(
                    makeStep("Pause", 120, 300),
                    makeStep("Respiration", 120, 300),
                ),
            )
        }

        val suggestions = DurationSuggestionAnalyzer.analyzeRoutine(routine, logs)

        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun analyzeRoutine_suppressesDismissedSuggestionUntilHabitsShiftSignificantly() {
        val routine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Étirements", emoji = "🧘", durationSeconds = 300),
            ),
        )
        val dismissed = setOf(
            DismissedDurationSuggestion(
                routineId = 1L,
                normalizedActionTitle = "étirements",
                dismissedPlannedSeconds = 300,
                dismissedSuggestedSeconds = 420, // dismissed suggestion of 7 min
            ),
        )

        // Slight drift to 8 min (480s): shift = 60s < 20% of 420s (84s) -> stays suppressed
        val minorDriftLogs = (1L..4L).map { idx ->
            makeLog(idx, completedAtMillis = idx * 1000L, steps = listOf(makeStep("Étirements", 300, 470)))
        }
        assertTrue(
            DurationSuggestionAnalyzer.analyzeRoutine(routine, minorDriftLogs, dismissed).isEmpty(),
        )

        // Major drift to 9 min (540s): shift = 120s >= 84s -> reappears
        val majorDriftLogs = (1L..4L).map { idx ->
            makeLog(idx, completedAtMillis = idx * 1000L, steps = listOf(makeStep("Étirements", 300, 540)))
        }
        val reappeared = DurationSuggestionAnalyzer.analyzeRoutine(routine, majorDriftLogs, dismissed)
        assertEquals(1, reappeared.size)
        assertEquals(540, reappeared.first().suggestedDurationSeconds)

        // Direction flip to shorter (3 min = 180s) -> reappears
        val flippedLogs = (1L..4L).map { idx ->
            makeLog(idx, completedAtMillis = idx * 1000L, steps = listOf(makeStep("Étirements", 300, 180)))
        }
        val flipped = DurationSuggestionAnalyzer.analyzeRoutine(routine, flippedLogs, dismissed)
        assertEquals(1, flipped.size)
        assertEquals(180, flipped.first().suggestedDurationSeconds)

        // User manually changed planned duration to 360s, habit is still 480s -> old dismissal invalidated
        val editedRoutine = makeRoutine(
            actions = listOf(
                RoutineActionEntity(id = 10L, routineId = 1L, title = "Étirements", emoji = "🧘", durationSeconds = 360),
            ),
        )
        val afterEdit = DurationSuggestionAnalyzer.analyzeRoutine(editedRoutine, minorDriftLogs, dismissed)
        assertEquals(1, afterEdit.size)
        assertEquals(480, afterEdit.first().suggestedDurationSeconds)
    }

    @Test
    fun encodeAndDecodeDismissedSuggestions_roundTripsAndSkipsMalformedEntries() {
        val original = setOf(
            DismissedDurationSuggestion(
                routineId = 4L,
                normalizedActionTitle = "étirements | dos",
                dismissedPlannedSeconds = 300,
                dismissedSuggestedSeconds = 480,
            ),
            DismissedDurationSuggestion(
                routineId = 7L,
                normalizedActionTitle = "verre d'eau",
                dismissedPlannedSeconds = 60,
                dismissedSuggestedSeconds = 90,
            ),
        )

        val encoded = DurationSuggestionAnalyzer.encodeDismissedSuggestions(original)
        val decoded = DurationSuggestionAnalyzer.decodeDismissedSuggestions(
            encoded + setOf("bad", "abc|10|20|title", "1|-5|30|neg", "2|60|90|   "),
        )

        assertEquals(original, decoded)
    }
}
