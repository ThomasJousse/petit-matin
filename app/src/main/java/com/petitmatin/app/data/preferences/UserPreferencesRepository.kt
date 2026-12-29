package com.petitmatin.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.petitmatin.app.backup.BackupPreferences
import com.petitmatin.app.history.DismissedDurationSuggestion
import com.petitmatin.app.history.DurationSuggestion
import com.petitmatin.app.history.DurationSuggestionAnalyzer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "petit_matin_prefs")

enum class ChimeSound(val label: String, val subtitle: String) {
    CARILLON("Carillon doux", "Deux notes cristallines et apaisantes"),
    GOUTTE("Marimba doux", "Trois petites notes boisées chaleureuses"),
    VIBRATION_ONLY("Vibration seule", "Discret, aucun son"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("Automatique"),
    LIGHT("Clair"),
    DARK("Sombre"),
}

enum class AppColorPalette(val label: String, val subtitle: String) {
    AUBE_PECHE("Aube pêche", "Chaleureuse et douce au réveil"),
    SAUGE_FORET("Sauge & forêt", "Fraîcheur végétale et apaisante"),
    LAVANDE_SOIR("Lavande du soir", "Calme feutré et cocon du soir"),
    SABLE_CHAUD("Sable chaud", "Douceur minérale et lumineuse"),
    ;

    companion object {
        fun fromStored(name: String?): AppColorPalette =
            entries.firstOrNull { it.name == name } ?: AUBE_PECHE
    }
}

data class UserPreferences(
    val onboardingDone: Boolean = false,
    val autoAdvance: Boolean = false,
    val keepScreenOn: Boolean = true,
    val chimeSound: ChimeSound = ChimeSound.CARILLON,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorPalette: AppColorPalette = AppColorPalette.AUBE_PECHE,
    val lastUpdateCheckMillis: Long = 0L,
    val lastPromptedUpdateTag: String = "",
    val customActionsBackfilled: Boolean = false,
    /** Normalized (trimmed, lowercase) titles of habits pinned as priorities in the Habits dashboard. */
    val priorityHabits: Set<String> = emptySet(),
    /** Dismissed smart duration suggestions so we don't nag until habits shift significantly. */
    val dismissedDurationSuggestions: Set<DismissedDurationSuggestion> = emptySet(),
    /** Vacation / pause mode suspending all scheduled routine reminders without losing schedules. */
    val remindersPaused: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val CHIME_SOUND = stringPreferencesKey("chime_sound")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val LAST_PROMPTED_UPDATE_TAG = stringPreferencesKey("last_prompted_update_tag")
        val CUSTOM_ACTIONS_BACKFILLED = booleanPreferencesKey("custom_actions_backfilled")
        val PRIORITY_HABITS = stringSetPreferencesKey("priority_habits")
        val DISMISSED_DURATION_SUGGESTIONS = stringSetPreferencesKey("dismissed_duration_suggestions")
        val REMINDERS_PAUSED = booleanPreferencesKey("reminders_paused")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            autoAdvance = prefs[Keys.AUTO_ADVANCE] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            chimeSound = prefs[Keys.CHIME_SOUND]?.let { name ->
                ChimeSound.entries.firstOrNull { it.name == name }
            } ?: ChimeSound.CARILLON,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            colorPalette = AppColorPalette.fromStored(prefs[Keys.COLOR_PALETTE]),
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L,
            lastPromptedUpdateTag = prefs[Keys.LAST_PROMPTED_UPDATE_TAG] ?: "",
            customActionsBackfilled = prefs[Keys.CUSTOM_ACTIONS_BACKFILLED] ?: false,
            priorityHabits = prefs[Keys.PRIORITY_HABITS]
                ?.map(::normalizeHabitKey)
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet(),
            dismissedDurationSuggestions = DurationSuggestionAnalyzer.decodeDismissedSuggestions(
                prefs[Keys.DISMISSED_DURATION_SUGGESTIONS].orEmpty(),
            ),
            remindersPaused = prefs[Keys.REMINDERS_PAUSED] ?: false,
        )
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setAutoAdvance(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ADVANCE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setChimeSound(sound: ChimeSound) {
        context.dataStore.edit { it[Keys.CHIME_SOUND] = sound.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        context.dataStore.edit { it[Keys.COLOR_PALETTE] = palette.name }
    }

    suspend fun setLastUpdateCheckMillis(timestampMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK] = timestampMillis }
    }

    suspend fun setLastPromptedUpdateTag(tagName: String) {
        context.dataStore.edit { it[Keys.LAST_PROMPTED_UPDATE_TAG] = tagName.trim() }
    }

    suspend fun setCustomActionsBackfilled(done: Boolean) {
        context.dataStore.edit { it[Keys.CUSTOM_ACTIONS_BACKFILLED] = done }
    }

    suspend fun setRemindersPaused(paused: Boolean) {
        context.dataStore.edit { it[Keys.REMINDERS_PAUSED] = paused }
    }

    suspend fun togglePriorityHabit(title: String) {
        val key = normalizeHabitKey(title)
        if (key.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PRIORITY_HABITS]
                ?.map(::normalizeHabitKey)
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (key in current) current.remove(key) else current.add(key)
            prefs[Keys.PRIORITY_HABITS] = current
        }
    }

    suspend fun renamePriorityHabit(oldTitle: String, newTitle: String) {
        val oldKey = normalizeHabitKey(oldTitle)
        val newKey = normalizeHabitKey(newTitle)
        if (oldKey.isEmpty() || newKey.isEmpty() || oldKey == newKey) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PRIORITY_HABITS]
                ?.map(::normalizeHabitKey)
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: return@edit
            if (oldKey in current) {
                current.remove(oldKey)
                current.add(newKey)
                prefs[Keys.PRIORITY_HABITS] = current
            }
        }
    }

    suspend fun retainOnlyPriorityHabits(allowedKeys: Set<String>) {
        val normalizedAllowed = allowedKeys
            .map(::normalizeHabitKey)
            .filter { it.isNotEmpty() }
            .toSet()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PRIORITY_HABITS]
                ?.map(::normalizeHabitKey)
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: return@edit
            val retained = current.intersect(normalizedAllowed)
            if (retained.size != current.size) {
                prefs[Keys.PRIORITY_HABITS] = retained
            }
        }
    }

    suspend fun dismissDurationSuggestion(suggestion: DurationSuggestion) {
        val normalizedTitle = DurationSuggestionAnalyzer.normalizeTitle(suggestion.actionTitle)
        if (suggestion.routineId <= 0L || normalizedTitle.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = DurationSuggestionAnalyzer.decodeDismissedSuggestions(
                prefs[Keys.DISMISSED_DURATION_SUGGESTIONS].orEmpty(),
            ).filterNot {
                it.routineId == suggestion.routineId && it.normalizedActionTitle == normalizedTitle
            }
            val updated = current + DismissedDurationSuggestion(
                routineId = suggestion.routineId,
                normalizedActionTitle = normalizedTitle,
                dismissedPlannedSeconds = suggestion.currentDurationSeconds,
                dismissedSuggestedSeconds = suggestion.suggestedDurationSeconds,
            )
            prefs[Keys.DISMISSED_DURATION_SUGGESTIONS] =
                DurationSuggestionAnalyzer.encodeDismissedSuggestions(updated)
        }
    }

    suspend fun clearDismissedDurationSuggestion(routineId: Long, actionTitle: String) {
        val normalizedTitle = DurationSuggestionAnalyzer.normalizeTitle(actionTitle)
        if (routineId <= 0L || normalizedTitle.isEmpty()) return
        context.dataStore.edit { prefs ->
            val existingRaw = prefs[Keys.DISMISSED_DURATION_SUGGESTIONS] ?: return@edit
            val current = DurationSuggestionAnalyzer.decodeDismissedSuggestions(existingRaw)
            val updated = current.filterNot {
                it.routineId == routineId && it.normalizedActionTitle == normalizedTitle
            }
            if (updated.size != current.size) {
                prefs[Keys.DISMISSED_DURATION_SUGGESTIONS] =
                    DurationSuggestionAnalyzer.encodeDismissedSuggestions(updated)
            }
        }
    }

    suspend fun renameDismissedDurationSuggestion(oldTitle: String, newTitle: String) {
        val oldKey = DurationSuggestionAnalyzer.normalizeTitle(oldTitle)
        val newKey = DurationSuggestionAnalyzer.normalizeTitle(newTitle)
        if (oldKey.isEmpty() || newKey.isEmpty() || oldKey == newKey) return
        context.dataStore.edit { prefs ->
            val existingRaw = prefs[Keys.DISMISSED_DURATION_SUGGESTIONS] ?: return@edit
            val current = DurationSuggestionAnalyzer.decodeDismissedSuggestions(existingRaw)
            if (current.none { it.normalizedActionTitle == oldKey }) return@edit
            val updated = current.map { entry ->
                if (entry.normalizedActionTitle == oldKey) {
                    entry.copy(normalizedActionTitle = newKey)
                } else {
                    entry
                }
            }
            prefs[Keys.DISMISSED_DURATION_SUGGESTIONS] =
                DurationSuggestionAnalyzer.encodeDismissedSuggestions(updated)
        }
    }

    suspend fun restoreFromBackup(
        backupPrefs: BackupPreferences,
        ensureOnboardingDone: Boolean = true,
    ) {
        val chime = ChimeSound.entries.firstOrNull { it.name == backupPrefs.chimeSound }
            ?: ChimeSound.CARILLON
        val theme = ThemeMode.entries.firstOrNull { it.name == backupPrefs.themeMode }
            ?: ThemeMode.SYSTEM
        val palette = AppColorPalette.fromStored(backupPrefs.colorPalette)
        val normalizedPriorities = backupPrefs.priorityHabits
            .map(::normalizeHabitKey)
            .filter { it.isNotEmpty() }
            .toSet()

        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = backupPrefs.onboardingDone || ensureOnboardingDone
            prefs[Keys.AUTO_ADVANCE] = backupPrefs.autoAdvance
            prefs[Keys.KEEP_SCREEN_ON] = backupPrefs.keepScreenOn
            prefs[Keys.CHIME_SOUND] = chime.name
            prefs[Keys.THEME_MODE] = theme.name
            prefs[Keys.COLOR_PALETTE] = palette.name
            prefs[Keys.PRIORITY_HABITS] = normalizedPriorities
            prefs[Keys.CUSTOM_ACTIONS_BACKFILLED] = true
            prefs[Keys.REMINDERS_PAUSED] = backupPrefs.remindersPaused
            prefs.remove(Keys.DISMISSED_DURATION_SUGGESTIONS)
        }
    }

    companion object {
        fun normalizeHabitKey(title: String): String = title.trim().lowercase()
    }
}
