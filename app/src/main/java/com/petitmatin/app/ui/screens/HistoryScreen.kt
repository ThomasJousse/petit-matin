package com.petitmatin.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.history.ActionHistoryStat
import com.petitmatin.app.history.HistoryStatsCalculator
import com.petitmatin.app.util.TimeFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    allLogs: List<CompletionLogWithSteps>,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Calendrier, 1 = Par action
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var onlySkippedFilter by remember { mutableStateOf(false) }
    var selectedRoutineFilter by remember { mutableStateOf<String?>(null) }

    val logsByDate = remember(allLogs) {
        allLogs.groupBy { it.log.completedDate }
    }

    val distinctRoutineNames = remember(allLogs) {
        allLogs.map { it.log.routineName }.distinct()
    }

    val filteredLogsForStats = remember(allLogs, selectedRoutineFilter) {
        if (selectedRoutineFilter == null) allLogs
        else allLogs.filter { it.log.routineName == selectedRoutineFilter }
    }

    val actionStats = remember(filteredLogsForStats) {
        HistoryStatsCalculator.computeActionStats(filteredLogsForStats)
    }

    val monthPrefix = remember(displayedMonth) {
        displayedMonth.format(DateTimeFormatter.ofPattern("yyyy-MM"))
    }

    val completedSessionsInMonth = remember(allLogs, monthPrefix) {
        allLogs.count { it.log.completedDate.startsWith(monthPrefix) }
    }

    val monthTitle = remember(displayedMonth) {
        val raw = displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE))
        raw.replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }

    val selectedDateKey = selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
    val selectedDayLogs = logsByDate[selectedDateKey].orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Historique",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (completedSessionsInMonth) {
                        0 -> "Chaque journée est une nouvelle page toute douce."
                        1 -> "1 routine complétée ce mois-ci ✨"
                        else -> "$completedSessionsInMonth routines complétées ce mois-ci ✨"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // View switcher: Calendrier vs Par action
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Calendrier")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("Par action")
                }
            }
        }

        if (selectedTab == 0) {
            // Monthly calendar card
            item {
                MonthlyCalendarCard(
                    displayedMonth = displayedMonth,
                    monthTitle = monthTitle,
                    selectedDate = selectedDate,
                    logsByDate = logsByDate,
                    onPreviousMonth = { displayedMonth = displayedMonth.minusMonths(1) },
                    onNextMonth = { displayedMonth = displayedMonth.plusMonths(1) },
                    onSelectDate = { selectedDate = it },
                )
            }

            // Selected day header
            item {
                val formattedDay = remember(selectedDate) {
                    selectedDate.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE))
                        .replaceFirstChar { it.titlecase(Locale.FRANCE) }
                }
                Text(
                    text = formattedDay,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (selectedDayLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ) {
                        Text(
                            text = "Aucune routine enregistrée ce jour-là — et c'est très bien aussi ☁️",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        )
                    }
                }
            } else {
                itemsIndexed(selectedDayLogs, key = { _, item -> item.log.id }) { idx, logWithSteps ->
                    RoutineHistoryDetailCard(
                        logWithSteps = logWithSteps,
                        initiallyExpanded = idx == 0,
                    )
                }
            }
        } else {
            // Per-action tracking tab
            val frequentlySkippedCount = actionStats.count { it.isFrequentlySkipped }
            val displayedStats = if (onlySkippedFilter) {
                actionStats.filter { it.skippedCount > 0 }
            } else {
                actionStats
            }

            if (distinctRoutineNames.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedRoutineFilter == null,
                                onClick = { selectedRoutineFilter = null },
                                label = { Text("Toutes les routines") },
                            )
                        }
                        items(distinctRoutineNames) { routineName ->
                            FilterChip(
                                selected = selectedRoutineFilter == routineName,
                                onClick = { selectedRoutineFilter = routineName },
                                label = { Text(routineName) },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !onlySkippedFilter,
                        onClick = { onlySkippedFilter = false },
                        label = { Text("Toutes (${actionStats.size})") },
                    )
                    FilterChip(
                        selected = onlySkippedFilter,
                        onClick = { onlySkippedFilter = true },
                        label = { Text("Passées (${actionStats.count { it.skippedCount > 0 }})") },
                    )
                }
            }

            if (frequentlySkippedCount > 0 && !onlySkippedFilter) {
                item {
                    val insightText = if (frequentlySkippedCount == 1) {
                        "💡 1 étape a tendance à être passée. N'hésite pas à la raccourcir, la déplacer ou la retirer pour que ta routine reste fluide et agréable."
                    } else {
                        "💡 $frequentlySkippedCount étapes ont tendance à être passées. N'hésite pas à les raccourcir, les déplacer ou les retirer pour que ta routine reste fluide et agréable."
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = insightText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        )
                    }
                }
            }

            if (displayedStats.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ) {
                        Text(
                            text = if (actionStats.isEmpty()) {
                                "Termine une première routine pour voir ici le détail de chaque action (faites ou passées) ✨"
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
                items(displayedStats, key = { it.title }) { stat ->
                    ActionStatCard(stat = stat)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MonthlyCalendarCard(
    displayedMonth: YearMonth,
    monthTitle: String,
    selectedDate: LocalDate,
    logsByDate: Map<String, List<CompletionLogWithSteps>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
) {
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
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mois précédent")
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(
                    onClick = onNextMonth,
                    enabled = displayedMonth < YearMonth.now(),
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Mois suivant")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val weekdays = listOf("L", "M", "M", "J", "V", "S", "D")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val firstOfMonth = displayedMonth.atDay(1)
            val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
            val daysInMonth = displayedMonth.lengthOfMonth()
            val totalCells = leadingEmpty + daysInMonth
            val rows = (totalCells + 6) / 7
            val today = LocalDate.now()

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - leadingEmpty + 1
                            if (dayNumber !in 1..daysInMonth) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f),
                                )
                            } else {
                                val date = displayedMonth.atDay(dayNumber)
                                val dateKey = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                val dayCompletionCount = logsByDate[dateKey]?.size ?: 0
                                val hasCompletion = dayCompletionCount > 0
                                val isToday = date == today
                                val isSelected = date == selectedDate

                                val bgColor = when {
                                    hasCompletion -> MaterialTheme.colorScheme.secondaryContainer
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surface
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(bgColor)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape,
                                                )
                                            } else if (isToday) {
                                                Modifier.border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outline,
                                                    shape = CircleShape,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { onSelectDate(date) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = dayNumber.toString(),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (hasCompletion || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                            color = if (hasCompletion) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        if (hasCompletion) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                repeat(dayCompletionCount.coerceAtMost(3)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.5.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.secondary),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineHistoryDetailCard(
    logWithSteps: CompletionLogWithSteps,
    initiallyExpanded: Boolean,
) {
    val log = logWithSteps.log
    val steps = logWithSteps.sortedSteps
    var expanded by remember(log.id) { mutableStateOf(initiallyExpanded) }

    val timeStr = remember(log.completedAtMillis) {
        Instant.ofEpochMilli(log.completedAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRANCE))
    }

    val skippedCount = (log.totalStepsCount - log.completedStepsCount).coerceAtLeast(0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = steps.isNotEmpty()) { expanded = !expanded },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(log.routineEmoji, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(log.routineName, style = MaterialTheme.typography.titleMedium)
                    val summary = buildString {
                        append("Terminée à $timeStr • ${log.completedStepsCount}/${log.totalStepsCount} faites")
                        if (skippedCount > 0) {
                            append(" ($skippedCount passée")
                            if (skippedCount > 1) append("s")
                            append(")")
                        }
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = TimeFormatters.formatDurationShort(log.totalDurationSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                if (steps.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Réduire" else "Voir le détail",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = expanded && steps.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    steps.forEach { step ->
                        StepOutcomeRow(step = step)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepOutcomeRow(step: CompletionStepLogEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(step.actionEmoji, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.actionTitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDecoration = if (step.wasSkipped) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = if (step.wasSkipped) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!step.wasSkipped && step.actualDurationSeconds > 0) {
                Text(
                    text = TimeFormatters.formatDurationShort(step.actualDurationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (step.wasSkipped) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (step.wasSkipped) Icons.Rounded.SkipNext else Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (step.wasSkipped) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (step.wasSkipped) "Passée" else "Fait",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (step.wasSkipped) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }
        }
    }
}

@Composable
private fun ActionStatCard(stat: ActionHistoryStat) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stat.emoji, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stat.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append("Faite ${stat.completedCount}×")
                            if (stat.skippedCount > 0) {
                                append(" • Passée ${stat.skippedCount}×")
                            }
                            if (stat.completedCount > 0 && stat.averageActualSeconds > 0) {
                                append(" • Moy. ${TimeFormatters.formatDurationShort(stat.averageActualSeconds)}")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (stat.isFrequentlySkipped) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "Souvent passée",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = "${stat.completionPercent} %",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { stat.completionRate },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = if (stat.isFrequentlySkipped) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}
