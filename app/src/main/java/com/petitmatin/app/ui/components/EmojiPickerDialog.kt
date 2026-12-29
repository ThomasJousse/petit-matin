package com.petitmatin.app.ui.components

import android.util.Log
import android.view.ContextThemeWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.emoji2.emojipicker.EmojiPickerView
import com.petitmatin.app.R
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.ui.theme.LocalColorPalette
import com.petitmatin.app.util.EmojiSearchEntry
import com.petitmatin.app.util.EmojiSearchIndex
import com.petitmatin.app.util.EmojiSearchRepository

private const val TAG = "EmojiPickerDialog"

/**
 * Pastille cliquable montrant l'emoji choisi, ouvrant le sélecteur officiel d'emojis Android
 * avec barre de recherche en français.
 */
@Composable
fun EmojiPickerField(
    selectedEmoji: String,
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Icône",
) {
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        onClick = { showPicker = true },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(selectedEmoji, fontSize = 22.sp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Touche pour choisir un emoji",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Changer",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (showPicker) {
        EmojiPickerDialog(
            selectedEmoji = selectedEmoji,
            onDismiss = { showPicker = false },
            onSelect = { chosen ->
                onEmojiSelected(chosen)
                showPicker = false
            },
        )
    }
}

private sealed interface SearchIndexState {
    data object Loading : SearchIndexState
    data class Ready(val entries: List<EmojiSearchEntry>) : SearchIndexState
    data object Error : SearchIndexState
}

@Composable
fun EmojiPickerDialog(
    selectedEmoji: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val context = LocalContext.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colorPalette = LocalColorPalette.current

    var searchQuery by remember { mutableStateOf("") }
    var indexState by remember { mutableStateOf<SearchIndexState>(SearchIndexState.Loading) }

    LaunchedEffect(Unit) {
        indexState = try {
            SearchIndexState.Ready(EmojiSearchRepository.loadEntries(context))
        } catch (e: Exception) {
            Log.e(TAG, "Impossible de charger l'index de recherche d'emojis", e)
            SearchIndexState.Error
        }
    }

    val searchResults = remember(searchQuery, indexState) {
        val ready = indexState as? SearchIndexState.Ready ?: return@remember emptyList()
        if (searchQuery.isBlank()) emptyList() else EmojiSearchIndex.search(ready.entries, searchQuery)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 540.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(selectedEmoji, fontSize = 19.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Choisir un emoji",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Fermer")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { newValue ->
                        val directEmoji = EmojiSearchIndex.extractDirectEmoji(newValue)
                        if (directEmoji != null) {
                            currentOnSelect(directEmoji)
                        } else {
                            searchQuery = newValue
                        }
                    },
                    placeholder = { Text("Rechercher (ex. café, chat, sport…)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Rechercher un emoji",
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Effacer la recherche",
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    if (searchQuery.isBlank()) {
                        AndroidEmojiPickerBody(
                            colorPalette = colorPalette,
                            isDarkTheme = isDarkTheme,
                            onEmojiPicked = { emoji -> currentOnSelect(emoji) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        EmojiSearchResultsBody(
                            query = searchQuery,
                            indexState = indexState,
                            results = searchResults,
                            selectedEmoji = selectedEmoji,
                            onSelect = { emoji -> currentOnSelect(emoji) },
                            onClearQuery = { searchQuery = "" },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

internal fun emojiPickerThemeRes(
    palette: AppColorPalette,
    isDarkTheme: Boolean,
): Int = when (palette) {
    AppColorPalette.AUBE_PECHE -> if (isDarkTheme) {
        R.style.Theme_PetitMatin_EmojiPicker_AubePeche_Dark
    } else {
        R.style.Theme_PetitMatin_EmojiPicker_AubePeche_Light
    }
    AppColorPalette.SAUGE_FORET -> if (isDarkTheme) {
        R.style.Theme_PetitMatin_EmojiPicker_SaugeForet_Dark
    } else {
        R.style.Theme_PetitMatin_EmojiPicker_SaugeForet_Light
    }
    AppColorPalette.LAVANDE_SOIR -> if (isDarkTheme) {
        R.style.Theme_PetitMatin_EmojiPicker_LavandeSoir_Dark
    } else {
        R.style.Theme_PetitMatin_EmojiPicker_LavandeSoir_Light
    }
    AppColorPalette.SABLE_CHAUD -> if (isDarkTheme) {
        R.style.Theme_PetitMatin_EmojiPicker_SableChaud_Dark
    } else {
        R.style.Theme_PetitMatin_EmojiPicker_SableChaud_Light
    }
}

@Composable
private fun AndroidEmojiPickerBody(
    colorPalette: AppColorPalette,
    isDarkTheme: Boolean,
    onEmojiPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnEmojiPicked by rememberUpdatedState(onEmojiPicked)
    key(colorPalette, isDarkTheme) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val themeRes = emojiPickerThemeRes(colorPalette, isDarkTheme)
                val themedContext = ContextThemeWrapper(ctx, themeRes)
                EmojiPickerView(themedContext).apply {
                    emojiGridColumns = 8
                    setOnEmojiPickedListener { item ->
                        latestOnEmojiPicked(item.emoji)
                    }
                }
            },
        )
    }
}

@Composable
private fun EmojiSearchResultsBody(
    query: String,
    indexState: SearchIndexState,
    results: List<EmojiSearchEntry>,
    selectedEmoji: String,
    onSelect: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (indexState) {
        SearchIndexState.Loading -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
        }

        SearchIndexState.Error -> {
            Column(
                modifier = modifier.padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "La recherche d'emojis est indisponible pour le moment.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = onClearQuery) {
                    Text("Parcourir les catégories")
                }
            }
        }

        is SearchIndexState.Ready -> {
            if (results.isEmpty()) {
                Column(
                    modifier = modifier.padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Aucun emoji trouvé pour « ${query.trim()} ».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onClearQuery) {
                        Text("Effacer la recherche")
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(7),
                    modifier = modifier,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(results, key = { it.emoji }) { entry ->
                        val isChosen = entry.emoji == selectedEmoji
                        Surface(
                            onClick = { onSelect(entry.emoji) },
                            shape = CircleShape,
                            color = if (isChosen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = if (isChosen) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .aspectRatio(1f)
                                .semantics {
                                    if (entry.name.isNotBlank()) {
                                        contentDescription = entry.name
                                    }
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(entry.emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
