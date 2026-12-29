package com.petitmatin.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.BuildConfig
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.ThemeMode
import com.petitmatin.app.data.preferences.UserPreferences
import com.petitmatin.app.feedback.FeedbackCategory
import com.petitmatin.app.feedback.FeedbackSubmitResult
import com.petitmatin.app.ui.components.FeedbackBottomSheet
import com.petitmatin.app.update.AvailableUpdate
import com.petitmatin.app.update.UpdatePromptPolicy
import com.petitmatin.app.update.UpdateState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    updateState: UpdateState,
    libraryActionsCount: Int,
    onOpenActionLibrary: () -> Unit,
    onSetAutoAdvance: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetChimeSound: (ChimeSound) -> Unit,
    onPreviewChime: (ChimeSound) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (AvailableUpdate) -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onRetryUpdate: () -> Unit,
    onSubmitFeedback: suspend (FeedbackCategory, String) -> FeedbackSubmitResult,
    modifier: Modifier = Modifier,
) {
    var showFeedbackSheet by remember { mutableStateOf(false) }
    val prioritizeUpdates = UpdatePromptPolicy.shouldPrioritizeInSettings(updateState)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Réglages",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (prioritizeUpdates) {
            item(key = "updates_top") {
                UpdateSettingsCard(
                    updateState = updateState,
                    highlighted = true,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallReadyUpdate = onInstallReadyUpdate,
                    onRetryUpdate = onRetryUpdate,
                )
            }
        }

        // Action library section
        item {
            SettingsCard(title = "Bibliothèque d'actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenActionLibrary)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gérer toutes les actions",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$libraryActionsCount action${if (libraryActionsCount > 1) "s" else ""} • ajouter, modifier ou supprimer définitivement",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Ouvrir la bibliothèque",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Playback section
        item {
            SettingsCard(title = "Déroulement de la routine") {
                SettingToggleRow(
                    title = "Enchaînement automatique",
                    subtitle = "Passe automatiquement à l'étape suivante à la fin du chrono, sans toucher l'écran.",
                    checked = preferences.autoAdvance,
                    onCheckedChange = onSetAutoAdvance,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingToggleRow(
                    title = "Garder l'écran allumé",
                    subtitle = "Empêche la mise en veille pendant que le chrono est affiché.",
                    checked = preferences.keepScreenOn,
                    onCheckedChange = onSetKeepScreenOn,
                )
            }
        }

        // Sound section
        item {
            SettingsCard(title = "Son de fin d'étape") {
                Text(
                    text = "Respecte toujours le mode silencieux de ton téléphone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )

                ChimeSound.entries.forEachIndexed { index, sound ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetChimeSound(sound)
                                onPreviewChime(sound)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = preferences.chimeSound == sound,
                            onClick = {
                                onSetChimeSound(sound)
                                onPreviewChime(sound)
                            },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sound.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = sound.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onPreviewChime(sound) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Écouter ${sound.label}",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Theme section
        item {
            SettingsCard(title = "Apparence") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size,
                            ),
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }
        }

        // In-app updates section (placed at bottom when already up to date)
        if (!prioritizeUpdates) {
            item(key = "updates_bottom") {
                UpdateSettingsCard(
                    updateState = updateState,
                    highlighted = false,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallReadyUpdate = onInstallReadyUpdate,
                    onRetryUpdate = onRetryUpdate,
                )
            }
        }

        // Feedback section (shown automatically once FEEDBACK_ENDPOINT_URL is configured)
        if (BuildConfig.FEEDBACK_ENDPOINT_URL.isNotBlank()) {
            item {
                SettingsCard(title = "Une idée ou un petit souci ?") {
                    Text(
                        text = "Partage une suggestion ou signale un détail qui gêne pour faire évoluer l'application.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showFeedbackSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.ChatBubbleOutline, null, Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Envoyer un retour")
                    }
                }
            }
        }

        // Cute about card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "✨ Cocon • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Une petite application simple, sans compte et sans pression, pour tes routines du matin, de la journée ou du soir.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showFeedbackSheet) {
        FeedbackBottomSheet(
            onDismiss = { showFeedbackSheet = false },
            onSubmit = onSubmitFeedback,
        )
    }
}

@Composable
private fun UpdateSettingsCard(
    updateState: UpdateState,
    highlighted: Boolean,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (AvailableUpdate) -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onRetryUpdate: () -> Unit,
) {
    SettingsCard(
        title = if (highlighted) "✨ Mise à jour disponible" else "Mises à jour",
        highlighted = highlighted,
    ) {
        Text(
            text = "Version installée : v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when (updateState) {
            UpdateState.Idle -> {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rechercher une mise à jour")
                }
            }

            UpdateState.Checking -> {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Vérification en cours…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            UpdateState.UpToDate -> {
                Text(
                    text = "Tu as déjà la dernière version ✨",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Vérifier à nouveau")
                }
            }

            is UpdateState.Available -> {
                Text(
                    text = "Nouvelle version disponible : v${updateState.update.versionName} ✨",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (updateState.update.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateState.update.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { onDownloadUpdate(updateState.update) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Télécharger et installer")
                }
            }

            is UpdateState.Downloading -> {
                val pct = updateState.progress?.let { "${(it * 100).roundToInt()} %" } ?: ""
                Text(
                    text = "Téléchargement de v${updateState.update.versionName}… $pct",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (updateState.progress != null) {
                    LinearProgressIndicator(
                        progress = { updateState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        strokeCap = StrokeCap.Round,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }

            is UpdateState.ReadyToInstall -> {
                Text(
                    text = if (updateState.needsInstallPermission) {
                        "Autorise « Cocon » à installer des applications dans les paramètres qui viennent de s'ouvrir, puis touche le bouton ci-dessous."
                    } else {
                        "Mise à jour v${updateState.update.versionName} téléchargée et prête !"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onInstallReadyUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text("Installer maintenant")
                }
            }

            is UpdateState.Error -> {
                Text(
                    text = updateState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(
                    onClick = onRetryUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Réessayer")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
