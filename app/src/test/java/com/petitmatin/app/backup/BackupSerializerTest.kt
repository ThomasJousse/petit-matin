package com.petitmatin.app.backup

import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupSerializerTest {

    private fun buildRichDocument(): BackupDocument = BackupDocument(
        exportedAtMillis = 1_767_000_000_000L,
        appVersion = "2.7.0",
        routines = listOf(
            BackupRoutine(
                id = 10L,
                name = "Matin \"doux\"\n& calme",
                emoji = "☀️",
                isDefault = true,
                reminderEnabled = true,
                reminderHour = 7,
                reminderMinute = 15,
                reminderDaysMask = 31,
                sortOrder = 0,
                moment = RoutineMoment.MORNING.name,
                actions = listOf(
                    BackupRoutineAction(
                        title = "Marche sur tapis",
                        emoji = "🚶‍♀️",
                        durationSeconds = 1800,
                        note = "Avec un livre ou une vidéo\\podcast",
                        sortOrder = 0,
                        isEnabled = true,
                        subActions = listOf(
                            BackupRoutineSubAction(title = "Lire un chapitre", emoji = "📖", sortOrder = 0),
                            BackupRoutineSubAction(title = "Boire de l'eau", emoji = "💧", sortOrder = 1),
                        ),
                    ),
                    BackupRoutineAction(
                        title = "Étirements doux",
                        emoji = "🧘",
                        durationSeconds = 300,
                        note = "",
                        sortOrder = 1,
                        isEnabled = false,
                        subActions = emptyList(),
                    ),
                ),
            ),
            BackupRoutine(
                id = 20L,
                name = "Soirée calme",
                emoji = "🌙",
                isDefault = false,
                reminderEnabled = false,
                reminderHour = 21,
                reminderMinute = 45,
                reminderDaysMask = 127,
                sortOrder = 1,
                moment = RoutineMoment.EVENING.name,
                actions = listOf(
                    BackupRoutineAction(
                        title = "Tisane",
                        emoji = "🍵",
                        durationSeconds = 240,
                        note = "Verveine",
                        sortOrder = 0,
                        isEnabled = true,
                    ),
                ),
            ),
        ),
        actionLibrary = listOf(
            BackupLibraryAction(
                title = "Câlin au chat",
                emoji = "🐱",
                defaultDurationSeconds = 180,
                note = "Moment bonheur",
                category = ActionCategory.MAISON.name,
                createdAtMillis = 1_766_000_000_000L,
                sourceBuiltInId = null,
                isDeleted = false,
            ),
            BackupLibraryAction(
                title = "Faire son lit",
                emoji = "🛏️",
                defaultDurationSeconds = 120,
                note = "Supprimée par l'utilisateur",
                category = ActionCategory.MAISON.name,
                createdAtMillis = 1_765_000_000_000L,
                sourceBuiltInId = "make_bed",
                isDeleted = true,
            ),
        ),
        completionLogs = listOf(
            BackupCompletionLog(
                routineId = 10L,
                routineName = "Matin \"doux\"\n& calme",
                routineEmoji = "☀️",
                completedDate = "2026-12-28",
                completedAtMillis = 1_766_900_000_000L,
                totalDurationSeconds = 1900,
                completedStepsCount = 1,
                totalStepsCount = 2,
                mood = SessionMood.PEACEFUL.name,
                note = "Très bon moment au soleil ☀️\nAvec une tisane",
                steps = listOf(
                    BackupCompletionStepLog(
                        actionTitle = "Marche sur tapis",
                        actionEmoji = "🚶‍♀️",
                        plannedDurationSeconds = 1800,
                        actualDurationSeconds = 1900,
                        wasSkipped = false,
                        stepOrder = 0,
                        isSubAction = false,
                        parentActionTitle = "",
                    ),
                    BackupCompletionStepLog(
                        actionTitle = "Lire un chapitre",
                        actionEmoji = "📖",
                        plannedDurationSeconds = 0,
                        actualDurationSeconds = 0,
                        wasSkipped = false,
                        stepOrder = 1,
                        isSubAction = true,
                        parentActionTitle = "Marche sur tapis",
                    ),
                ),
            ),
        ),
        preferences = BackupPreferences(
            onboardingDone = true,
            autoAdvance = true,
            keepScreenOn = false,
            chimeSound = ChimeSound.GOUTTE.name,
            themeMode = ThemeMode.DARK.name,
            colorPalette = AppColorPalette.SAUGE_FORET.name,
            priorityHabits = listOf("  Marche sur tapis ", "lire un chapitre", "marche sur tapis"),
            remindersPaused = true,
        ),
    )

    @Test
    fun fullRoundTripPreservesAllDataAndComputesAccurateSummary() {
        val original = buildRichDocument()
        val encoded = BackupSerializer.encode(original)
        val decoded = BackupSerializer.decode(encoded)

        assertTrue("Expected success, got $decoded", decoded is BackupParseResult.Success)
        val success = decoded as BackupParseResult.Success

        // Priority habits are normalized, deduplicated, and sorted
        val expected = original.copy(
            preferences = original.preferences.copy(
                priorityHabits = listOf("lire un chapitre", "marche sur tapis"),
            ),
        )
        assertEquals(expected, success.document)
        assertEquals(2, success.summary.routinesCount)
        assertEquals(3, success.summary.routineStepsCount)
        assertEquals(1, success.summary.libraryActionsCount)
        assertEquals(1, success.summary.deletedBuiltInCount)
        assertEquals(1, success.summary.completionLogsCount)
        assertEquals(1, success.summary.activeRemindersCount)
        assertEquals(2, success.summary.priorityHabitsCount)
        assertEquals("2.7.0", success.summary.appVersion)
    }

    @Test
    fun handlesEmptyCollectionsAndUtf8Bom() {
        val emptyDoc = BackupDocument(
            exportedAtMillis = 0L,
            appVersion = "2.7.0",
            routines = emptyList(),
            actionLibrary = emptyList(),
            completionLogs = emptyList(),
            preferences = BackupPreferences(),
        )
        val jsonWithBom = "\uFEFF" + BackupSerializer.encode(emptyDoc)
        val result = BackupSerializer.decode(jsonWithBom)

        assertTrue(result is BackupParseResult.Success)
        val success = result as BackupParseResult.Success
        assertEquals(emptyDoc, success.document)
        assertEquals(0, success.summary.routinesCount)
        assertEquals(0, success.summary.libraryActionsCount)
        assertEquals(0, success.summary.completionLogsCount)
    }

    @Test
    fun handlesUnicodeEscapesIncludingSurrogatePairs() {
        val raw = """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1000,
              "appVersion": "2.7.0",
              "routines": [
                {
                  "id": 1,
                  "name": "Caf\u00e9 \uD83D\uDE0A",
                  "emoji": "\u2600\uFE0F",
                  "isDefault": true,
                  "reminderEnabled": false,
                  "reminderHour": 8,
                  "reminderMinute": 0,
                  "reminderDaysMask": 31,
                  "sortOrder": 0,
                  "moment": "MORNING",
                  "actions": []
                }
              ],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {}
            }
        """.trimIndent()

        val result = BackupSerializer.decode(raw)
        assertTrue(result is BackupParseResult.Success)
        val routine = (result as BackupParseResult.Success).document.routines.single()
        assertEquals("Café 😊", routine.name)
        assertNull(result.document.actionLibrary.firstOrNull())
    }

    @Test
    fun rejectsEmptyAndMalformedJson() {
        val empty = BackupSerializer.decode("   \n\t ")
        assertEquals(BackupErrorReason.EMPTY_INPUT, (empty as BackupParseResult.Error).reason)

        val garbage = BackupSerializer.decode("{not valid json")
        assertEquals(BackupErrorReason.INVALID_JSON, (garbage as BackupParseResult.Error).reason)

        val trailing = BackupSerializer.decode("{} extra")
        assertEquals(BackupErrorReason.INVALID_JSON, (trailing as BackupParseResult.Error).reason)

        val arrayRoot = BackupSerializer.decode("[1, 2, 3]")
        assertEquals(BackupErrorReason.INVALID_JSON, (arrayRoot as BackupParseResult.Error).reason)
    }

    @Test
    fun rejectsWrongFormatAndUnsupportedSchemaVersion() {
        val wrongFormat = BackupSerializer.decode("""{"format":"other-app","schemaVersion":1}""")
        assertEquals(BackupErrorReason.INVALID_FORMAT, (wrongFormat as BackupParseResult.Error).reason)

        val futureVersion = BackupSerializer.decode("""{"format":"cocon-backup","schemaVersion":99}""")
        assertEquals(BackupErrorReason.UNSUPPORTED_VERSION, (futureVersion as BackupParseResult.Error).reason)

        val zeroVersion = BackupSerializer.decode("""{"format":"cocon-backup","schemaVersion":0}""")
        assertEquals(BackupErrorReason.UNSUPPORTED_VERSION, (zeroVersion as BackupParseResult.Error).reason)
    }

    @Test
    fun rejectsMissingSectionsAndInvalidFieldValues() {
        val missingRoutines = BackupSerializer.decode(
            """{"format":"cocon-backup","schemaVersion":1,"exportedAtMillis":1,"actionLibrary":[],"completionLogs":[],"preferences":{}}""",
        )
        assertEquals(BackupErrorReason.MISSING_REQUIRED_FIELD, (missingRoutines as BackupParseResult.Error).reason)

        val invalidDate = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1,
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [
                {
                  "routineName": "Matin",
                  "completedDate": "2026-02-30",
                  "completedAtMillis": 10,
                  "totalDurationSeconds": 60,
                  "completedStepsCount": 1,
                  "totalStepsCount": 1
                }
              ],
              "preferences": {}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidDate as BackupParseResult.Error).reason)

        val invalidHour = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1,
              "routines": [
                {"name": "Matin", "reminderHour": 25, "actions": []}
              ],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidHour as BackupParseResult.Error).reason)

        val zeroDuration = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1,
              "routines": [
                {"name": "Matin", "actions": [{"title": "Eau", "durationSeconds": 0}]}
              ],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (zeroDuration as BackupParseResult.Error).reason)

        val invalidTheme = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1,
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {"themeMode": "NEON"}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidTheme as BackupParseResult.Error).reason)

        val invalidMood = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 2,
              "exportedAtMillis": 1,
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [
                {
                  "routineName": "Matin",
                  "completedDate": "2026-12-28",
                  "completedAtMillis": 10,
                  "totalDurationSeconds": 60,
                  "completedStepsCount": 1,
                  "totalStepsCount": 1,
                  "mood": "SUPER_STRESSED"
                }
              ],
              "preferences": {}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidMood as BackupParseResult.Error).reason)

        val invalidRemindersPaused = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 3,
              "exportedAtMillis": 1,
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {"remindersPaused": "yes"}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidRemindersPaused as BackupParseResult.Error).reason)

        val invalidColorPalette = BackupSerializer.decode(
            """
            {
              "format": "cocon-backup",
              "schemaVersion": 4,
              "exportedAtMillis": 1,
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {"colorPalette": "ARC_EN_CIEL"}
            }
            """.trimIndent(),
        )
        assertEquals(BackupErrorReason.INVALID_DATA, (invalidColorPalette as BackupParseResult.Error).reason)
    }

    @Test
    fun decodesLegacySchemaV1BackupWithoutMoodOrNoteFields() {
        val rawV1 = """
            {
              "format": "cocon-backup",
              "schemaVersion": 1,
              "exportedAtMillis": 1000,
              "appVersion": "2.7.0",
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [
                {
                  "routineId": 1,
                  "routineName": "Matin doux",
                  "routineEmoji": "☀️",
                  "completedDate": "2026-12-27",
                  "completedAtMillis": 2000,
                  "totalDurationSeconds": 600,
                  "completedStepsCount": 3,
                  "totalStepsCount": 3,
                  "steps": []
                }
              ],
              "preferences": {}
            }
        """.trimIndent()

        val result = BackupSerializer.decode(rawV1)
        assertTrue("Expected success, got $result", result is BackupParseResult.Success)
        val log = (result as BackupParseResult.Success).document.completionLogs.single()
        assertEquals("Matin doux", log.routineName)
        assertNull(log.mood)
        assertNull(log.note)
        assertEquals(false, result.document.preferences.remindersPaused)
    }

    @Test
    fun decodesLegacySchemaV2BackupWithoutRemindersPausedField() {
        val rawV2 = """
            {
              "format": "cocon-backup",
              "schemaVersion": 2,
              "exportedAtMillis": 1000,
              "appVersion": "2.7.0",
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {
                "onboardingDone": true,
                "autoAdvance": true,
                "keepScreenOn": true,
                "chimeSound": "CARILLON",
                "themeMode": "LIGHT",
                "priorityHabits": []
              }
            }
        """.trimIndent()

        val result = BackupSerializer.decode(rawV2)
        assertTrue("Expected success, got $result", result is BackupParseResult.Success)
        val prefs = (result as BackupParseResult.Success).document.preferences
        assertEquals(false, prefs.remindersPaused)
        assertEquals(ThemeMode.LIGHT.name, prefs.themeMode)
        assertEquals(AppColorPalette.AUBE_PECHE.name, prefs.colorPalette)
    }

    @Test
    fun decodesLegacySchemaV3BackupWithoutColorPaletteField() {
        val rawV3 = """
            {
              "format": "cocon-backup",
              "schemaVersion": 3,
              "exportedAtMillis": 1000,
              "appVersion": "2.7.0",
              "routines": [],
              "actionLibrary": [],
              "completionLogs": [],
              "preferences": {
                "onboardingDone": true,
                "autoAdvance": false,
                "keepScreenOn": true,
                "chimeSound": "GOUTTE",
                "themeMode": "DARK",
                "priorityHabits": [],
                "remindersPaused": true
              }
            }
        """.trimIndent()

        val result = BackupSerializer.decode(rawV3)
        assertTrue("Expected success, got $result", result is BackupParseResult.Success)
        val prefs = (result as BackupParseResult.Success).document.preferences
        assertEquals(true, prefs.remindersPaused)
        assertEquals(AppColorPalette.AUBE_PECHE.name, prefs.colorPalette)
    }

    @Test
    fun rejectsExcessivelyNestedJson() {
        val deep = "[".repeat(40) + "]".repeat(40)
        val result = BackupSerializer.decode(deep)
        assertEquals(BackupErrorReason.INVALID_JSON, (result as BackupParseResult.Error).reason)
    }

    @Test
    fun defaultBackupFileNameUsesIsoDate() {
        assertEquals(
            "cocon-sauvegarde-2026-12-29.json",
            BackupSerializer.defaultBackupFileName(LocalDate.of(2026, 12, 29)),
        )
    }
}
