package com.petitmatin.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.data.local.CompletionLogWithSteps
import com.petitmatin.app.data.local.CompletionStepLogEntity
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.ui.components.ChangeSessionDateBottomSheet
import com.petitmatin.app.ui.components.ManualCompletionBottomSheet
import com.petitmatin.app.ui.components.SessionCheckInEditBottomSheet
import com.petitmatin.app.ui.components.SessionCheckInSummaryBox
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
    routines: List<RoutineWithActions>,
    onToggleStepSkipped: (CompletionStepLogEntity) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onUpdateSessionCheckIn: suspend (logId: Long, mood: SessionMood?, note: String?) -> Unit,
    onMoveLogToDate: suspend (log: CompletionLogWithSteps, newDate: LocalDate) -> Boolean,
    onRecordManualCompletion: suspend (
        routine: RoutineWithActions,
        date: LocalDate,
        skippedActionIds: Set<Long>,
        skippedSubActionIds: Set<Long>,
        mood: SessionMood?,
        note: String?,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var pendingDeleteLog by remember { mutableStateOf<CompletionLogWithSteps?>(null) }
    var editingCheckInLog by remember { mutableStateOf<CompletionLogWithSteps?>(null) }
    var movingDateLog by remember { mutableStateOf<CompletionLogWithSteps?>(null) }
    var showManualSheet by remember { mutableStateOf(false) }

    val eligibleRoutines = remember(routines) {
        routines.filter { it.enabledActionsWithSubActions.isNotEmpty() }
    }

    val logsByDate = remember(allLogs) {
        allLogs.groupBy { it.log.completedDate }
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
            val today = LocalDate.now()
            val formattedDay = remember(selectedDate) {
                selectedDate.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE))
                    .replaceFirstChar { it.titlecase(Locale.FRANCE) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formattedDay,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (!selectedDate.isAfter(today) && eligibleRoutines.isNotEmpty()) {
                    TextButton(
                        onClick = { showManualSheet = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Déjà faite",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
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
                    onToggleStepSkipped = onToggleStepSkipped,
                    onEditCheckIn = { editingCheckInLog = logWithSteps },
                    onChangeDate = { movingDateLog = logWithSteps },
                    onRequestDelete = { pendingDeleteLog = logWithSteps },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    pendingDeleteLog?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLog = null },
            title = { Text("Supprimer cette séance ?") },
            text = {
                Text(
                    "« ${target.log.routineEmoji} ${target.log.routineName} » sera retirée de ton historique et de tes statistiques d'habitudes.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLog(target.log.id)
                        pendingDeleteLog = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLog = null }) {
                    Text("Annuler")
                }
            },
        )
    }

    editingCheckInLog?.let { target ->
        val log = target.log
        val formattedTime = remember(log.completedAtMillis) {
            Instant.ofEpochMilli(log.completedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("d MMM 'à' HH'h'mm", Locale.FRANCE))
        }
        SessionCheckInEditBottomSheet(
            routineEmoji = log.routineEmoji,
            routineName = log.routineName,
            subtitle = formattedTime,
            initialMood = log.sessionMood,
            initialNote = log.note,
            onDismiss = { editingCheckInLog = null },
            onSave = { mood, note ->
                onUpdateSessionCheckIn(log.id, mood, note)
            },
        )
    }

    movingDateLog?.let { target ->
        val log = target.log
        val currentLogDate = remember(log.completedDate) {
            runCatching { LocalDate.parse(log.completedDate) }.getOrDefault(selectedDate)
        }
        val timeLabel = remember(log.completedAtMillis) {
            Instant.ofEpochMilli(log.completedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRANCE))
        }
        ChangeSessionDateBottomSheet(
            routineEmoji = log.routineEmoji,
            routineName = log.routineName,
            currentDate = currentLogDate,
            timeLabel = timeLabel,
            onDismiss = { movingDateLog = null },
            onConfirmDate = { newDate ->
                onMoveLogToDate(target, newDate)
            },
        )
    }

    if (showManualSheet && eligibleRoutines.isNotEmpty()) {
        val loggedRoutineIdsForSelectedDay = remember(selectedDayLogs) {
            selectedDayLogs.map { it.log.routineId }.toSet()
        }
        val initialRoutineId = remember(eligibleRoutines, loggedRoutineIdsForSelectedDay) {
            val unlogged = eligibleRoutines.filter { it.routine.id !in loggedRoutineIdsForSelectedDay }
            unlogged.firstOrNull { it.routine.isDefault }?.routine?.id
                ?: unlogged.firstOrNull()?.routine?.id
                ?: eligibleRoutines.firstOrNull { it.routine.isDefault }?.routine?.id
                ?: eligibleRoutines.first().routine.id
        }
        ManualCompletionBottomSheet(
            routines = eligibleRoutines,
            initialRoutineId = initialRoutineId,
            date = selectedDate,
            allowRoutineSelection = true,
            onDismiss = { showManualSheet = false },
            onConfirm = { routine, chosenDate, skippedActions, skippedSubs, mood, note ->
                onRecordManualCompletion(routine, chosenDate, skippedActions, skippedSubs, mood, note)
            },
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineHistoryDetailCard(
    logWithSteps: CompletionLogWithSteps,
    initiallyExpanded: Boolean,
    onToggleStepSkipped: (CompletionStepLogEntity) -> Unit,
    onEditCheckIn: () -> Unit,
    onChangeDate: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val log = logWithSteps.log
    val steps = logWithSteps.sortedSteps
    val mood = log.sessionMood
    val note = log.note
    val hasCheckIn = mood != null || !note.isNullOrBlank()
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
            .clickable { expanded = !expanded },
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
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Réduire" else "Voir le détail",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (hasCheckIn) {
                Spacer(modifier = Modifier.height(10.dp))
                SessionCheckInSummaryBox(
                    mood = mood,
                    note = note,
                    expanded = expanded,
                    onClick = if (expanded) onEditCheckIn else null,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (steps.isNotEmpty()) {
                        Text(
                            text = "Touche un badge Fait / Passée pour corriger",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        steps.forEach { step ->
                            StepOutcomeRow(
                                step = step,
                                onToggleSkipped = { onToggleStepSkipped(step) },
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        TextButton(onClick = onChangeDate) {
                            Icon(
                                imageVector = Icons.Rounded.EditCalendar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Changer le jour",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        TextButton(onClick = onEditCheckIn) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (hasCheckIn) "Modifier le ressenti" else "Ajouter un ressenti",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        TextButton(
                            onClick = onRequestDelete,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Supprimer",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepOutcomeRow(
    step: CompletionStepLogEntity,
    onToggleSkipped: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (step.isSubAction) 22.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step.isSubAction) {
            Text(
                text = "↳",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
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
            if (!step.isSubAction && !step.wasSkipped && step.actualDurationSeconds > 0) {
                Text(
                    text = TimeFormatters.formatDurationShort(step.actualDurationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleSkipped()
            },
            shape = RoundedCornerShape(10.dp),
            color = if (step.wasSkipped) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (step.wasSkipped) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                },
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (step.wasSkipped) Icons.Rounded.SkipNext else Icons.Rounded.Check,
                    contentDescription = if (step.wasSkipped) "Marquer comme fait" else "Marquer comme passée",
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
