package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogEntity
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitAnalyticsCalculatorTest {

    @Test
    fun habitStrengthGrowsSmoothlyAndDecaysGentlyOnMissedDay() {
        val today = LocalDate.of(2026, 12, 25)

        // 1 day done -> small seed (~5%)
        val oneDay = HabitAnalyticsCalculator.computeHabitStrengthPercent(setOf(today), today)
        assertEquals(5, oneDay)
        assertEquals(HabitStage.SEED, HabitStage.fromStrength(oneDay))

        // 7 consecutive days -> ~31% (Prend forme)
        val weekDates = (0L..6L).map { today.minusDays(it) }.toSet()
        val weekScore = HabitAnalyticsCalculator.computeHabitStrengthPercent(weekDates, today)
        assertTrue("Expected ~31%, got $weekScore", weekScore in 28..35)
        assertEquals(HabitStage.SPROUT, HabitStage.fromStrength(weekScore))

        // 30 consecutive days -> ~80% (Habitude ancrée)
        val monthDates = (0L..29L).map { today.minusDays(it) }.toSet()
        val monthScore = HabitAnalyticsCalculator.computeHabitStrengthPercent(monthDates, today)
        assertTrue("Expected ~80%, got $monthScore", monthScore in 76..84)
        assertEquals(HabitStage.ANCHORED, HabitStage.fromStrength(monthScore))

        // Missing today after 29 consecutive days barely dips strength (no broken streak penalty!)
        val missedTodayDates = (1L..29L).map { today.minusDays(it) }.toSet()
        val missedScore = HabitAnalyticsCalculator.computeHabitStrengthPercent(missedTodayDates, today)
        assertTrue("Expected gentle dip (>70%), got $missedScore", missedScore in 72..78)
    }

    @Test
    fun buildsWeeklyMonthlyAndYearlyChartsWithActionFilter() {
        val today = LocalDate.of(2026, 12, 25) // Friday
        val logs = listOf(
            CompletionLogWithSteps(
                log = CompletionLogEntity(1, 1, "Matin", "☀️", "2026-12-25", 1000L, 120, 1, 2),
                steps = listOf(
                    CompletionStepLogEntity(1, 1, "Eau", "💧", 60, 60, wasSkipped = false, stepOrder = 0),
                    CompletionStepLogEntity(2, 1, "Yoga", "🧘", 300, 0, wasSkipped = true, stepOrder = 1),
                ),
            ),
            CompletionLogWithSteps(
                log = CompletionLogEntity(2, 1, "Matin", "☀️", "2026-11-10", 2000L, 60, 1, 1),
                steps = listOf(
                    CompletionStepLogEntity(3, 2, "Eau", "💧", 60, 55, wasSkipped = false, stepOrder = 0),
                ),
            ),
        )

        val weekAll = HabitAnalyticsCalculator.buildChartSeries(logs, ChartPeriod.WEEK, 0, null, today)
        assertEquals(7, weekAll.bars.size)
        assertEquals(1, weekAll.totalCompleted)
        assertEquals(1, weekAll.totalSkipped)

        val yearWater = HabitAnalyticsCalculator.buildChartSeries(logs, ChartPeriod.YEAR, 0, "Eau", today)
        assertEquals(12, yearWater.bars.size)
        assertEquals(2, yearWater.totalCompleted)
        assertEquals(0, yearWater.totalSkipped)
        assertEquals(1, yearWater.bars[10].completedCount) // November (index 10)
        assertEquals(1, yearWater.bars[11].completedCount) // December (index 11)

        val monthAll = HabitAnalyticsCalculator.buildChartSeries(logs, ChartPeriod.MONTH, 0, null, today)
        assertEquals(31, monthAll.bars.size)
        assertEquals(1, monthAll.bars[24].completedCount) // Day 25 (index 24)
        assertEquals(1, monthAll.bars[24].skippedCount)
    }

    @Test
    fun monthlyChartLabelsStayWellSpacedForAllMonthLengths() {
        val dec31 = HabitAnalyticsCalculator.buildChartSeries(
            logs = emptyList(),
            period = ChartPeriod.MONTH,
            today = LocalDate.of(2026, 12, 15),
        )
        assertEquals(
            listOf("1", "5", "10", "15", "20", "25", "31"),
            dec31.bars.filter { it.showLabel }.map { it.label },
        )

        val nov30 = HabitAnalyticsCalculator.buildChartSeries(
            logs = emptyList(),
            period = ChartPeriod.MONTH,
            today = LocalDate.of(2026, 11, 15),
        )
        assertEquals(
            listOf("1", "5", "10", "15", "20", "25", "30"),
            nov30.bars.filter { it.showLabel }.map { it.label },
        )

        val feb28 = HabitAnalyticsCalculator.buildChartSeries(
            logs = emptyList(),
            period = ChartPeriod.MONTH,
            today = LocalDate.of(2026, 2, 15),
        )
        assertEquals(
            listOf("1", "5", "10", "15", "20", "25", "28"),
            feb28.bars.filter { it.showLabel }.map { it.label },
        )

        val feb29 = HabitAnalyticsCalculator.buildChartSeries(
            logs = emptyList(),
            period = ChartPeriod.MONTH,
            today = LocalDate.of(2028, 2, 15),
        )
        assertEquals(
            listOf("1", "5", "10", "15", "20", "25", "29"),
            feb29.bars.filter { it.showLabel }.map { it.label },
        )
    }

    @Test
    fun prioritiesPinToTopFilterChartAndIncludeUnstartedRoutineActions() {
        val today = LocalDate.of(2026, 12, 25)
        val logs = (0L..9L).map { offset ->
            val date = today.minusDays(offset).toString()
            CompletionLogWithSteps(
                log = CompletionLogEntity(offset + 1, 1, "Matin", "☀️", date, 1000L + offset, 300, 2, 2),
                steps = listOf(
                    CompletionStepLogEntity(offset * 3 + 1, offset + 1, "Se brosser les dents", "🪥", 120, 120, wasSkipped = false, stepOrder = 0),
                    CompletionStepLogEntity(offset * 3 + 2, offset + 1, "Boire un verre d'eau", "💧", 60, 60, wasSkipped = false, stepOrder = 1),
                ) + if (offset == 0L) {
                    listOf(
                        CompletionStepLogEntity(offset * 3 + 3, offset + 1, "Leçon de langue", "🗣️", 600, 600, wasSkipped = false, stepOrder = 2),
                    )
                } else {
                    emptyList()
                },
            )
        }

        val insights = HabitAnalyticsCalculator.computeHabitInsights(logs, today)
        // Without priorities, daily habits drown out the newly started language lesson
        assertEquals("Leçon de langue", insights.last().title)

        val routineCandidates = listOf(
            HabitCandidate("Se brosser les dents", "🪥", 120),
            HabitCandidate("Leçon de langue", "🗣️", 600),
            HabitCandidate("Étirements doux", "🧘", 300),
        )
        val priorities = setOf("  leçon de langue ", "étirements doux")

        // In "Toutes" tab, priorities float to the top (even unstarted ones at 0%)
        val allOrdered = HabitAnalyticsCalculator.buildDisplayedInsights(
            insights = insights,
            priorityTitles = priorities,
            routineCandidates = routineCandidates,
            onlyPriorities = false,
        )
        assertEquals(
            listOf("Leçon de langue", "Étirements doux", "Boire un verre d'eau", "Se brosser les dents"),
            allOrdered.map { it.title },
        )
        assertEquals(0, allOrdered[1].strengthPercent)
        assertEquals(HabitStage.SEED, allOrdered[1].stage)

        // In "Priorités" tab, only pinned habits are returned
        val prioritiesOnly = HabitAnalyticsCalculator.buildDisplayedInsights(
            insights = insights,
            priorityTitles = priorities,
            routineCandidates = routineCandidates,
            onlyPriorities = true,
        )
        assertEquals(listOf("Leçon de langue", "Étirements doux"), prioritiesOnly.map { it.title })

        // Chart restricted to priority habits ignores daily habits
        val priorityChart = HabitAnalyticsCalculator.buildChartSeries(
            logs = logs,
            period = ChartPeriod.MONTH,
            today = today,
            allowedActionTitles = priorities,
        )
        assertEquals(1, priorityChart.totalCompleted)
        assertEquals(0, priorityChart.totalSkipped)

        // Empty allowed set renders a clean empty chart (does not fall back to all habits)
        val emptyPriorityChart = HabitAnalyticsCalculator.buildChartSeries(
            logs = logs,
            period = ChartPeriod.MONTH,
            today = today,
            allowedActionTitles = emptySet(),
        )
        assertEquals(0, emptyPriorityChart.totalCompleted)
        assertEquals(0, emptyPriorityChart.totalSkipped)

        // Selectable list deduplicates history + routine candidates case-insensitively
        val selectable = HabitAnalyticsCalculator.collectSelectableHabits(insights, routineCandidates)
        assertEquals(
            listOf("Boire un verre d'eau", "Étirements doux", "Leçon de langue", "Se brosser les dents"),
            selectable.map { it.title },
        )
    }
}
