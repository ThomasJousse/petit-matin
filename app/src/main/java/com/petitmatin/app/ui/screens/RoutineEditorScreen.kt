package com.petitmatin.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.petitmatin.app.data.local.CustomActionEntity
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineActionWithSubActions
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.history.DurationSuggestion
import com.petitmatin.app.ui.components.DurationSuggestionsCard
import com.petitmatin.app.ui.components.EmojiPickerDialog
import com.petitmatin.app.ui.components.EmojiPickerField
import com.petitmatin.app.ui.components.RemindersPausedBanner
import com.petitmatin.app.util.TimeFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorScreen(
    routineWithActions: RoutineWithActions?,
    customActions: List<CustomActionEntity>,
    durationSuggestions: List<DurationSuggestion>,
    remindersPaused: Boolean,
    canDeleteRoutine: Boolean,
    onBack: () -> Unit,
    onResumeReminders: () -> Unit,
    onUpdateRoutine: (RoutineEntity) -> Unit,
    onSetDefault: (Long) -> Unit,
    onDeleteRoutine: (RoutineEntity) -> Unit,
    onStartRoutine: (RoutineWithActions) -> Unit,
    onAddAction: (title: String, emoji: String, durationSeconds: Int, note: String, subActions: List<Pair<String, String>>) -> Unit,
    onSaveCustomActionToCatalog: (title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onUpdateCustomActionAndSync: (CustomActionEntity, title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onDeleteCustomActionFromCatalog: (CustomActionEntity) -> Unit,
    onUpdateAction: (RoutineActionEntity) -> Unit,
    onUpdateActionWithSubActions: (RoutineActionEntity, List<Pair<String, String>>) -> Unit,
    onDeleteAction: (RoutineActionEntity) -> Unit,
    onReorderActions: (List<RoutineActionEntity>) -> Unit,
    onApplyDurationSuggestion: (DurationSuggestion) -> Unit,
    onDismissDurationSuggestion: (DurationSuggestion) -> Unit,
    onRequestNotificationPermission: () -> Unit,
) {
    if (routineWithActions == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Chargement…")
        }
        return
    }

    val routine = routineWithActions.routine
    val actionsWithSub = routineWithActions.sortedActionsWithSubActions
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var localActions by remember { mutableStateOf(actionsWithSub) }
    var draggedActionId by remember { mutableStateOf<Long?>(null) }
    var draggedOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(actionsWithSub) {
        if (draggedActionId == null) {
            localActions = actionsWithSub
        }
    }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingActionItem by remember { mutableStateOf<RoutineActionWithSubActions?>(null) }
    var showEditRoutineDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { showEditRoutineDialog = true },
                    ) {
                        Text(routine.emoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = routine.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onSetDefault(routine.id) }) {
                        Icon(
                            imageVector = if (routine.isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Définir par défaut",
                            tint = if (routine.isDefault) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (canDeleteRoutine) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer la routine",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Action", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Summary & quick actions row
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${routineWithActions.enabledActions.size} étapes actives",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Durée totale : ${TimeFormatters.formatDurationShort(routineWithActions.totalEnabledDurationSeconds)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { showEditRoutineDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                ) {
                                    Text("Renommer", maxLines = 1)
                                }
                                if (routineWithActions.enabledActions.isNotEmpty()) {
                                    Button(
                                        onClick = { onStartRoutine(routineWithActions) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(18.dp),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Lancer", maxLines = 1)
                                    }
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(RoutineMoment.entries) { moment ->
                                    FilterChip(
                                        selected = routine.routineMoment == moment,
                                        onClick = { onUpdateRoutine(routine.copy(moment = moment.name)) },
                                        label = { Text("${moment.emoji} ${moment.label}") },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Discreet vacation-mode banner when all reminders are paused
            if (remindersPaused) {
                item(key = "editor_reminders_paused_banner") {
                    RemindersPausedBanner(
                        subtitle = "Ce rappel est conservé mais ne sonnera pas tant que le mode pause / vacances est actif.",
                        onResumeReminders = onResumeReminders,
                    )
                }
            }

            // Reminder card
            item {
                ReminderConfigCard(
                    routine = routine,
                    remindersPaused = remindersPaused,
                    onToggleReminder = { enabled ->
                        if (enabled) onRequestNotificationPermission()
                        val safeMask = if (enabled && (routine.reminderDaysMask and 0b1111111) == 0) {
                            31 // Lun-Ven par défaut
                        } else {
                            routine.reminderDaysMask
                        }
                        onUpdateRoutine(
                            routine.copy(
                                reminderEnabled = enabled,
                                reminderDaysMask = safeMask,
                            ),
                        )
                    },
                    onPickTime = { showTimePicker = true },
                    onToggleDay = { bitIndex ->
                        val newMask = routine.reminderDaysMask xor (1 shl bitIndex)
                        // Always keep at least one day active while reminder is enabled
                        if ((newMask and 0b1111111) != 0) {
                            onUpdateRoutine(routine.copy(reminderDaysMask = newMask))
                        }
                    },
                )
            }

            // Smart duration suggestions (gentle & non-intrusive)
            if (durationSuggestions.isNotEmpty()) {
                item(key = "duration_suggestions") {
                    DurationSuggestionsCard(
                        suggestions = durationSuggestions,
                        onApplySuggestion = onApplyDurationSuggestion,
                        onDismissSuggestion = onDismissDurationSuggestion,
                    )
                }
            }

            // Actions list header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Étapes de la routine",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (localActions.size > 1) {
                        Text(
                            text = "Glisser ☰ pour ordonner",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (localActions.isEmpty()) {
                item {
                    Surface(
                        onClick = { showAddSheet = true },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("✨", style = MaterialTheme.typography.headlineMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ajoute ta première action",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Pioche dans nos idées ou crée ton propre rituel.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(localActions, key = { _, item -> item.action.id }) { _, item ->
                    val action = item.action
                    val isDragging = draggedActionId == action.id
                    ActionEditorRow(
                        action = action,
                        subActionsCount = item.sortedSubActions.size,
                        isDragging = isDragging,
                        dragOffsetY = if (isDragging) draggedOffsetY else 0f,
                        onDragStart = {
                            draggedActionId = action.id
                            draggedOffsetY = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragDelta = { deltaY ->
                            if (draggedActionId != action.id) return@ActionEditorRow
                            draggedOffsetY += deltaY

                            val currentIdx = localActions.indexOfFirst { it.action.id == action.id }
                            if (currentIdx == -1) return@ActionEditorRow

                            val visible = listState.layoutInfo.visibleItemsInfo
                            val currentInfo = visible.firstOrNull { it.key == action.id } ?: return@ActionEditorRow
                            val currentCenter = currentInfo.offset + currentInfo.size / 2f + draggedOffsetY

                            // Check swap with previous item
                            if (currentIdx > 0) {
                                val prevItem = localActions[currentIdx - 1]
                                val prevInfo = visible.firstOrNull { it.key == prevItem.action.id }
                                if (prevInfo != null && currentCenter < prevInfo.offset + prevInfo.size / 2f) {
                                    val mutable = localActions.toMutableList()
                                    val moved = mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx - 1, moved)
                                    localActions = mutable
                                    draggedOffsetY += (currentInfo.offset - prevInfo.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    return@ActionEditorRow
                                }
                            }

                            // Check swap with next item
                            if (currentIdx < localActions.lastIndex) {
                                val nextItem = localActions[currentIdx + 1]
                                val nextInfo = visible.firstOrNull { it.key == nextItem.action.id }
                                if (nextInfo != null && currentCenter > nextInfo.offset + nextInfo.size / 2f) {
                                    val mutable = localActions.toMutableList()
                                    val moved = mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx + 1, moved)
                                    localActions = mutable
                                    draggedOffsetY -= (nextInfo.offset - currentInfo.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggedActionId == action.id) {
                                val finalOrder = localActions.map { it.action }
                                draggedActionId = null
                                draggedOffsetY = 0f
                                onReorderActions(finalOrder)
                            }
                        },
                        onToggleEnabled = { enabled ->
                            onUpdateAction(action.copy(isEnabled = enabled))
                        },
                        onClick = { editingActionItem = item },
                    )
                }
            }
        }
    }

    // Add Action Bottom Sheet (Catalog + Custom)
    if (showAddSheet) {
        AddActionBottomSheet(
            customActions = customActions,
            onDismiss = { showAddSheet = false },
            onAddAction = { title, emoji, seconds, note, subs ->
                onAddAction(title, emoji, seconds, note, subs)
            },
            onSaveCustomToCatalog = onSaveCustomActionToCatalog,
            onUpdateCustomAndSync = onUpdateCustomActionAndSync,
            onDeleteCustomFromCatalog = onDeleteCustomActionFromCatalog,
        )
    }

    // Edit existing action Bottom Sheet
    editingActionItem?.let { item ->
        EditActionBottomSheet(
            actionWithSubActions = item,
            customActions = customActions,
            onDismiss = { editingActionItem = null },
            onSave = { updated, subActions ->
                onUpdateActionWithSubActions(updated, subActions)
                editingActionItem = null
            },
            onSaveCustomSubToCatalog = { subEmoji, subTitle ->
                onSaveCustomActionToCatalog(subTitle, subEmoji, 5 * 60, "", ActionCategory.ESPRIT)
            },
            onDelete = {
                onDeleteAction(item.action)
                editingActionItem = null
            },
        )
    }

    // Edit routine name & emoji dialog
    if (showEditRoutineDialog) {
        EditRoutineMetaDialog(
            routine = routine,
            onDismiss = { showEditRoutineDialog = false },
            onSave = { name, emoji ->
                onUpdateRoutine(routine.copy(name = name, emoji = emoji))
                showEditRoutineDialog = false
            },
        )
    }

    // Time picker for morning reminder
    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = routine.reminderHour,
            initialMinute = routine.reminderMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Heure du rappel") },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRoutine(
                            routine.copy(
                                reminderHour = state.hour,
                                reminderMinute = state.minute,
                            ),
                        )
                        showTimePicker = false
                    },
                ) {
                    Text("Valider")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Annuler")
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Supprimer « ${routine.name} » ?") },
            text = { Text("Les actions de cette routine seront retirées, mais ton historique passé reste conservé.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteRoutine(routine)
                    },
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Annuler")
                }
            },
        )
    }
}

@Composable
private fun ReminderConfigCard(
    routine: RoutineEntity,
    remindersPaused: Boolean,
    onToggleReminder: (Boolean) -> Unit,
    onPickTime: () -> Unit,
    onToggleDay: (Int) -> Unit,
) {
    val dayLetters = listOf("L", "M", "M", "J", "V", "S", "D")

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Rappel programmé", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (routine.reminderEnabled) {
                                val scheduleLabel = "${TimeFormatters.formatClockTime(routine.reminderHour, routine.reminderMinute)} • ${TimeFormatters.formatDaysMask(routine.reminderDaysMask)}"
                                if (remindersPaused) "$scheduleLabel • en pause vacances" else scheduleLabel
                            } else {
                                "Désactivé"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = routine.reminderEnabled,
                    onCheckedChange = onToggleReminder,
                )
            }

            if (routine.reminderEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Heure",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        onClick = onPickTime,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = TimeFormatters.formatClockTime(routine.reminderHour, routine.reminderMinute),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    dayLetters.forEachIndexed { idx, letter ->
                        val active = (routine.reminderDaysMask and (1 shl idx)) != 0
                        Surface(
                            onClick = { onToggleDay(idx) },
                            shape = CircleShape,
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun ActionEditorRow(
    action: RoutineActionEntity,
    subActionsCount: Int,
    isDragging: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (isDragging) 1.02f else 1f
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (action.isEnabled) 1f else 0.55f)
            .clickable(enabled = !isDragging, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDragging) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDragging) 8.dp else 0.dp,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 48.dp)
                    .pointerInput(action.id) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.y)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Déplacer l'étape",
                    tint = if (isDragging) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(action.emoji, style = MaterialTheme.typography.titleLarge)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = TimeFormatters.formatDurationShort(action.durationSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (subActionsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = if (subActionsCount == 1) "↳ 1 sous-action" else "↳ $subActionsCount sous-actions",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (action.note.isNotBlank()) {
                    Text(
                        text = action.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Switch(
                checked = action.isEnabled,
                onCheckedChange = onToggleEnabled,
            )
        }
    }
}

private data class UnifiedCatalogEntry(
    val key: String,
    val title: String,
    val emoji: String,
    val defaultDurationSeconds: Int,
    val note: String,
    val category: ActionCategory,
    val customEntity: CustomActionEntity? = null,
)

private fun buildUnifiedCatalog(libraryActions: List<CustomActionEntity>): List<UnifiedCatalogEntry> {
    return libraryActions
        .sortedWith(
            compareByDescending<CustomActionEntity> { it.sourceBuiltInId == null }
                .thenBy { it.title.lowercase() },
        )
        .map { item ->
            val cat = ActionCategory.entries.firstOrNull { it.name == item.category } ?: ActionCategory.ESPRIT
            UnifiedCatalogEntry(
                key = "lib_${item.id}",
                title = item.title,
                emoji = item.emoji,
                defaultDurationSeconds = item.defaultDurationSeconds,
                note = item.note,
                category = cat,
                customEntity = item,
            )
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddActionBottomSheet(
    customActions: List<CustomActionEntity>,
    onDismiss: () -> Unit,
    onAddAction: (title: String, emoji: String, durationSeconds: Int, note: String, subActions: List<Pair<String, String>>) -> Unit,
    onSaveCustomToCatalog: (title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onUpdateCustomAndSync: (CustomActionEntity, title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onDeleteCustomFromCatalog: (CustomActionEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Idées, 1 = Libre
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    var addedKeys by remember { mutableStateOf(setOf<String>()) }
    var editingCatalogCustom by remember { mutableStateOf<CustomActionEntity?>(null) }

    var customTitle by remember { mutableStateOf("") }
    var customEmoji by remember { mutableStateOf("✨") }
    var customCategory by remember { mutableStateOf(ActionCategory.ESPRIT) }
    var customMinutes by remember { mutableIntStateOf(5) }
    var customSeconds by remember { mutableIntStateOf(0) }
    var customNote by remember { mutableStateOf("") }
    var saveToCatalog by remember { mutableStateOf(true) }
    var customSubActions by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    val unifiedItems = remember(customActions) { buildUnifiedCatalog(customActions) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = "Ajouter une action",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Idées par thème")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("Action libre")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedTab == 0) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Toutes") },
                        )
                    }
                    items(ActionCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.emoji} ${cat.label}") },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val filtered = remember(unifiedItems, selectedCategory) {
                    if (selectedCategory == null) unifiedItems
                    else unifiedItems.filter { it.category == selectedCategory }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(filtered, key = { it.key }) { item ->
                        val justAdded = item.key in addedKeys
                        Surface(
                            onClick = {
                                onAddAction(item.title, item.emoji, item.defaultDurationSeconds, item.note, emptyList())
                                addedKeys = addedKeys + item.key
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (justAdded) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.emoji, style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (item.customEntity != null && item.customEntity.sourceBuiltInId == null) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                            ) {
                                                Text(
                                                    text = "Perso",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(TimeFormatters.formatDurationShort(item.defaultDurationSeconds))
                                            if (item.note.isNotBlank()) {
                                                append(" • ")
                                                append(item.note)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.customEntity != null) {
                                    IconButton(
                                        onClick = { editingCatalogCustom = item.customEntity },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Modifier l'action",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = if (justAdded) "Ajoutée ✓" else "+ Ajouter",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (justAdded) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                // Custom Action creation form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Nom de l'action") },
                        placeholder = { Text("Ex. Marche sur tapis, Matcha, Câlin au chat…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )

                    EmojiPickerField(
                        selectedEmoji = customEmoji,
                        onEmojiSelected = { customEmoji = it },
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Thème dans le catalogue",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ActionCategory.entries) { cat ->
                                FilterChip(
                                    selected = customCategory == cat,
                                    onClick = { customCategory = cat },
                                    label = { Text("${cat.emoji} ${cat.label}") },
                                )
                            }
                        }
                    }

                    DurationPickerSection(
                        minutes = customMinutes,
                        seconds = customSeconds,
                        onChange = { m, s ->
                            customMinutes = m
                            customSeconds = s
                        },
                    )

                    OutlinedTextField(
                        value = customNote,
                        onValueChange = { customNote = it },
                        label = { Text("Note douce (optionnelle)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )

                    SubActionsEditorSection(
                        subActions = customSubActions,
                        customActions = customActions,
                        onChange = { customSubActions = it },
                        onSaveCustomSubToCatalog = { subEmoji, subTitle ->
                            onSaveCustomToCatalog(subTitle, subEmoji, 5 * 60, "", customCategory)
                        },
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { saveToCatalog = !saveToCatalog },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = saveToCatalog,
                            onCheckedChange = { saveToCatalog = it },
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Enregistrer dans mes actions réutilisables",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    val totalSec = (customMinutes * 60 + customSeconds).coerceAtLeast(15)
                    Button(
                        onClick = {
                            if (customTitle.isNotBlank()) {
                                if (saveToCatalog) {
                                    onSaveCustomToCatalog(
                                        customTitle,
                                        customEmoji,
                                        totalSec,
                                        customNote,
                                        customCategory,
                                    )
                                }
                                onAddAction(customTitle, customEmoji, totalSec, customNote, customSubActions)
                                onDismiss()
                            }
                        },
                        enabled = customTitle.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(25.dp),
                    ) {
                        Text("Ajouter à la routine")
                    }
                }
            }
        }
    }

    editingCatalogCustom?.let { custom ->
        EditCustomCatalogActionDialog(
            customAction = custom,
            onDismiss = { editingCatalogCustom = null },
            onSave = { title, emoji, seconds, note, category ->
                onUpdateCustomAndSync(custom, title, emoji, seconds, note, category)
                editingCatalogCustom = null
            },
            onDelete = {
                onDeleteCustomFromCatalog(custom)
                editingCatalogCustom = null
            },
        )
    }
}

@Composable
private fun EditCustomCatalogActionDialog(
    customAction: CustomActionEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onDelete: () -> Unit,
) {
    var title by remember(customAction.id) { mutableStateOf(customAction.title) }
    var emoji by remember(customAction.id) { mutableStateOf(customAction.emoji) }
    var minutes by remember(customAction.id) { mutableIntStateOf(customAction.defaultDurationSeconds / 60) }
    var seconds by remember(customAction.id) { mutableIntStateOf(customAction.defaultDurationSeconds % 60) }
    var note by remember(customAction.id) { mutableStateOf(customAction.note) }
    var category by remember(customAction.id) {
        mutableStateOf(
            ActionCategory.entries.firstOrNull { it.name == customAction.category } ?: ActionCategory.ESPRIT,
        )
    }
    var showDeleteConfirm by remember(customAction.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier l'action") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Le nouveau nom et la nouvelle icône seront synchronisés dans toutes tes routines et ton historique pour garder des stats cohérentes.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                EmojiPickerField(
                    selectedEmoji = emoji,
                    onEmojiSelected = { emoji = it },
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ActionCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text("${cat.emoji} ${cat.label}") },
                        )
                    }
                }
                DurationPickerSection(
                    minutes = minutes,
                    seconds = seconds,
                    onChange = { m, s ->
                        minutes = m
                        seconds = s
                    },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note par défaut") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Text("Supprimer de la bibliothèque", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val total = (minutes * 60 + seconds).coerceAtLeast(15)
                    onSave(title, emoji, total, note, category)
                },
                enabled = title.isNotBlank(),
            ) {
                Text("Synchroniser")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Supprimer « ${customAction.title} » ?") },
            text = {
                Text(
                    "Cette action sera retirée définitivement de ta bibliothèque (elle ne réapparaîtra pas lors des mises à jour). Tes routines actuelles et ton historique passé restent intacts.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Annuler")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditActionBottomSheet(
    actionWithSubActions: RoutineActionWithSubActions,
    customActions: List<CustomActionEntity>,
    onDismiss: () -> Unit,
    onSave: (RoutineActionEntity, List<Pair<String, String>>) -> Unit,
    onSaveCustomSubToCatalog: (emoji: String, title: String) -> Unit,
    onDelete: () -> Unit,
) {
    val action = actionWithSubActions.action
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(action.id) { mutableStateOf(action.title) }
    var emoji by remember(action.id) { mutableStateOf(action.emoji) }
    var minutes by remember(action.id) { mutableIntStateOf(action.durationSeconds / 60) }
    var seconds by remember(action.id) { mutableIntStateOf(action.durationSeconds % 60) }
    var note by remember(action.id) { mutableStateOf(action.note) }
    var subActions by remember(action.id) {
        mutableStateOf(actionWithSubActions.sortedSubActions.map { it.emoji to it.title })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Modifier l'action", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDelete) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )

            EmojiPickerField(
                selectedEmoji = emoji,
                onEmojiSelected = { emoji = it },
            )

            DurationPickerSection(
                minutes = minutes,
                seconds = seconds,
                onChange = { m, s ->
                    minutes = m
                    seconds = s
                },
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note courte (optionnelle)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )

            SubActionsEditorSection(
                subActions = subActions,
                customActions = customActions,
                onChange = { subActions = it },
                onSaveCustomSubToCatalog = onSaveCustomSubToCatalog,
            )

            Button(
                onClick = {
                    val total = (minutes * 60 + seconds).coerceAtLeast(15)
                    onSave(
                        action.copy(
                            title = title.trim().ifEmpty { action.title },
                            emoji = emoji,
                            durationSeconds = total,
                            note = note.trim(),
                        ),
                        subActions,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
            ) {
                Text("Enregistrer")
            }
        }
    }
}

@Composable
private fun SubActionsEditorSection(
    subActions: List<Pair<String, String>>,
    customActions: List<CustomActionEntity>,
    onChange: (List<Pair<String, String>>) -> Unit,
    onSaveCustomSubToCatalog: (emoji: String, title: String) -> Unit,
) {
    var draftEmoji by remember { mutableStateOf("📖") }
    var draftTitle by remember { mutableStateOf("") }
    var saveSubToCatalog by remember { mutableStateOf(true) }
    var showDraftEmojiPicker by remember { mutableStateOf(false) }
    var showCatalogDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sous-actions (optionnel)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "À cocher pendant cette étape (ex. lire ou regarder une vidéo pendant une marche).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showCatalogDialog = true }) {
                    Text("Idées")
                }
            }

            if (subActions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    subActions.forEachIndexed { idx, (subEmoji, subTitle) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(subEmoji, style = MaterialTheme.typography.bodyLarge)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = subTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        onChange(subActions.filterIndexed { i, _ -> i != idx })
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Retirer",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val commitDraftSubAction = {
                val cleaned = draftTitle.trim()
                if (cleaned.isNotEmpty()) {
                    onChange(subActions + (draftEmoji to cleaned))
                    if (saveSubToCatalog) {
                        onSaveCustomSubToCatalog(draftEmoji, cleaned)
                    }
                    draftTitle = ""
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { showDraftEmojiPicker = true },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(draftEmoji, style = MaterialTheme.typography.titleMedium)
                    }
                }
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    placeholder = { Text("Ajouter une sous-action…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { commitDraftSubAction() }),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                IconButton(
                    onClick = commitDraftSubAction,
                    enabled = draftTitle.isNotBlank(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Ajouter la sous-action",
                        tint = if (draftTitle.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveSubToCatalog = !saveSubToCatalog },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = saveSubToCatalog,
                    onCheckedChange = { saveSubToCatalog = it },
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Enregistrer aussi la sous-action dans le catalogue",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDraftEmojiPicker) {
        EmojiPickerDialog(
            selectedEmoji = draftEmoji,
            onDismiss = { showDraftEmojiPicker = false },
            onSelect = {
                draftEmoji = it
                showDraftEmojiPicker = false
            },
        )
    }

    if (showCatalogDialog) {
        SubActionCatalogDialog(
            customActions = customActions,
            onDismiss = { showCatalogDialog = false },
            onPick = { emojiPicked, titlePicked ->
                onChange(subActions + (emojiPicked to titlePicked))
            },
        )
    }
}

@Composable
private fun SubActionCatalogDialog(
    customActions: List<CustomActionEntity>,
    onDismiss: () -> Unit,
    onPick: (emoji: String, title: String) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    var pickedKeys by remember { mutableStateOf(setOf<String>()) }

    val unifiedItems = remember(customActions) { buildUnifiedCatalog(customActions) }
    val items = remember(unifiedItems, selectedCategory) {
        if (selectedCategory == null) unifiedItems
        else unifiedItems.filter { it.category == selectedCategory }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Piocher une sous-action") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Toutes") },
                        )
                    }
                    items(ActionCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.emoji} ${cat.label}") },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items, key = { it.key }) { idea ->
                        val added = idea.key in pickedKeys
                        Surface(
                            onClick = {
                                onPick(idea.emoji, idea.title)
                                pickedKeys = pickedKeys + idea.key
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (added) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(idea.emoji, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = idea.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (idea.customEntity != null && idea.customEntity.sourceBuiltInId == null) {
                                    Text(
                                        text = "Perso",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                }
                                Text(
                                    text = if (added) "✓" else "+",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (added) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Terminé")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DurationPickerSection(
    minutes: Int,
    seconds: Int,
    onChange: (minutes: Int, seconds: Int) -> Unit,
) {
    val quickPresets = listOf(1 to 0, 2 to 0, 3 to 0, 5 to 0, 10 to 0, 15 to 0)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Durée : ${TimeFormatters.formatDurationShort((minutes * 60 + seconds).coerceAtLeast(10))}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            quickPresets.forEach { (m, s) ->
                val selected = minutes == m && seconds == s
                FilterChip(
                    selected = selected,
                    onClick = { onChange(m, s) },
                    label = { Text("$m min") },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepperBox(
                label = "Minutes",
                value = minutes,
                onDecrement = {
                    val nextMin = (minutes - 1).coerceAtLeast(0)
                    val safeSec = if (nextMin == 0 && seconds < 15) 15 else seconds
                    onChange(nextMin, safeSec)
                },
                onIncrement = { onChange((minutes + 1).coerceAtMost(90), seconds) },
                modifier = Modifier.weight(1f),
            )
            StepperBox(
                label = "Secondes",
                value = seconds,
                onDecrement = {
                    val nextSec = when {
                        minutes == 0 && seconds <= 15 -> 15
                        seconds >= 15 -> seconds - 15
                        else -> 45
                    }
                    onChange(minutes, nextSec)
                },
                onIncrement = {
                    val next = (seconds + 15) % 60
                    val safeNext = if (minutes == 0 && next == 0) 15 else next
                    onChange(minutes, safeNext)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "−",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value.toString(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun EditRoutineMetaDialog(
    routine: RoutineEntity,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(routine.name) }
    var selectedEmoji by remember { mutableStateOf(routine.emoji) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier la routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la routine") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )
                EmojiPickerField(
                    selectedEmoji = selectedEmoji,
                    label = "Icône de la routine",
                    onEmojiSelected = { selectedEmoji = it },
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name.trim().ifEmpty { routine.name }, selectedEmoji) }) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
