package com.petitmatin.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.history.ActionHabitInsight
import com.petitmatin.app.history.ChartPeriod
import com.petitmatin.app.history.ChartSeriesData
import com.petitmatin.app.history.HabitAnalyticsCalculator
import com.petitmatin.app.history.HabitStage
import com.petitmatin.app.util.TimeFormatters

@Composable
fun HabitsScreen(
    allLogs: List<CompletionLogWithSteps>,
    modifier: Modifier = Modifier,
) {
    var selectedPeriod by remember { mutableStateOf(ChartPeriod.WEEK) }
    var periodOffset by remember { mutableIntStateOf(0) }
    var selectedActionTitle by remember { mutableStateOf<String?>(null) }
    var selectedRoutineFilter by remember { mutableStateOf<String?>(null) }
    var onlySkippedFilter by remember { mutableStateOf(false) }

    val distinctRoutines = remember(allLogs) {
        allLogs.map { it.log.routineName }.distinct()
    }

    val filteredLogs = remember(allLogs, selectedRoutineFilter) {
        if (selectedRoutineFilter == null) allLogs
        else allLogs.filter { it.log.routineName == selectedRoutineFilter }
    }

    val chartData = remember(filteredLogs, selectedPeriod, periodOffset, selectedActionTitle) {
        HabitAnalyticsCalculator.buildChartSeries(
            logs = filteredLogs,
            period = selectedPeriod,
            periodOffset = periodOffset,
            actionTitleFilter = selectedActionTitle,
        )
    }

    val habitInsights = remember(filteredLogs) {
        HabitAnalyticsCalculator.computeHabitInsights(filteredLogs)
    }

    LaunchedEffect(distinctRoutines) {
        if (selectedRoutineFilter != null && selectedRoutineFilter !in distinctRoutines) {
            selectedRoutineFilter = null
        }
    }

    LaunchedEffect(habitInsights) {
        if (selectedActionTitle != null && habitInsights.none { it.title.equals(selectedActionTitle, ignoreCase = true) }) {
            selectedActionTitle = null
        }
    }

    val displayedInsights = remember(habitInsights, onlySkippedFilter) {
        if (onlySkippedFilter) habitInsights.filter { it.skippedCount > 0 }
        else habitInsights
    }

    val anchoredCount = remember(habitInsights) {
        habitInsights.count { it.stage == HabitStage.ANCHORED || it.stage == HabitStage.NATURAL }
    }

    val frequentlySkippedCount = remember(habitInsights) {
        habitInsights.count { it.isFrequentlySkipped }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Habitudes & Évolution",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when {
                        habitInsights.isEmpty() -> "Tes habitudes poussent doucement au fil de tes routines 🌱"
                        anchoredCount == 0 -> "${habitInsights.size} habitudes en cours de suivi, à ton rythme 🌿"
                        anchoredCount == 1 -> "1 habitude déjà bien ancrée ✨"
                        else -> "$anchoredCount habitudes déjà bien ancrées ✨"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Optional routine filter row
        if (distinctRoutines.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedRoutineFilter == null,
                            onClick = {
                                selectedRoutineFilter = null
                                selectedActionTitle = null
                            },
                            label = { Text("Toutes les routines") },
                        )
                    }
                    items(distinctRoutines) { routineName ->
                        FilterChip(
                            selected = selectedRoutineFilter == routineName,
                            onClick = {
                                selectedRoutineFilter = routineName
                                selectedActionTitle = null
                            },
                            label = { Text(routineName) },
                        )
                    }
                }
            }
        }

        // Period selector (Semaine / Mois / Année)
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ChartPeriod.entries.forEachIndexed { index, period ->
                    SegmentedButton(
                        selected = selectedPeriod == period,
                        onClick = {
                            selectedPeriod = period
                            periodOffset = 0
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ChartPeriod.entries.size,
                        ),
                    ) {
                        Text(period.label)
                    }
                }
            }
        }

        // Bar chart card
        item {
            ActivityChartCard(
                chartData = chartData,
                canGoNext = periodOffset < 0,
                selectedActionTitle = selectedActionTitle,
                onPrevious = { periodOffset -= 1 },
                onNext = { if (periodOffset < 0) periodOffset += 1 },
                onClearActionFilter = { selectedActionTitle = null },
            )
        }

        // Section header for habit strength cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Force de tes habitudes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (habitInsights.isNotEmpty()) {
                    Text(
                        text = "Touche une action pour voir son graphique au-dessus. La force monte doucement avec la régularité, sans jamais retomber à zéro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !onlySkippedFilter,
                            onClick = { onlySkippedFilter = false },
                            label = { Text("Toutes (${habitInsights.size})") },
                        )
                        FilterChip(
                            selected = onlySkippedFilter,
                            onClick = { onlySkippedFilter = true },
                            label = { Text("Passées (${habitInsights.count { it.skippedCount > 0 }})") },
                        )
                    }
                }
            }
        }

        if (frequentlySkippedCount > 0 && !onlySkippedFilter) {
            item {
                val tipText = if (frequentlySkippedCount == 1) {
                    "💡 1 action a tendance à être passée. Tu peux la raccourcir ou la déplacer pour garder une routine agréable."
                } else {
                    "💡 $frequentlySkippedCount actions ont tendance à être passées. Tu peux les raccourcir ou les déplacer pour garder une routine agréable."
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = tipText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    )
                }
            }
        }

        if (displayedInsights.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = if (habitInsights.isEmpty()) {
                            "Termine une première routine pour voir pousser tes habitudes et tes graphiques ici 🌱"
                        } else {
                            "Aucune action passée pour l'instant — belle régularité douce 🌿"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                    )
                }
            }
        } else {
            items(displayedInsights, key = { it.title }) { insight ->
                val isSelected = selectedActionTitle?.equals(insight.title, ignoreCase = true) == true
                HabitStrengthCard(
                    insight = insight,
                    isSelected = isSelected,
                    onClick = {
                        selectedActionTitle = if (isSelected) null else insight.title
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ActivityChartCard(
    chartData: ChartSeriesData,
    canGoNext: Boolean,
    selectedActionTitle: String?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClearActionFilter: () -> Unit,
) {
    val completedColor = MaterialTheme.colorScheme.secondary
    val skippedColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val currentHighlightColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Période précédente")
                }
                Text(
                    text = chartData.periodTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onNext, enabled = canGoNext) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Période suivante")
                }
            }

            if (selectedActionTitle != null) {
                Surface(
                    onClick = onClearActionFilter,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Action : $selectedActionTitle",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Voir toutes les actions",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Summary legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(
                    color = completedColor,
                    text = "${chartData.totalCompleted} faite${if (chartData.totalCompleted > 1) "s" else ""}",
                )
                if (chartData.totalSkipped > 0) {
                    LegendDot(
                        color = skippedColor,
                        text = "${chartData.totalSkipped} passée${if (chartData.totalSkipped > 1) "s" else ""}",
                    )
                }
            }

            // Soft rounded Canvas bar chart
            val bars = chartData.bars
            val maxVal = chartData.maxBarTotal.toFloat()

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                if (bars.isEmpty()) return@Canvas
                val slotWidth = size.width / bars.size
                val barWidth = (slotWidth * (if (bars.size > 15) 0.62f else 0.46f))
                    .coerceIn(4.dp.toPx(), 24.dp.toPx())
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                val usableHeight = size.height - 6.dp.toPx()

                // Soft baseline
                drawLine(
                    color = trackColor,
                    start = Offset(0f, size.height - 1.dp.toPx()),
                    end = Offset(size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                )

                bars.forEachIndexed { index, bar ->
                    val x = index * slotWidth + (slotWidth - barWidth) / 2f
                    val total = bar.completedCount + bar.skippedCount

                    // Subtle background pill slot
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.45f),
                        topLeft = Offset(x, 4.dp.toPx()),
                        size = Size(barWidth, usableHeight - 4.dp.toPx()),
                        cornerRadius = corner,
                    )

                    if (total > 0) {
                        val totalHeight = ((total / maxVal) * (usableHeight - 8.dp.toPx()))
                            .coerceAtLeast(barWidth)
                        val completedHeight = if (bar.completedCount > 0) {
                            ((bar.completedCount / maxVal) * (usableHeight - 8.dp.toPx()))
                                .coerceAtLeast(barWidth * 0.8f)
                        } else {
                            0f
                        }

                        // Skipped cap behind/above
                        if (bar.skippedCount > 0) {
                            drawRoundRect(
                                color = skippedColor,
                                topLeft = Offset(x, usableHeight - totalHeight),
                                size = Size(barWidth, totalHeight),
                                cornerRadius = corner,
                            )
                        }
                        // Completed main bar
                        if (bar.completedCount > 0) {
                            drawRoundRect(
                                color = if (bar.isCurrent) currentHighlightColor else completedColor,
                                topLeft = Offset(x, usableHeight - completedHeight),
                                size = Size(barWidth, completedHeight),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // X-axis labels positioned directly under their bar without clipping multi-digit numbers
            val visibleLabels = remember(bars) {
                bars.mapIndexedNotNull { index, bar ->
                    if (bar.showLabel) index to bar else null
                }
            }
            Layout(
                content = {
                    visibleLabels.forEach { (_, bar) ->
                        Text(
                            text = bar.label,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = if (bars.size > 15) 11.sp else 12.sp,
                                fontWeight = if (bar.isCurrent) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (bar.isCurrent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { measurables, constraints ->
                val totalWidth = constraints.maxWidth
                val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                val placeables = measurables.map { it.measure(childConstraints) }
                val totalHeight = placeables.maxOfOrNull { it.height } ?: 0
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = totalWidth.toFloat() / count

                layout(totalWidth, totalHeight) {
                    placeables.forEachIndexed { i, placeable ->
                        val barIndex = visibleLabels[i].first
                        val centerX = ((barIndex + 0.5f) * slotWidth).roundToInt()
                        val x = (centerX - placeable.width / 2)
                            .coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
                        val y = (totalHeight - placeable.height) / 2
                        placeable.placeRelative(x, y)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: androidx.compose.ui.graphics.Color,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HabitStrengthCard(
    insight: ActionHabitInsight,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val ringColor = when (insight.stage) {
        HabitStage.SEED -> MaterialTheme.colorScheme.tertiary
        HabitStage.SPROUT -> MaterialTheme.colorScheme.primary
        HabitStage.GROWING, HabitStage.ANCHORED, HabitStage.NATURAL -> MaterialTheme.colorScheme.secondary
    }
    val ringTrack = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Circular habit strength ring around emoji
            Box(
                modifier = Modifier.size(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 5.dp.toPx()
                    drawArc(
                        color = ringTrack,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * (insight.strengthPercent / 100f),
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(insight.emoji, style = MaterialTheme.typography.titleLarge)
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = insight.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                    ) {
                        Text(
                            text = "${insight.stage.emoji} ${insight.stage.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (insight.isFrequentlySkipped) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = "Souvent passée",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("Faite ${insight.completedCount}×")
                        if (insight.skippedCount > 0) {
                            append(" • Passée ${insight.skippedCount}×")
                        }
                        if (insight.completedCount > 0 && insight.averageActualSeconds > 0) {
                            append(" • Moy. ${TimeFormatters.formatDurationShort(insight.averageActualSeconds)}")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "${insight.strengthPercent} %",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = ringColor,
            )
        }
    }
}
