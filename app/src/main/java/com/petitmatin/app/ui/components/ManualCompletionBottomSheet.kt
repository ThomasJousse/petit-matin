package com.petitmatin.app.ui.components

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.data.local.RoutineActionWithSubActions
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.util.TimeFormatters
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TAG = "ManualCompletionSheet"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualCompletionBottomSheet(
    routines: List<RoutineWithActions>,
    initialRoutineId: Long?,
    date: LocalDate,
    allowRoutineSelection: Boolean,
    allowLateNightDateSwitch: Boolean = false,
    lateNightCalendarDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: suspend (
        routine: RoutineWithActions,
        chosenDate: LocalDate,
        skippedActionIds: Set<Long>,
        skippedSubActionIds: Set<Long>,
        mood: SessionMood?,
        note: String?,
    ) -> Unit,
) {
    val eligibleRoutines = remember(routines) {
        routines.filter { it.enabledActionsWithSubActions.isNotEmpty() }
    }
    if (eligibleRoutines.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var selectedRoutineId by remember(initialRoutineId, eligibleRoutines) {
        val initial = eligibleRoutines.firstOrNull { it.routine.id == initialRoutineId }
            ?: eligibleRoutines.first()
        mutableLongStateOf(initial.routine.id)
    }

    val selectedRoutine = remember(selectedRoutineId, eligibleRoutines) {
        eligibleRoutines.firstOrNull { it.routine.id == selectedRoutineId }
            ?: eligibleRoutines.first()
    }

    var selectedDate by remember(date) { mutableStateOf(date) }
    var skippedActionIds by remember(selectedRoutine.routine.id) { mutableStateOf(emptySet<Long>()) }
    var skippedSubActionIds by remember(selectedRoutine.routine.id) { mutableStateOf(emptySet<Long>()) }
    var selectedMood by remember { mutableStateOf<SessionMood?>(null) }
    var noteText by remember { mutableStateOf("") }
    var showCheckInSection by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val enabledActions = selectedRoutine.enabledActionsWithSubActions
    val totalMainCount = enabledActions.size
    val checkedMainActions = enabledActions.filter { it.action.id !in skippedActionIds }
    val checkedMainCount = checkedMainActions.size
    val checkedDurationSeconds = checkedMainActions.sumOf { it.action.durationSeconds.coerceAtLeast(0) }
    val hasAnySkipped = skippedActionIds.isNotEmpty() || skippedSubActionIds.isNotEmpty()

    val today = if (allowLateNightDateSwitch) lateNightCalendarDate else LocalDate.now()
    val dateSubtitle = remember(selectedDate, today, allowLateNightDateSwitch) {
        if (selectedDate == today) {
            "Pour aujourd'hui — décoche les étapes éventuellement passées."
        } else if (allowLateNightDateSwitch && selectedDate == today.minusDays(1)) {
            val formatted = selectedDate.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE))
            "Pour la soirée d'hier ($formatted) — décoche les étapes éventuellement passées."
        } else {
            val formatted = selectedDate.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE))
            "Pour le $formatted — décoche les étapes éventuellement passées."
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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Déjà faite sans le chrono ✨",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = dateSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (allowLateNightDateSwitch) {
                val yesterday = remember(today) { today.minusDays(1) }
                val shortFmt = remember { DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE) }
                val yesterdayLabel = remember(yesterday) { "Hier soir (${yesterday.format(shortFmt)})" }
                val todayLabel = remember(today) { "Aujourd'hui (${today.format(shortFmt)})" }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedDate == yesterday,
                        onClick = { if (!isSaving) selectedDate = yesterday },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) {
                        Text(yesterdayLabel, maxLines = 1)
                    }
                    SegmentedButton(
                        selected = selectedDate == today,
                        onClick = { if (!isSaving) selectedDate = today },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) {
                        Text(todayLabel, maxLines = 1)
                    }
                }
            }

            if (allowRoutineSelection && eligibleRoutines.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(eligibleRoutines, key = { it.routine.id }) { item ->
                        val isSelected = item.routine.id == selectedRoutine.routine.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (!isSaving) {
                                    selectedRoutineId = item.routine.id
                                    errorMessage = null
                                }
                            },
                            label = {
                                Text(
                                    text = "${item.routine.emoji} ${item.routine.name}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedRoutine.routine.emoji,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedRoutine.routine.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val summary = if (checkedMainCount == 0) {
                            "0/$totalMainCount étapes cochées"
                        } else {
                            "$checkedMainCount/$totalMainCount étapes • ${TimeFormatters.formatDurationShort(checkedDurationSeconds)}"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hasAnySkipped) {
                        TextButton(
                            onClick = {
                                if (!isSaving) {
                                    skippedActionIds = emptySet()
                                    skippedSubActionIds = emptySet()
                                }
                            },
                        ) {
                            Text("Tout cocher")
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                enabledActions.forEach { actionWithSubs ->
                    ManualStepSelectionCard(
                        actionWithSubs = actionWithSubs,
                        isMainChecked = actionWithSubs.action.id !in skippedActionIds,
                        skippedSubActionIds = skippedSubActionIds,
                        enabled = !isSaving,
                        onToggleMain = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val actionId = actionWithSubs.action.id
                            val subIds = actionWithSubs.sortedSubActions.map { it.id }.toSet()
                            if (actionId in skippedActionIds) {
                                skippedActionIds = skippedActionIds - actionId
                                skippedSubActionIds = skippedSubActionIds - subIds
                            } else {
                                skippedActionIds = skippedActionIds + actionId
                                skippedSubActionIds = skippedSubActionIds + subIds
                            }
                            errorMessage = null
                        },
                        onToggleSub = { subId ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val actionId = actionWithSubs.action.id
                            if (subId in skippedSubActionIds || actionId in skippedActionIds) {
                                skippedActionIds = skippedActionIds - actionId
                                skippedSubActionIds = skippedSubActionIds - subId
                            } else {
                                skippedSubActionIds = skippedSubActionIds + subId
                            }
                            errorMessage = null
                        },
                    )
                }
            }

            // Optional mood & note check-in section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSaving) {
                                showCheckInSection = !showCheckInSection
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val checkInHeader = when {
                            selectedMood != null && noteText.isNotBlank() ->
                                "${selectedMood!!.emoji} ${selectedMood!!.label} • Note ajoutée"
                            selectedMood != null ->
                                "${selectedMood!!.emoji} ${selectedMood!!.label}"
                            noteText.isNotBlank() ->
                                "Petite note ajoutée"
                            else ->
                                "Humeur et petite note (facultatif)"
                        }
                        Text(
                            text = checkInHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedMood != null || noteText.isNotBlank()) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (showCheckInSection) {
                                Icons.Rounded.ExpandLess
                            } else {
                                Icons.Rounded.ExpandMore
                            },
                            contentDescription = if (showCheckInSection) "Masquer" else "Afficher",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = showCheckInSection) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SessionMoodSelector(
                                selectedMood = selectedMood,
                                onSelectMood = { selectedMood = it },
                                enabled = !isSaving,
                            )
                            SessionNoteField(
                                note = noteText,
                                onNoteChange = { noteText = it },
                                enabled = !isSaving,
                            )
                        }
                    }
                }
            }

            if (checkedMainCount == 0) {
                Text(
                    text = "Coche au moins une étape faite pour enregistrer cette séance.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

                Button(
                    onClick = {
                        isSaving = true
                        errorMessage = null
                        scope.launch {
                            try {
                                onConfirm(
                                    selectedRoutine,
                                    selectedDate,
                                    skippedActionIds,
                                    skippedSubActionIds,
                                    selectedMood,
                                    SessionMood.sanitizeNote(noteText),
                                )
                                onDismiss()
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to save manual routine completion", e)
                                isSaving = false
                                errorMessage = "Impossible d'enregistrer la séance pour le moment. Réessaie."
                            }
                        }
                    },
                    enabled = checkedMainCount > 0 && !isSaving,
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
                        Text("Enregistrement…")
                    } else {
                        val buttonText = if (checkedMainCount == totalMainCount) {
                            "Enregistrer"
                        } else {
                            "Enregistrer ($checkedMainCount/$totalMainCount)"
                        }
                        Text(buttonText, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualStepSelectionCard(
    actionWithSubs: RoutineActionWithSubActions,
    isMainChecked: Boolean,
    skippedSubActionIds: Set<Long>,
    enabled: Boolean,
    onToggleMain: () -> Unit,
    onToggleSub: (Long) -> Unit,
) {
    val action = actionWithSubs.action
    val subActions = actionWithSubs.sortedSubActions

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isMainChecked) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isMainChecked) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            },
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = enabled,
                        role = Role.Checkbox,
                        onClick = onToggleMain,
                    )
                    .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = isMainChecked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = action.emoji, style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (!isMainChecked) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (isMainChecked) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = TimeFormatters.formatDurationShort(action.durationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (subActions.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                ) {
                    subActions.forEach { sub ->
                        val isSubChecked = isMainChecked && sub.id !in skippedSubActionIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Checkbox,
                                    onClick = { onToggleSub(sub.id) },
                                )
                                .padding(start = 24.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "↳",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Checkbox(
                                checked = isSubChecked,
                                onCheckedChange = null,
                                enabled = enabled,
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(text = sub.emoji, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (!isSubChecked) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                color = if (isSubChecked) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
