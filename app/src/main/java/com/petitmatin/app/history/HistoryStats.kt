package com.petitmatin.app.history

import com.petitmatin.app.data.local.CompletionLogWithSteps
import kotlin.math.roundToInt

data class ActionHistoryStat(
    val title: String,
    val emoji: String,
    val totalCount: Int,
    val completedCount: Int,
    val skippedCount: Int,
    val averageActualSeconds: Int,
) {
    val completionRate: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()

    val skipRate: Float
        get() = if (totalCount == 0) 0f else skippedCount.toFloat() / totalCount.toFloat()

    val completionPercent: Int
        get() = (completionRate * 100f).roundToInt()

    val isFrequentlySkipped: Boolean
        get() = skippedCount >= 1 && skipRate >= 0.35f
}

object HistoryStatsCalculator {
    fun computeActionStats(logs: List<CompletionLogWithSteps>): List<ActionHistoryStat> {
        val allSteps = logs.flatMap { it.sortedSteps }
        if (allSteps.isEmpty()) return emptyList()

        return allSteps
            .groupBy { it.actionTitle.trim().lowercase() }
            .values
            .map { group ->
                val latest = group.first()
                val completed = group.filter { !it.wasSkipped }
                val skippedCount = group.size - completed.size
                val avgSeconds = if (completed.isNotEmpty()) {
                    completed.sumOf { it.actualDurationSeconds } / completed.size
                } else {
                    latest.plannedDurationSeconds
                }
                ActionHistoryStat(
                    title = latest.actionTitle.trim(),
                    emoji = latest.actionEmoji,
                    totalCount = group.size,
                    completedCount = completed.size,
                    skippedCount = skippedCount,
                    averageActualSeconds = avgSeconds,
                )
            }
            .sortedWith(
                compareByDescending<ActionHistoryStat> { it.isFrequentlySkipped }
                    .thenByDescending { it.skipRate }
                    .thenByDescending { it.totalCount }
                    .thenBy { it.title.lowercase() },
            )
    }
}
