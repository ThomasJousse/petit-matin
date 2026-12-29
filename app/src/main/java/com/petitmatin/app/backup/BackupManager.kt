package com.petitmatin.app.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import com.petitmatin.app.BuildConfig
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import com.petitmatin.app.data.repository.RoutineRepository
import com.petitmatin.app.reminder.ReminderScheduler
import com.petitmatin.app.timer.RoutineTimerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class BackupManager(
    private val appContext: Context,
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val timerController: RoutineTimerController,
) {
    companion object {
        private const val TAG = "BackupManager"
    }

    suspend fun exportToUri(uri: Uri): BackupActionResult = withContext(Dispatchers.IO) {
        try {
            val snapshot = routineRepository.exportBackupSnapshot()
            val prefs = preferencesRepository.preferences.first()
            val document = BackupDocument(
                exportedAtMillis = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME,
                routines = snapshot.routines,
                actionLibrary = snapshot.actionLibrary,
                completionLogs = snapshot.completionLogs,
                preferences = BackupPreferences(
                    onboardingDone = prefs.onboardingDone,
                    autoAdvance = prefs.autoAdvance,
                    keepScreenOn = prefs.keepScreenOn,
                    chimeSound = prefs.chimeSound.name,
                    themeMode = prefs.themeMode.name,
                    colorPalette = prefs.colorPalette.name,
                    priorityHabits = prefs.priorityHabits.sorted(),
                    remindersPaused = prefs.remindersPaused,
                ),
            )
            val jsonBytes = BackupSerializer.encode(document).toByteArray(Charsets.UTF_8)
            val outputStream = try {
                appContext.contentResolver.openOutputStream(uri, "wt")
            } catch (_: Exception) {
                appContext.contentResolver.openOutputStream(uri)
            } ?: return@withContext BackupActionResult.Error(
                "Impossible d'ouvrir l'emplacement choisi pour enregistrer la sauvegarde.",
            )

            outputStream.use { out ->
                out.write(jsonBytes)
                out.flush()
            }

            val summary = BackupSerializer.summarize(document)
            val routinesLabel = "${summary.routinesCount} routine${if (summary.routinesCount > 1) "s" else ""}"
            val sessionsLabel = "${summary.completionLogsCount} session${if (summary.completionLogsCount > 1) "s" else ""}"
            BackupActionResult.Success(
                "Sauvegarde enregistrée ($routinesLabel, $sessionsLabel) ✨",
            )
        } catch (e: Exception) {
            Log.w(TAG, "Backup export failed", e)
            BackupActionResult.Error(
                "Impossible d'enregistrer la sauvegarde. Vérifie l'emplacement choisi ou réessaie.",
            )
        }
    }

    suspend fun readAndValidateFromUri(uri: Uri): BackupParseResult = withContext(Dispatchers.IO) {
        try {
            val inputStream = appContext.contentResolver.openInputStream(uri)
                ?: return@withContext BackupParseResult.Error(
                    reason = BackupErrorReason.IO_ERROR,
                    userMessage = "Impossible d'ouvrir le fichier sélectionné.",
                )

            val bytes = inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_BACKUP_FILE_BYTES) {
                        return@withContext BackupParseResult.Error(
                            reason = BackupErrorReason.FILE_TOO_LARGE,
                            userMessage = "Ce fichier est trop volumineux pour être une sauvegarde Cocon.",
                        )
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }

            val rawText = String(bytes, Charsets.UTF_8)
            BackupSerializer.decode(rawText)
        } catch (e: Exception) {
            Log.w(TAG, "Backup read failed", e)
            BackupParseResult.Error(
                reason = BackupErrorReason.IO_ERROR,
                userMessage = "Impossible de lire ce fichier. Vérifie qu'il est bien accessible sur ton appareil ou Drive.",
            )
        }
    }

    suspend fun restoreBackup(document: BackupDocument): BackupActionResult = withContext(Dispatchers.IO) {
        try {
            val oldRoutineIds = routineRepository.getAllRoutineIds()
            if (timerController.state.value.isActive) {
                timerController.stopAndReset()
            }

            val restoredRoutines = routineRepository.restoreBackupSnapshot(
                routines = document.routines,
                actionLibrary = document.actionLibrary,
                completionLogs = document.completionLogs,
            )

            preferencesRepository.restoreFromBackup(
                backupPrefs = document.preferences,
                ensureOnboardingDone = true,
            )

            routineRepository.ensureBuiltInLibrarySeeded()

            // Cancel previously scheduled alarms and sync restored reminders according to vacation mode
            oldRoutineIds.forEach { oldId ->
                reminderScheduler.cancelForRoutine(oldId)
            }
            val remindersPaused = document.preferences.remindersPaused
            reminderScheduler.syncAllRoutines(
                routines = restoredRoutines,
                remindersPaused = remindersPaused,
            )

            val activeReminders = restoredRoutines.count { it.reminderEnabled }
            val reminderSuffix = when {
                activeReminders > 0 && remindersPaused ->
                    " ($activeReminders rappel${if (activeReminders > 1) "s" else ""} en pause vacances)"
                activeReminders > 0 ->
                    " ($activeReminders rappel${if (activeReminders > 1) "s" else ""} replanifié${if (activeReminders > 1) "s" else ""})"
                remindersPaused ->
                    " (mode pause vacances actif)"
                else -> ""
            }
            BackupActionResult.Success("Sauvegarde restaurée avec succès ✨$reminderSuffix")
        } catch (e: Exception) {
            Log.w(TAG, "Backup restore failed", e)
            BackupActionResult.Error(
                "La restauration a échoué. Tes données actuelles n'ont pas été modifiées.",
            )
        }
    }
}
