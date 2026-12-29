package com.petitmatin.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.petitmatin.app.update.AvailableUpdate
import com.petitmatin.app.update.UpdateState
import kotlin.math.roundToInt

@Composable
fun UpdatePromptDialog(
    updateState: UpdateState,
    onStartDownload: (AvailableUpdate) -> Unit,
    onInstallReady: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeUpdate = when (updateState) {
        is UpdateState.Available -> updateState.update
        is UpdateState.Downloading -> updateState.update
        is UpdateState.ReadyToInstall -> updateState.update
        is UpdateState.Error -> updateState.failedUpdate
        else -> null
    } ?: return

    val titleText = when (updateState) {
        is UpdateState.Available -> "✨ Nouvelle version v${activeUpdate.versionName}"
        is UpdateState.Downloading -> "Mise à jour v${activeUpdate.versionName}"
        is UpdateState.ReadyToInstall -> "Mise à jour v${activeUpdate.versionName} prête"
        is UpdateState.Error -> "Téléchargement interrompu"
        else -> return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (updateState) {
                    is UpdateState.Available -> {
                        Text(
                            text = "Une nouvelle version de Cocon est prête avec les dernières améliorations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (activeUpdate.releaseNotes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp),
                            ) {
                                Text(
                                    text = activeUpdate.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp),
                                )
                            }
                        }
                    }

                    is UpdateState.Downloading -> {
                        val pct = updateState.progress?.let { " ${(it * 100).roundToInt()} %" } ?: ""
                        Text(
                            text = "Téléchargement en cours…$pct",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (updateState.progress != null) {
                            LinearProgressIndicator(
                                progress = { updateState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                strokeCap = StrokeCap.Round,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                strokeCap = StrokeCap.Round,
                            )
                        }
                    }

                    is UpdateState.ReadyToInstall -> {
                        Text(
                            text = if (updateState.needsInstallPermission) {
                                "Autorise « Cocon » à installer des applications dans les paramètres qui viennent de s'ouvrir, puis reviens ici ou touche le bouton ci-dessous."
                            } else {
                                "Le téléchargement est terminé ! Touche le bouton ci-dessous si l'installateur Android ne s'est pas ouvert."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdateState.Error -> {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (updateState) {
                is UpdateState.Available -> {
                    Button(
                        onClick = { onStartDownload(updateState.update) },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mettre à jour")
                    }
                }

                is UpdateState.Downloading -> {
                    TextButton(onClick = onDismiss) {
                        Text("En arrière-plan")
                    }
                }

                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onInstallReady,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text("Installer maintenant")
                    }
                }

                is UpdateState.Error -> {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Réessayer")
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            if (updateState !is UpdateState.Downloading) {
                TextButton(onClick = onDismiss) {
                    Text(if (updateState is UpdateState.ReadyToInstall) "Fermer" else "Plus tard")
                }
            }
        },
    )
}
