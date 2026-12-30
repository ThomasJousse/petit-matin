package com.petitmatin.app.ui.components

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TAG = "ChangeSessionDateSheet"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeSessionDateBottomSheet(
    routineEmoji: String,
    routineName: String,
    currentDate: LocalDate,
    timeLabel: String,
    onDismiss: () -> Unit,
    onConfirmDate: suspend (LocalDate) -> Boolean,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val previousDay = remember(currentDate) { currentDate.minusDays(1) }

    var displayedMonth by remember(currentDate) { mutableStateOf(YearMonth.from(currentDate)) }
    var selectedDate by remember(currentDate) { mutableStateOf(previousDay) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fullDayFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE) }
    val currentDateLabel = remember(currentDate) { currentDate.format(fullDayFmt) }
    val previousDayLabel = remember(previousDay) { previousDay.format(fullDayFmt) }

    val monthTitle = remember(displayedMonth) {
        displayedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE))
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }

    val performMove: (LocalDate) -> Unit = { targetDate ->
        if (!isSaving && !targetDate.isAfter(today) && targetDate != currentDate) {
            isSaving = true
            errorMessage = null
            scope.launch {
                try {
                    val saved = onConfirmDate(targetDate)
                    if (saved) {
                        onDismiss()
                    } else {
                        isSaving = false
                        errorMessage = "Cette date n'est pas valide. Choisis aujourd'hui ou un jour passé."
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to move completion log date", e)
                    isSaving = false
                    errorMessage = "Impossible de déplacer cette séance pour le moment. Réessaie."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Changer le jour de la séance",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "$routineEmoji $routineName • terminée à $timeLabel (actuellement le $currentDateLabel)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 1-tap shortcut for the most common case (late-night routine -> previous evening)
            FilledTonalButton(
                onClick = { performMove(previousDay) },
                enabled = !isSaving && !previousDay.isAfter(today),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Déplacer à la veille ($previousDayLabel)",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            // Mini monthly calendar to pick any other day <= today
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                            enabled = !isSaving,
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mois précédent")
                        }
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        IconButton(
                            onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                            enabled = !isSaving && displayedMonth < YearMonth.from(today),
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Mois suivant")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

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

                    Spacer(modifier = Modifier.height(6.dp))

                    val firstOfMonth = displayedMonth.atDay(1)
                    val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
                    val daysInMonth = displayedMonth.lengthOfMonth()
                    val totalCells = leadingEmpty + daysInMonth
                    val rows = (totalCells + 6) / 7

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        val isFuture = date.isAfter(today)
                                        val isCurrent = date == currentDate
                                        val isSelected = date == selectedDate

                                        val bgColor = when {
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                            isCurrent -> MaterialTheme.colorScheme.surfaceVariant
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
                                                    } else if (isCurrent) {
                                                        Modifier.border(
                                                            width = 1.dp,
                                                            color = MaterialTheme.colorScheme.outline,
                                                            shape = CircleShape,
                                                        )
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .clickable(enabled = !isFuture && !isSaving) {
                                                    selectedDate = date
                                                    errorMessage = null
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected || isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = when {
                                                    isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                ) {
                    Text("Annuler")
                }

                val selectedLabel = remember(selectedDate) {
                    selectedDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE))
                }
                Button(
                    onClick = { performMove(selectedDate) },
                    enabled = !isSaving && selectedDate != currentDate && !selectedDate.isAfter(today),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Déplacement…")
                    } else {
                        Text(
                            text = if (selectedDate == currentDate) {
                                "Choisis un autre jour"
                            } else {
                                "Déplacer au $selectedLabel"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}
