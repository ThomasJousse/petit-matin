package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.RoutineWithActions
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class DurationSuggestion(
    val routineId: Long,
    val actionId: Long,
    val actionTitle: String,
    val actionEmoji: String,
    val currentDurationSeconds: Int,
    val suggestedDurationSeconds: Int,
    val medianActualSeconds: Int,
    val sampleCount: Int,
) {
    val deltaSeconds: Int
        get() = suggestedDurationSeconds - currentDurationSeconds

    val isLonger: Boolean
        get() = suggestedDurationSeconds > currentDurationSeconds
}

data class DismissedDurationSuggestion(
    val routineId: Long,
    val normalizedActionTitle: String,
    val dismissedPlannedSeconds: Int,
    val dismissedSuggestedSeconds: Int,
)

object DurationSuggestionAnalyzer {
    const val MIN_DURATION_SECONDS = 15
    const val MAX_DURATION_SECONDS = 90 * 60
    const val RECENT_SESSIONS_LIMIT = 10
    const val MAX_SAMPLES_PER_STEP = 8
    const val MIN_SAMPLES = 3
    const val MIN_CONSISTENCY_RATIO = 0.65
    const val MIN_RELATIVE_DIFF = 0.20
    const val PER_SAMPLE_RELATIVE_DIFF = 0.12
    const val PER_SAMPLE_MIN_DELTA_SECONDS = 10
    const val REDISPLAY_RELATIVE_SHIFT = 0.20
    const val REDISPLAY_MIN_SHIFT_SECONDS = 30

    fun normalizeTitle(title: String): String = title.trim().lowercase()

    /**
     * Rounds a raw duration in seconds to a clean, human-friendly duration aligned with the
     * routine editor picker (15s steps under 1 min, 30s steps under 3 min, 1 min steps under
     * 20 min, and 5 min steps at 20 min and above).
     */
    fun roundSuggestedDurationSeconds(rawSeconds: Int): Int {
        val clamped = rawSeconds.coerceIn(MIN_DURATION_SECONDS, MAX_DURATION_SECONDS)
        val step = when {
            clamped < 60 -> 15
            clamped < 180 -> 30
            clamped < 1200 -> 60
            else -> 300
        }
        val rounded = (clamped.toDouble() / step.toDouble()).roundToInt() * step
        return rounded.coerceIn(MIN_DURATION_SECONDS, MAX_DURATION_SECONDS)
    }

    /**
     * Analyzes recent completion logs for [routineWithActions] and returns gentle duration
     * adjustment suggestions for enabled, non-skipped steps whose actual duration consistently
     * differs from the currently planned duration.
     */
    fun analyzeRoutine(
        routineWithActions: RoutineWithActions,
        allLogs: List<CompletionLogWithSteps>,
        dismissedSuggestions: Set<DismissedDurationSuggestion> = emptySet(),
    ): List<DurationSuggestion> {
        val routineId = routineWithActions.routine.id
        val enabledActions = routineWithActions.enabledActions
        if (enabledActions.isEmpty()) return emptyList()

        val recentRoutineLogs = allLogs
            .asSequence()
            .filter { it.log.routineId == routineId }
            .sortedWith(
                compareByDescending<CompletionLogWithSteps> { it.log.completedAtMillis }
                    .thenByDescending { it.log.id },
            )
            .take(RECENT_SESSIONS_LIMIT)
            .toList()

        if (recentRoutineLogs.size < MIN_SAMPLES) return emptyList()

        val samplesByTitle = LinkedHashMap<String, MutableList<Int>>()
        for (logWithSteps in recentRoutineLogs) {
            val seenInLog = HashSet<String>()
            for (step in logWithSteps.sortedSteps) {
                if (step.isSubAction || step.wasSkipped || step.actualDurationSeconds <= 0) continue
                val key = normalizeTitle(step.actionTitle)
                if (key.isEmpty() || !seenInLog.add(key)) continue
                val bucket = samplesByTitle.getOrPut(key) { mutableListOf() }
                if (bucket.size < MAX_SAMPLES_PER_STEP) {
                    bucket.add(step.actualDurationSeconds)
                }
            }
        }

        val enabledTitleCounts = enabledActions
            .groupingBy { normalizeTitle(it.title) }
            .eachCount()

        val dismissedByKey = dismissedSuggestions
            .filter { it.routineId == routineId }
            .associateBy { normalizeTitle(it.normalizedActionTitle) }

        val suggestions = mutableListOf<DurationSuggestion>()
        for (action in enabledActions) {
            val currentPlanned = action.durationSeconds
            if (currentPlanned <= 0) continue

            val key = normalizeTitle(action.title)
            if (key.isEmpty() || (enabledTitleCounts[key] ?: 0) != 1) continue

            val samples = samplesByTitle[key] ?: continue
            if (samples.size < MIN_SAMPLES) continue

            val medianActual = computeMedian(samples)
            val suggested = roundSuggestedDurationSeconds(medianActual)
            val absDiff = abs(suggested - currentPlanned)
            val minAbsDiff = minSignificantDiffSeconds(currentPlanned)
            val relativeDiff = absDiff.toDouble() / currentPlanned.toDouble()
            if (absDiff < minAbsDiff || relativeDiff < MIN_RELATIVE_DIFF) continue

            val isLonger = suggested > currentPlanned
            val perSampleMinDelta = max(
                PER_SAMPLE_MIN_DELTA_SECONDS,
                (currentPlanned * PER_SAMPLE_RELATIVE_DIFF).roundToInt(),
            )
            val consistentCount = samples.count { actual ->
                if (isLonger) {
                    actual >= currentPlanned + perSampleMinDelta
                } else {
                    actual <= currentPlanned - perSampleMinDelta
                }
            }
            val consistencyRatio = consistentCount.toDouble() / samples.size.toDouble()
            if (consistencyRatio < MIN_CONSISTENCY_RATIO) continue

            val suggestion = DurationSuggestion(
                routineId = routineId,
                actionId = action.id,
                actionTitle = action.title,
                actionEmoji = action.emoji,
                currentDurationSeconds = currentPlanned,
                suggestedDurationSeconds = suggested,
                medianActualSeconds = medianActual,
                sampleCount = samples.size,
            )

            val dismissed = dismissedByKey[key]
            if (dismissed == null || !isSuggestionSuppressedByDismissal(suggestion, dismissed)) {
                suggestions.add(suggestion)
            }
        }

        return suggestions
    }

    /**
     * Returns true when a previously dismissed suggestion should remain hidden because neither
     * the planned duration nor the user's real habit duration has shifted significantly.
     */
    fun isSuggestionSuppressedByDismissal(
        suggestion: DurationSuggestion,
        dismissed: DismissedDurationSuggestion,
    ): Boolean {
        if (dismissed.routineId != suggestion.routineId) return false
        if (normalizeTitle(dismissed.normalizedActionTitle) != normalizeTitle(suggestion.actionTitle)) {
            return false
        }
        // If the user explicitly changed the planned duration since dismissing, re-evaluate freely.
        if (dismissed.dismissedPlannedSeconds != suggestion.currentDurationSeconds) {
            return false
        }
        // If the direction flipped (e.g. used to take longer, now finishes faster), show again.
        val dismissedWasLonger = dismissed.dismissedSuggestedSeconds > dismissed.dismissedPlannedSeconds
        val currentIsLonger = suggestion.suggestedDurationSeconds > suggestion.currentDurationSeconds
        if (dismissedWasLonger != currentIsLonger) {
            return false
        }
        // Otherwise stay hidden unless the new suggested duration shifted significantly.
        val shift = abs(suggestion.suggestedDurationSeconds - dismissed.dismissedSuggestedSeconds)
        val requiredShift = max(
            REDISPLAY_MIN_SHIFT_SECONDS,
            (dismissed.dismissedSuggestedSeconds * REDISPLAY_RELATIVE_SHIFT).roundToInt(),
        )
        return shift < requiredShift
    }

    fun encodeDismissedSuggestion(entry: DismissedDurationSuggestion): String {
        val safeTitle = normalizeTitle(entry.normalizedActionTitle)
            .replace('\n', ' ')
            .replace('\r', ' ')
        return "${entry.routineId}|${entry.dismissedPlannedSeconds}|${entry.dismissedSuggestedSeconds}|$safeTitle"
    }

    fun encodeDismissedSuggestions(entries: Collection<DismissedDurationSuggestion>): Set<String> {
        return entries
            .filter { it.routineId > 0L && normalizeTitle(it.normalizedActionTitle).isNotEmpty() }
            .map(::encodeDismissedSuggestion)
            .toSet()
    }

    fun decodeDismissedSuggestions(rawEntries: Set<String>): Set<DismissedDurationSuggestion> {
        if (rawEntries.isEmpty()) return emptySet()
        val decoded = LinkedHashMap<Pair<Long, String>, DismissedDurationSuggestion>()
        for (raw in rawEntries) {
            val parts = raw.split("|", limit = 4)
            if (parts.size != 4) continue
            val routineId = parts[0].toLongOrNull() ?: continue
            val planned = parts[1].toIntOrNull() ?: continue
            val suggested = parts[2].toIntOrNull() ?: continue
            val title = normalizeTitle(parts[3])
            if (routineId <= 0L || planned <= 0 || suggested <= 0 || title.isEmpty()) continue
            decoded[routineId to title] = DismissedDurationSuggestion(
                routineId = routineId,
                normalizedActionTitle = title,
                dismissedPlannedSeconds = planned,
                dismissedSuggestedSeconds = suggested,
            )
        }
        return decoded.values.toSet()
    }

    private fun minSignificantDiffSeconds(currentPlannedSeconds: Int): Int = when {
        currentPlannedSeconds < 60 -> 15
        currentPlannedSeconds < 180 -> 30
        else -> 60
    }

    private fun computeMedian(values: List<Int>): Int {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToInt()
        }
    }
}
