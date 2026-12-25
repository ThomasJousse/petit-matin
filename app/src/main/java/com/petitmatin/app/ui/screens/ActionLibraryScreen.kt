package com.petitmatin.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.data.local.CustomActionEntity
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.ui.components.EmojiPickerField
import com.petitmatin.app.util.TimeFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionLibraryScreen(
    libraryActions: List<CustomActionEntity>,
    onBack: () -> Unit,
    onCreateAction: (title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onUpdateActionAndSync: (CustomActionEntity, title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
    onDeleteAction: (CustomActionEntity) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAction by remember { mutableStateOf<CustomActionEntity?>(null) }
    var deletingAction by remember { mutableStateOf<CustomActionEntity?>(null) }

    val filteredActions = remember(libraryActions, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        libraryActions.filter { item ->
            val catMatch = selectedCategory == null || item.category == selectedCategory!!.name
            val queryMatch = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.note.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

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
                    Column {
                        Text("Bibliothèque d'actions", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${libraryActions.size} action${if (libraryActions.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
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
                    Text("Nouvelle", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = "Gère toutes les actions disponibles pour tes routines et sous-actions. Tes ajouts, modifications et suppressions sont conservés après chaque mise à jour.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher une action…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Toutes (${libraryActions.size})") },
                        )
                    }
                    items(ActionCategory.entries) { cat ->
                        val count = libraryActions.count { it.category == cat.name }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.emoji} ${cat.label} ($count)") },
                        )
                    }
                }
            }

            if (filteredActions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ) {
                        Text(
                            text = if (libraryActions.isEmpty()) {
                                "Ta bibliothèque est vide. Touche « + Nouvelle » pour créer ta première action."
                            } else {
                                "Aucune action ne correspond à ta recherche."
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
                items(filteredActions, key = { it.id }) { item ->
                    val cat = ActionCategory.entries.firstOrNull { it.name == item.category } ?: ActionCategory.ESPRIT
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingAction = item },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(item.emoji, style = MaterialTheme.typography.titleLarge)
                            }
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
                                    if (item.sourceBuiltInId == null) {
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
                                    text = "${cat.emoji} ${cat.label} • ${TimeFormatters.formatDurationShort(item.defaultDurationSeconds)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(onClick = { deletingAction = item }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Supprimer de la bibliothèque",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        LibraryActionFormDialog(
            dialogTitle = "Nouvelle action",
            confirmLabel = "Ajouter",
            initialTitle = "",
            initialEmoji = "✨",
            initialDurationSeconds = 5 * 60,
            initialNote = "",
            initialCategory = selectedCategory ?: ActionCategory.ESPRIT,
            syncHint = null,
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, emoji, seconds, note, category ->
                onCreateAction(title, emoji, seconds, note, category)
                showCreateDialog = false
            },
        )
    }

    editingAction?.let { item ->
        val cat = ActionCategory.entries.firstOrNull { it.name == item.category } ?: ActionCategory.ESPRIT
        LibraryActionFormDialog(
            dialogTitle = "Modifier l'action",
            confirmLabel = "Enregistrer",
            initialTitle = item.title,
            initialEmoji = item.emoji,
            initialDurationSeconds = item.defaultDurationSeconds,
            initialNote = item.note,
            initialCategory = cat,
            syncHint = "Si tu modifies le nom ou l'icône, la mise à jour est synchronisée dans toutes tes routines et ton historique pour garder des stats cohérentes.",
            onDismiss = { editingAction = null },
            onConfirm = { title, emoji, seconds, note, category ->
                onUpdateActionAndSync(item, title, emoji, seconds, note, category)
                editingAction = null
            },
        )
    }

    deletingAction?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingAction = null },
            title = { Text("Supprimer « ${item.title} » ?") },
            text = {
                Text(
                    "Cette action sera retirée définitivement de ta bibliothèque (elle ne réapparaîtra pas lors des mises à jour). Tes routines actuelles et ton historique passé restent intacts.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAction(item)
                        deletingAction = null
                    },
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAction = null }) {
                    Text("Annuler")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryActionFormDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialTitle: String,
    initialEmoji: String,
    initialDurationSeconds: Int,
    initialNote: String,
    initialCategory: ActionCategory,
    syncHint: String?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, emoji: String, durationSeconds: Int, note: String, category: ActionCategory) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var emoji by remember { mutableStateOf(initialEmoji) }
    var minutes by remember { mutableIntStateOf(initialDurationSeconds / 60) }
    var seconds by remember { mutableIntStateOf(initialDurationSeconds % 60) }
    var note by remember { mutableStateOf(initialNote) }
    var category by remember { mutableStateOf(initialCategory) }

    val quickPresets = listOf(1, 2, 3, 5, 10, 15, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (syncHint != null) {
                    Text(
                        text = syncHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nom de l'action") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                EmojiPickerField(
                    selectedEmoji = emoji,
                    onEmojiSelected = { emoji = it },
                )

                Text(
                    text = "Thème",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

                Text(
                    text = "Durée par défaut : ${TimeFormatters.formatDurationShort((minutes * 60 + seconds).coerceAtLeast(15))}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    quickPresets.forEach { presetMin ->
                        FilterChip(
                            selected = minutes == presetMin && seconds == 0,
                            onClick = {
                                minutes = presetMin
                                seconds = 0
                            },
                            label = { Text("$presetMin min") },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryDurationStepper(
                        label = "Min",
                        value = minutes,
                        onDecrement = {
                            val nextMin = (minutes - 1).coerceAtLeast(0)
                            if (nextMin == 0 && seconds < 15) seconds = 15
                            minutes = nextMin
                        },
                        onIncrement = { minutes = (minutes + 1).coerceAtMost(90) },
                        modifier = Modifier.weight(1f),
                    )
                    LibraryDurationStepper(
                        label = "Sec",
                        value = seconds,
                        onDecrement = {
                            seconds = when {
                                minutes == 0 && seconds <= 15 -> 15
                                seconds >= 15 -> seconds - 15
                                else -> 45
                            }
                        },
                        onIncrement = {
                            val next = (seconds + 15) % 60
                            seconds = if (minutes == 0 && next == 0) 15 else next
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note par défaut (optionnelle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val total = (minutes * 60 + seconds).coerceAtLeast(15)
                    onConfirm(title, emoji, total, note, category)
                },
                enabled = title.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )
}

@Composable
private fun LibraryDurationStepper(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "−",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value.toString(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
