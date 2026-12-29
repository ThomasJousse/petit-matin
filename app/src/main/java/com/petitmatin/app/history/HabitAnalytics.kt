package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogWithSteps
import java.text.Collator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

enum class HabitStage(val label: String, val emoji: String) {
    SEED("Petite graine", "🌱"),
    SPROUT("Prend forme", "🌿"),
    GROWING("Bien installée", "🪴"),
    ANCHORED("Habitude ancrée", "🌳"),
    NATURAL("Réflexe tout doux", "✨"),
    ;

    companion object {
        fun fromStrength(percent: Int): HabitStage = when {
            percent < 20 -> SEED
            percent < 45 -> SPROUT
            percent < 70 -> GROWING
            percent < 90 -> ANCHORED
            else -> NATURAL
        }
    }
}

enum class ChartPeriod(val label: String) {
    WEEK("Semaine"),
    MONTH("Mois"),
    YEAR("Année"),
}

data class ChartBar(
    val label: String,
    val showLabel: Boolean,
    val completedCount: Int,
    val skippedCount: Int,
    val isCurrent: Boolean,
)

data class ChartSeriesData(
    val periodTitle: String,
    val bars: List<ChartBar>,
    val totalCompleted: Int,
    val totalSkipped: Int,
) {
    val maxBarTotal: Int
        get() = bars.maxOfOrNull { it.completedCount + it.skippedCount }?.coerceAtLeast(1) ?: 1
}

data class HabitCandidate(
    val title: String,
    val emoji: String,
    val plannedSeconds: Int = 0,
)

data class ActionHabitInsight(
    val title: String,
    val emoji: String,
    val strengthPercent: Int,
    val stage: HabitStage,
    val totalCount: Int,
    val completedCount: Int,
    val skippedCount: Int,
    val averageActualSeconds: Int,
    val activeDaysCount: Int,
) {
    val skipRate: Float
        get() = if (totalCount == 0) 0f else skippedCount.toFloat() / totalCount.toFloat()

    val isFrequentlySkipped: Boolean
        get() = skippedCount >= 1 && skipRate >= 0.35f
}

object HabitAnalyticsCalculator {
    /**
     * Smooth exponential moving average per day (similar to Loop Habit Tracker):
     * - 7 days done -> ~31%
     * - 14 days done -> ~53%
     * - 30 days done -> ~80%
     * - 1 missed day from 80% -> ~76% (gentle decay, no harsh broken-streak reset)
     */
    private const val DAILY_ALPHA = 0.052
    private const val MAX_LOOKBACK_DAYS = 180L

    fun normalizeTitle(title: String): String = title.trim().lowercase()

    fun collectSelectableHabits(
        routineCandidates: List<HabitCandidate>,
        libraryCandidates: List<HabitCandidate> = emptyList(),
    ): List<HabitCandidate> {
        val byKey = LinkedHashMap<String, HabitCandidate>()
        routineCandidates.forEach { candidate ->
            val key = normalizeTitle(candidate.title)
            if (key.isNotEmpty() && key !in byKey) {
                byKey[key] = HabitCandidate(
                    title = candidate.title.trim(),
                    emoji = candidate.emoji.ifEmpty { "✨" },
                    plannedSeconds = candidate.plannedSeconds,
                )
            }
        }
        libraryCandidates.forEach { candidate ->
            val key = normalizeTitle(candidate.title)
            if (key.isNotEmpty() && key !in byKey) {
                byKey[key] = HabitCandidate(
                    title = candidate.title.trim(),
                    emoji = candidate.emoji.ifEmpty { "✨" },
                    plannedSeconds = candidate.plannedSeconds,
                )
            }
        }
        val frenchCollator = Collator.getInstance(Locale.FRANCE).apply {
            strength = Collator.PRIMARY
        }
        return byKey.values.sortedWith(Comparator { a, b -> frenchCollator.compare(a.title, b.title) })
    }

    fun buildDisplayedInsights(
        insights: List<ActionHabitInsight>,
        priorityTitles: Set<String>,
        routineCandidates: List<HabitCandidate> = emptyList(),
        libraryCandidates: List<HabitCandidate> = emptyList(),
        onlyPriorities: Boolean = false,
        onlySkipped: Boolean = false,
    ): List<ActionHabitInsight> {
        val normalizedPriorities = priorityTitles
            .map(::normalizeTitle)
            .filter { it.isNotEmpty() }
            .toSet()

        val byKey = LinkedHashMap<String, ActionHabitInsight>()
        insights.forEach { insight ->
            val key = normalizeTitle(insight.title)
            if (key.isNotEmpty()) {
                byKey[key] = insight
            }
        }

        // Include pinned habits coming from routines or the action library even before their first recorded completion
        if (normalizedPriorities.isNotEmpty()) {
            (routineCandidates + libraryCandidates).forEach { candidate ->
                val key = normalizeTitle(candidate.title)
                if (key in normalizedPriorities && key !in byKey) {
                    byKey[key] = ActionHabitInsight(
                        title = candidate.title.trim(),
                        emoji = candidate.emoji.ifEmpty { "✨" },
                        strengthPercent = 0,
                        stage = HabitStage.SEED,
                        totalCount = 0,
                        completedCount = 0,
                        skippedCount = 0,
                        averageActualSeconds = candidate.plannedSeconds,
                        activeDaysCount = 0,
                    )
                }
            }
        }

        val frenchCollator = Collator.getInstance(Locale.FRANCE).apply {
            strength = Collator.PRIMARY
        }
        return byKey.values
            .filter { insight ->
                val isPriority = normalizeTitle(insight.title) in normalizedPriorities
                val matchesTab = if (onlyPriorities) isPriority else true
                val matchesSkipped = if (onlySkipped) insight.skippedCount > 0 else true
                matchesTab && matchesSkipped
            }
            .sortedWith(
                compareByDescending<ActionHabitInsight> { normalizeTitle(it.title) in normalizedPriorities }
                    .thenByDescending { it.strengthPercent }
                    .thenByDescending { it.completedCount }
                    .thenComparator { a, b -> frenchCollator.compare(a.title, b.title) },
            )
    }

    fun computeHabitStrengthPercent(
        completedDates: Set<LocalDate>,
        today: LocalDate = LocalDate.now(),
    ): Int {
        if (completedDates.isEmpty()) return 0
        val validDates = completedDates.filter { !it.isAfter(today) }.toSet()
        if (validDates.isEmpty()) return 0

        val earliest = validDates.min()
        val floorDate = today.minusDays(MAX_LOOKBACK_DAYS)
        val startDate = if (earliest.isBefore(floorDate)) floorDate else earliest

        var score = 0.0
        var cursor = startDate
        while (!cursor.isAfter(today)) {
            val doneToday = if (cursor in validDates) 1.0 else 0.0
            score = score * (1.0 - DAILY_ALPHA) + doneToday * DAILY_ALPHA
            cursor = cursor.plusDays(1)
        }
        return (score * 100.0).roundToInt().coerceIn(0, 100)
    }

    fun computeHabitInsights(
        logs: List<CompletionLogWithSteps>,
        today: LocalDate = LocalDate.now(),
    ): List<ActionHabitInsight> {
        data class StepRecord(
            val date: LocalDate,
            val title: String,
            val emoji: String,
            val plannedSeconds: Int,
            val actualSeconds: Int,
            val wasSkipped: Boolean,
        )

        val records = logs.flatMap { logWithSteps ->
            val date = runCatching { LocalDate.parse(logWithSteps.log.completedDate) }.getOrNull()
                ?: return@flatMap emptyList()
            logWithSteps.sortedSteps.map { step ->
                StepRecord(
                    date = date,
                    title = step.actionTitle.trim(),
                    emoji = step.actionEmoji,
                    plannedSeconds = step.plannedDurationSeconds,
                    actualSeconds = step.actualDurationSeconds,
                    wasSkipped = step.wasSkipped,
                )
            }
        }

        if (records.isEmpty()) return emptyList()

        return records
            .groupBy { it.title.lowercase() }
            .values
            .map { group ->
                val latest = group.first()
                val completed = group.filter { !it.wasSkipped }
                val completedDates = completed.map { it.date }.toSet()
                val strength = computeHabitStrengthPercent(completedDates, today)
                val avgSeconds = if (completed.isNotEmpty()) {
                    completed.sumOf { it.actualSeconds } / completed.size
                } else {
                    latest.plannedSeconds
                }
                ActionHabitInsight(
                    title = latest.title,
                    emoji = latest.emoji,
                    strengthPercent = strength,
                    stage = HabitStage.fromStrength(strength),
                    totalCount = group.size,
                    completedCount = completed.size,
                    skippedCount = group.size - completed.size,
                    averageActualSeconds = avgSeconds,
                    activeDaysCount = completedDates.size,
                )
            }
            .sortedWith(
                compareByDescending<ActionHabitInsight> { it.strengthPercent }
                    .thenByDescending { it.completedCount }
                    .thenBy { it.title.lowercase() },
            )
    }

    fun buildChartSeries(
        logs: List<CompletionLogWithSteps>,
        period: ChartPeriod,
        periodOffset: Int = 0,
        actionTitleFilter: String? = null,
        today: LocalDate = LocalDate.now(),
        allowedActionTitles: Set<String>? = null,
    ): ChartSeriesData {
        val normalizedFilter = actionTitleFilter?.let(::normalizeTitle)?.takeIf { it.isNotEmpty() }
        val normalizedAllowed = allowedActionTitles
            ?.map(::normalizeTitle)
            ?.filter { it.isNotEmpty() }
            ?.toSet()

        // Pair each step (or log if legacy without steps) with its date and whether it was completed or skipped
        data class EventPoint(val date: LocalDate, val completed: Boolean)

        val points = logs.flatMap { lws ->
            val date = runCatching { LocalDate.parse(lws.log.completedDate) }.getOrNull()
                ?: return@flatMap emptyList()
            val steps = lws.sortedSteps
            if (normalizedFilter != null) {
                steps
                    .filter { normalizeTitle(it.actionTitle) == normalizedFilter }
                    .map { EventPoint(date, !it.wasSkipped) }
            } else if (normalizedAllowed != null) {
                if (normalizedAllowed.isEmpty()) {
                    emptyList()
                } else {
                    steps
                        .filter { normalizeTitle(it.actionTitle) in normalizedAllowed }
                        .map { EventPoint(date, !it.wasSkipped) }
                }
            } else if (steps.isNotEmpty()) {
                steps.map { EventPoint(date, !it.wasSkipped) }
            } else {
                // Legacy v1 logs without step rows: represent completed/skipped counts
                List(lws.log.completedStepsCount) { EventPoint(date, true) } +
                    List((lws.log.totalStepsCount - lws.log.completedStepsCount).coerceAtLeast(0)) {
                        EventPoint(date, false)
                    }
            }
        }

        val byDate = points.groupBy { it.date }

        return when (period) {
            ChartPeriod.WEEK -> {
                val weekMonday = today
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .plusWeeks(periodOffset.toLong())
                val weekSunday = weekMonday.plusDays(6)
                val dayLetters = listOf("L", "M", "M", "J", "V", "S", "D")
                val bars = (0L..6L).map { idx ->
                    val d = weekMonday.plusDays(idx)
                    val list = byDate[d].orEmpty()
                    ChartBar(
                        label = dayLetters[idx.toInt()],
                        showLabel = true,
                        completedCount = list.count { it.completed },
                        skippedCount = list.count { !it.completed },
                        isCurrent = d == today,
                    )
                }
                val fmtDay = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
                val title = "${weekMonday.format(fmtDay)} – ${weekSunday.format(fmtDay)}"
                ChartSeriesData(
                    periodTitle = title,
                    bars = bars,
                    totalCompleted = bars.sumOf { it.completedCount },
                    totalSkipped = bars.sumOf { it.skippedCount },
                )
            }

            ChartPeriod.MONTH -> {
                val ym = YearMonth.from(today).plusMonths(periodOffset.toLong())
                val days = ym.lengthOfMonth()
                val bars = (1..days).map { day ->
                    val d = ym.atDay(day)
                    val list = byDate[d].orEmpty()
                    val show = day == 1 || day == days || (day % 5 == 0 && days - day >= 3)
                    ChartBar(
                        label = day.toString(),
                        showLabel = show,
                        completedCount = list.count { it.completed },
                        skippedCount = list.count { !it.completed },
                        isCurrent = d == today,
                    )
                }
                val rawTitle = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE))
                val title = rawTitle.replaceFirstChar { it.titlecase(Locale.FRANCE) }
                ChartSeriesData(
                    periodTitle = title,
                    bars = bars,
                    totalCompleted = bars.sumOf { it.completedCount },
                    totalSkipped = bars.sumOf { it.skippedCount },
                )
            }

            ChartPeriod.YEAR -> {
                val year = today.year + periodOffset
                val monthLetters = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
                val pointsInYear = points.filter { it.date.year == year }
                val byMonth = pointsInYear.groupBy { it.date.monthValue }
                val bars = (1..12).map { month ->
                    val list = byMonth[month].orEmpty()
                    ChartBar(
                        label = monthLetters[month - 1],
                        showLabel = true,
                        completedCount = list.count { it.completed },
                        skippedCount = list.count { !it.completed },
                        isCurrent = year == today.year && month == today.monthValue,
                    )
                }
                ChartSeriesData(
                    periodTitle = year.toString(),
                    bars = bars,
                    totalCompleted = bars.sumOf { it.completedCount },
                    totalSkipped = bars.sumOf { it.skippedCount },
                )
            }
        }
    }
}
