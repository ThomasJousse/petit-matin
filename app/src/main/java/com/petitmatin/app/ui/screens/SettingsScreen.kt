package com.petitmatin.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petitmatin.app.BuildConfig
import com.petitmatin.app.backup.BackupActionResult
import com.petitmatin.app.backup.BackupDocument
import com.petitmatin.app.backup.BackupParseResult
import com.petitmatin.app.backup.BackupSerializer
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.ThemeMode
import com.petitmatin.app.data.preferences.UserPreferences
import com.petitmatin.app.feedback.FeedbackCategory
import com.petitmatin.app.feedback.FeedbackSubmitResult
import com.petitmatin.app.ui.components.FeedbackBottomSheet
import com.petitmatin.app.ui.components.RemindersPausedBanner
import com.petitmatin.app.ui.theme.colorSchemeFor
import com.petitmatin.app.ui.theme.palettePreviewColors
import com.petitmatin.app.update.AvailableUpdate
import com.petitmatin.app.update.UpdatePromptPolicy
import com.petitmatin.app.update.UpdateState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    updateState: UpdateState,
    libraryActionsCount: Int,
    activeRemindersCount: Int,
    isRoutineTimerActive: Boolean,
    onOpenActionLibrary: () -> Unit,
    onSetRemindersPaused: (Boolean) -> Unit,
    onSetAutoAdvance: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetChimeSound: (ChimeSound) -> Unit,
    onPreviewChime: (ChimeSound) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetColorPalette: (AppColorPalette) -> Unit,
    onExportBackup: suspend (Uri) -> BackupActionResult,
    onReadBackupForPreview: suspend (Uri) -> BackupParseResult,
    onConfirmRestoreBackup: suspend (BackupDocument) -> BackupActionResult,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (AvailableUpdate) -> Unit,
    onInstallReadyUpdate: () -> Unit,
    onRetryUpdate: () -> Unit,
    onSubmitFeedback: suspend (FeedbackCategory, String) -> FeedbackSubmitResult,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var backupBusyLabel by remember { mutableStateOf<String?>(null) }
    var backupFeedback by remember { mutableStateOf<BackupActionResult?>(null) }
    var pendingImport by remember { mutableStateOf<BackupParseResult.Success?>(null) }
    val prioritizeUpdates = UpdatePromptPolicy.shouldPrioritizeInSettings(updateState)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null || backupBusyLabel != null) return@rememberLauncherForActivityResult
        backupFeedback = null
        backupBusyLabel = "Export de la sauvegarde en cours…"
        scope.launch {
            backupFeedback = onExportBackup(uri)
            backupBusyLabel = null
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null || backupBusyLabel != null) return@rememberLauncherForActivityResult
        backupFeedback = null
        backupBusyLabel = "Vérification du fichier de sauvegarde…"
        scope.launch {
            when (val result = onReadBackupForPreview(uri)) {
                is BackupParseResult.Success -> {
                    pendingImport = result
                }
                is BackupParseResult.Error -> {
                    backupFeedback = BackupActionResult.Error(result.userMessage)
                }
            }
            backupBusyLabel = null
        }
    }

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

        if (preferences.remindersPaused) {
            item(key = "reminders_paused_banner") {
                RemindersPausedBanner(
                    onResumeReminders = { onSetRemindersPaused(false) },
                )
            }
        }

        // Reminders section
        item(key = "reminders_settings") {
            SettingsCard(title = "Rappels") {
                SettingToggleRow(
                    title = "Mode pause / vacances",
                    subtitle = when {
                        preferences.remindersPaused ->
                            "Tous tes rappels sont suspendus pour le moment. Désactive ce mode pour les replanifier automatiquement."
                        activeRemindersCount > 0 ->
                            "Suspend temporairement tes $activeRemindersCount rappel${if (activeRemindersCount > 1) "s" else ""} sans perdre tes horaires habituels."
                        else ->
                            "Suspend temporairement tous les rappels de routine en un clic sans perdre tes horaires."
                    },
                    checked = preferences.remindersPaused,
                    onCheckedChange = onSetRemindersPaused,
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
            val isDarkPreview = when (preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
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

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Palette de couleurs",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Choisis l'ambiance douce qui t'accompagne au quotidien.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                ColorPaletteSelector(
                    selectedPalette = preferences.colorPalette,
                    darkTheme = isDarkPreview,
                    onSelectPalette = onSetColorPalette,
                )
            }
        }

        // Backup & restore section
        item {
            BackupSettingsCard(
                busyLabel = backupBusyLabel,
                feedback = backupFeedback,
                onExportClick = {
                    exportLauncher.launch(BackupSerializer.defaultBackupFileName())
                },
                onImportClick = {
                    importLauncher.launch(
                        arrayOf(
                            "application/json",
                            "text/plain",
                            "application/octet-stream",
                        ),
                    )
                },
            )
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

    pendingImport?.let { preview ->
        BackupImportConfirmDialog(
            preview = preview,
            isRestoring = backupBusyLabel != null,
            isRoutineTimerActive = isRoutineTimerActive,
            onDismiss = {
                if (backupBusyLabel == null) {
                    pendingImport = null
                }
            },
            onConfirm = {
                if (backupBusyLabel != null) return@BackupImportConfirmDialog
                backupBusyLabel = "Restauration en cours…"
                scope.launch {
                    val result = onConfirmRestoreBackup(preview.document)
                    backupBusyLabel = null
                    pendingImport = null
                    backupFeedback = result
                }
            },
        )
    }
}

@Composable
private fun BackupSettingsCard(
    busyLabel: String?,
    feedback: BackupActionResult?,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    val isBusy = busyLabel != null
    SettingsCard(title = "Sauvegarde et restauration") {
        Text(
            text = "Exporte tes routines, ta bibliothèque d'actions, ton historique et tes préférences dans un fichier (Google Drive ou stockage du téléphone) pour ne rien perdre.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onExportClick,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Exporter ma sauvegarde")
        }

        OutlinedButton(
            onClick = onImportClick,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Importer une sauvegarde")
        }

        if (busyLabel != null) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = busyLabel,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (feedback != null) {
            val isError = feedback is BackupActionResult.Error
            val message = when (feedback) {
                is BackupActionResult.Success -> feedback.message
                is BackupActionResult.Error -> feedback.message
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                },
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun BackupImportConfirmDialog(
    preview: BackupParseResult.Success,
    isRestoring: Boolean,
    isRoutineTimerActive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val summary = preview.summary
    val formattedDate = remember(summary.exportedAtMillis) {
        if (summary.exportedAtMillis > 0L) {
            val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH)
            Instant.ofEpochMilli(summary.exportedAtMillis)
                .atZone(ZoneId.systemDefault())
                .format(formatter)
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restaurer cette sauvegarde ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (formattedDate != null) {
                    val versionSuffix = summary.appVersion.takeIf { it.isNotBlank() }?.let { " • v$it" } ?: ""
                    Text(
                        text = "Sauvegarde du $formattedDate$versionSuffix",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val routinesText = "${summary.routinesCount} routine${if (summary.routinesCount > 1) "s" else ""}"
                        val stepsText = "${summary.routineStepsCount} étape${if (summary.routineStepsCount > 1) "s" else ""}"
                        val actionsText = "${summary.libraryActionsCount} action${if (summary.libraryActionsCount > 1) "s" else ""} dans la bibliothèque"
                        val sessionsText = "${summary.completionLogsCount} session${if (summary.completionLogsCount > 1) "s" else ""} dans l'historique"

                        Text(
                            text = "Contenu détecté :",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text("• $routinesText ($stepsText)", style = MaterialTheme.typography.bodyMedium)
                        Text("• $actionsText", style = MaterialTheme.typography.bodyMedium)
                        Text("• $sessionsText", style = MaterialTheme.typography.bodyMedium)
                        if (summary.activeRemindersCount > 0) {
                            val remindersText = "${summary.activeRemindersCount} rappel${if (summary.activeRemindersCount > 1) "s" else ""} actif${if (summary.activeRemindersCount > 1) "s" else ""}"
                            val suffix = if (preview.document.preferences.remindersPaused) {
                                "(en pause vacances)"
                            } else {
                                "(replanifiés automatiquement)"
                            }
                            Text("• $remindersText $suffix", style = MaterialTheme.typography.bodyMedium)
                        } else if (preview.document.preferences.remindersPaused) {
                            Text("• Mode pause / vacances actif", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Text(
                    text = "Cette action remplacera tes routines, ton historique et tes préférences actuels par le contenu de ce fichier.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isRoutineTimerActive) {
                    Text(
                        text = "Le chrono en cours sera arrêté avant la restauration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isRestoring,
            ) {
                if (isRestoring) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Restaurer")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isRestoring,
            ) {
                Text("Annuler")
            }
        },
    )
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

@Composable
private fun ColorPaletteSelector(
    selectedPalette: AppColorPalette,
    darkTheme: Boolean,
    onSelectPalette: (AppColorPalette) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppColorPalette.entries.chunked(2).forEach { rowPalettes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowPalettes.forEach { palette ->
                    val isSelected = palette == selectedPalette
                    val preview = palettePreviewColors(palette, darkTheme)
                    val scheme = colorSchemeFor(palette, darkTheme)

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelectPalette(palette) },
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = preview.surfaceVariant,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) preview.primary else scheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(preview.primary, preview.secondary, preview.tertiary).forEach { dotColor ->
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                                .border(
                                                    width = 1.dp,
                                                    color = preview.background.copy(alpha = 0.8f),
                                                    shape = CircleShape,
                                                ),
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(preview.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Palette sélectionnée",
                                            tint = scheme.onPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(20.dp))
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = palette.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = preview.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = palette.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = preview.onBackground.copy(alpha = 0.75f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
