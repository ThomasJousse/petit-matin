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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.petitmatin.app.data.local.RoutineActionEntity
import com.petitmatin.app.data.local.RoutineEntity
import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.RoutineWithActions
import com.petitmatin.app.data.model.ActionCatalog
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.util.TimeFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorScreen(
    routineWithActions: RoutineWithActions?,
    canDeleteRoutine: Boolean,
    onBack: () -> Unit,
    onUpdateRoutine: (RoutineEntity) -> Unit,
    onSetDefault: (Long) -> Unit,
    onDeleteRoutine: (RoutineEntity) -> Unit,
    onStartRoutine: (RoutineWithActions) -> Unit,
    onAddAction: (title: String, emoji: String, durationSeconds: Int, note: String) -> Unit,
    onUpdateAction: (RoutineActionEntity) -> Unit,
    onDeleteAction: (RoutineActionEntity) -> Unit,
    onReorderActions: (List<RoutineActionEntity>) -> Unit,
    onRequestNotificationPermission: () -> Unit,
) {
    if (routineWithActions == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Chargement…")
        }
        return
    }

    val routine = routineWithActions.routine
    val actions = routineWithActions.sortedActions
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var localActions by remember { mutableStateOf(actions) }
    var draggedActionId by remember { mutableStateOf<Long?>(null) }
    var draggedOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(actions, draggedActionId) {
        if (draggedActionId == null) {
            localActions = actions
        }
    }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingAction by remember { mutableStateOf<RoutineActionEntity?>(null) }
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

            // Reminder card
            item {
                ReminderConfigCard(
                    routine = routine,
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
                itemsIndexed(localActions, key = { _, a -> a.id }) { _, action ->
                    val isDragging = draggedActionId == action.id
                    ActionEditorRow(
                        action = action,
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

                            val currentIdx = localActions.indexOfFirst { it.id == action.id }
                            if (currentIdx == -1) return@ActionEditorRow

                            val visible = listState.layoutInfo.visibleItemsInfo
                            val currentInfo = visible.firstOrNull { it.key == action.id } ?: return@ActionEditorRow
                            val currentCenter = currentInfo.offset + currentInfo.size / 2f + draggedOffsetY

                            // Check swap with previous item
                            if (currentIdx > 0) {
                                val prevAction = localActions[currentIdx - 1]
                                val prevInfo = visible.firstOrNull { it.key == prevAction.id }
                                if (prevInfo != null && currentCenter < prevInfo.offset + prevInfo.size / 2f) {
                                    val mutable = localActions.toMutableList()
                                    mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx - 1, action)
                                    localActions = mutable
                                    draggedOffsetY += (currentInfo.offset - prevInfo.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    return@ActionEditorRow
                                }
                            }

                            // Check swap with next item
                            if (currentIdx < localActions.lastIndex) {
                                val nextAction = localActions[currentIdx + 1]
                                val nextInfo = visible.firstOrNull { it.key == nextAction.id }
                                if (nextInfo != null && currentCenter > nextInfo.offset + nextInfo.size / 2f) {
                                    val mutable = localActions.toMutableList()
                                    mutable.removeAt(currentIdx)
                                    mutable.add(currentIdx + 1, action)
                                    localActions = mutable
                                    draggedOffsetY -= (nextInfo.offset - currentInfo.offset)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            if (draggedActionId == action.id) {
                                val finalOrder = localActions
                                draggedActionId = null
                                draggedOffsetY = 0f
                                onReorderActions(finalOrder)
                            }
                        },
                        onToggleEnabled = { enabled ->
                            onUpdateAction(action.copy(isEnabled = enabled))
                        },
                        onClick = { editingAction = action },
                    )
                }
            }
        }
    }

    // Add Action Bottom Sheet (Catalog + Custom)
    if (showAddSheet) {
        AddActionBottomSheet(
            onDismiss = { showAddSheet = false },
            onAddAction = { title, emoji, seconds, note ->
                onAddAction(title, emoji, seconds, note)
            },
        )
    }

    // Edit existing action Bottom Sheet
    editingAction?.let { action ->
        EditActionBottomSheet(
            action = action,
            onDismiss = { editingAction = null },
            onSave = { updated ->
                onUpdateAction(updated)
                editingAction = null
            },
            onDelete = {
                onDeleteAction(action)
                editingAction = null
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
                                "${TimeFormatters.formatClockTime(routine.reminderHour, routine.reminderMinute)} • ${TimeFormatters.formatDaysMask(routine.reminderDaysMask)}"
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
                Text(
                    text = TimeFormatters.formatDurationShort(action.durationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddActionBottomSheet(
    onDismiss: () -> Unit,
    onAddAction: (title: String, emoji: String, durationSeconds: Int, note: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Idées, 1 = Libre
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    var addedIds by remember { mutableStateOf(setOf<String>()) }

    var customTitle by remember { mutableStateOf("") }
    var customEmoji by remember { mutableStateOf("✨") }
    var customMinutes by remember { mutableIntStateOf(5) }
    var customSeconds by remember { mutableIntStateOf(0) }
    var customNote by remember { mutableStateOf("") }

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

                val filtered = remember(selectedCategory) {
                    if (selectedCategory == null) ActionCatalog.items
                    else ActionCatalog.items.filter { it.category == selectedCategory }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val justAdded = item.id in addedIds
                        Surface(
                            onClick = {
                                onAddAction(item.title, item.emoji, item.defaultDurationSeconds, item.note)
                                addedIds = addedIds + item.id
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
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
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
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Nom de l'action") },
                        placeholder = { Text("Ex. Boire un matcha, Câlin au chat…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )

                    Text(
                        text = "Icône",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ActionCatalog.actionEmojis) { emoji ->
                            val selected = emoji == customEmoji
                            Surface(
                                onClick = { customEmoji = emoji },
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            ) {
                                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                    Text(emoji, style = MaterialTheme.typography.titleMedium)
                                }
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

                    val totalSec = (customMinutes * 60 + customSeconds).coerceAtLeast(10)
                    Button(
                        onClick = {
                            if (customTitle.isNotBlank()) {
                                onAddAction(customTitle, customEmoji, totalSec, customNote)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditActionBottomSheet(
    action: RoutineActionEntity,
    onDismiss: () -> Unit,
    onSave: (RoutineActionEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(action.id) { mutableStateOf(action.title) }
    var emoji by remember(action.id) { mutableStateOf(action.emoji) }
    var minutes by remember(action.id) { mutableIntStateOf(action.durationSeconds / 60) }
    var seconds by remember(action.id) { mutableIntStateOf(action.durationSeconds % 60) }
    var note by remember(action.id) { mutableStateOf(action.note) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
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

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ActionCatalog.actionEmojis) { itemEmoji ->
                    val selected = itemEmoji == emoji
                    Surface(
                        onClick = { emoji = itemEmoji },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Text(itemEmoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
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
                label = { Text("Note courte (optionnelle)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            )

            Button(
                onClick = {
                    val total = (minutes * 60 + seconds).coerceAtLeast(10)
                    onSave(
                        action.copy(
                            title = title.trim().ifEmpty { action.title },
                            emoji = emoji,
                            durationSeconds = total,
                            note = note.trim(),
                        ),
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onDecrement, contentPadding = PaddingValues(4.dp)) {
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value.toString(), style = MaterialTheme.typography.titleMedium)
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onIncrement, contentPadding = PaddingValues(4.dp)) {
                Text("+", style = MaterialTheme.typography.titleLarge)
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ActionCatalog.routineEmojis) { emoji ->
                        val chosen = emoji == selectedEmoji
                        Surface(
                            onClick = { selectedEmoji = emoji },
                            shape = CircleShape,
                            color = if (chosen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (chosen) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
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
