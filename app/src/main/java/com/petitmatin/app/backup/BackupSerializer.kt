package com.petitmatin.app.backup

import com.petitmatin.app.data.local.RoutineMoment
import com.petitmatin.app.data.local.SessionMood
import com.petitmatin.app.data.model.ActionCategory
import com.petitmatin.app.data.preferences.AppColorPalette
import com.petitmatin.app.data.preferences.ChimeSound
import com.petitmatin.app.data.preferences.ThemeMode
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object BackupSerializer {
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun defaultBackupFileName(date: LocalDate = LocalDate.now()): String {
        return "cocon-sauvegarde-${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"
    }

    fun summarize(document: BackupDocument): BackupSummary {
        return BackupSummary(
            exportedAtMillis = document.exportedAtMillis,
            appVersion = document.appVersion,
            routinesCount = document.routines.size,
            routineStepsCount = document.routines.sumOf { it.actions.size },
            libraryActionsCount = document.actionLibrary.count { !it.isDeleted },
            deletedBuiltInCount = document.actionLibrary.count { it.isDeleted },
            completionLogsCount = document.completionLogs.size,
            activeRemindersCount = document.routines.count { it.reminderEnabled },
            priorityHabitsCount = document.preferences.priorityHabits.size,
        )
    }

    fun encode(document: BackupDocument): String {
        val root = JsonObj(
            linkedMapOf(
                "format" to JsonStr(BACKUP_FORMAT_ID),
                "schemaVersion" to JsonNum(document.schemaVersion.toString()),
                "exportedAtMillis" to JsonNum(document.exportedAtMillis.toString()),
                "appVersion" to JsonStr(document.appVersion),
                "routines" to JsonArr(document.routines.map(::encodeRoutine)),
                "actionLibrary" to JsonArr(document.actionLibrary.map(::encodeLibraryAction)),
                "completionLogs" to JsonArr(document.completionLogs.map(::encodeCompletionLog)),
                "preferences" to encodePreferences(document.preferences),
            ),
        )
        return BackupJsonCodec.stringify(root)
    }

    fun decode(rawJson: String): BackupParseResult {
        val cleaned = rawJson.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return BackupParseResult.Error(
                reason = BackupErrorReason.EMPTY_INPUT,
                userMessage = "Le fichier sélectionné est vide.",
            )
        }
        if (cleaned.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_FILE_BYTES) {
            return BackupParseResult.Error(
                reason = BackupErrorReason.FILE_TOO_LARGE,
                userMessage = "Ce fichier est trop volumineux pour être une sauvegarde Cocon.",
            )
        }

        val parsed = try {
            BackupJsonCodec.parse(cleaned)
        } catch (_: JsonParseException) {
            return BackupParseResult.Error(
                reason = BackupErrorReason.INVALID_JSON,
                userMessage = "Ce fichier n'est pas un fichier JSON valide.",
            )
        }

        val root = parsed as? JsonObj ?: return BackupParseResult.Error(
            reason = BackupErrorReason.INVALID_JSON,
            userMessage = "Le fichier de sauvegarde a une structure invalide.",
        )

        val format = (root.entries["format"] as? JsonStr)?.value
        if (format != BACKUP_FORMAT_ID) {
            return BackupParseResult.Error(
                reason = BackupErrorReason.INVALID_FORMAT,
                userMessage = "Ce fichier ne semble pas être une sauvegarde créée par Cocon.",
            )
        }

        val schemaVersionVal = root.entries["schemaVersion"]
            ?: return missingField("schemaVersion")
        val schemaVersion = (schemaVersionVal as? JsonNum)?.toIntOrNull()
            ?: return invalidData("La version de sauvegarde est invalide.")
        if (schemaVersion < 1 || schemaVersion > MAX_SUPPORTED_BACKUP_SCHEMA_VERSION) {
            return BackupParseResult.Error(
                reason = BackupErrorReason.UNSUPPORTED_VERSION,
                userMessage = if (schemaVersion > MAX_SUPPORTED_BACKUP_SCHEMA_VERSION) {
                    "Cette sauvegarde a été créée avec une version plus récente de Cocon. Mets l'application à jour avant de l'importer."
                } else {
                    "La version de cette sauvegarde n'est pas prise en charge."
                },
            )
        }

        return try {
            val exportedAtMillis = root.requireLong("exportedAtMillis", min = 0L)
            val appVersion = root.optString("appVersion", default = "")

            val routinesArr = root.requireArray("routines")
            val routines = routinesArr.items.mapIndexed { idx, item ->
                decodeRoutine(item, idx)
            }

            val libraryArr = root.requireArray("actionLibrary")
            val actionLibrary = libraryArr.items.mapIndexed { idx, item ->
                decodeLibraryAction(item, idx)
            }

            val logsArr = root.requireArray("completionLogs")
            val completionLogs = logsArr.items.mapIndexed { idx, item ->
                decodeCompletionLog(item, idx)
            }

            val prefsObj = root.requireObject("preferences")
            val preferences = decodePreferences(prefsObj)

            val doc = BackupDocument(
                format = BACKUP_FORMAT_ID,
                schemaVersion = schemaVersion,
                exportedAtMillis = exportedAtMillis,
                appVersion = appVersion,
                routines = routines,
                actionLibrary = actionLibrary,
                completionLogs = completionLogs,
                preferences = preferences,
            )
            BackupParseResult.Success(document = doc, summary = summarize(doc))
        } catch (e: ValidationException) {
            BackupParseResult.Error(reason = e.reason, userMessage = e.userMessage)
        }
    }

    private fun encodeRoutine(routine: BackupRoutine): JsonObj = JsonObj(
        linkedMapOf(
            "id" to JsonNum(routine.id.toString()),
            "name" to JsonStr(routine.name),
            "emoji" to JsonStr(routine.emoji),
            "isDefault" to JsonBool(routine.isDefault),
            "reminderEnabled" to JsonBool(routine.reminderEnabled),
            "reminderHour" to JsonNum(routine.reminderHour.toString()),
            "reminderMinute" to JsonNum(routine.reminderMinute.toString()),
            "reminderDaysMask" to JsonNum(routine.reminderDaysMask.toString()),
            "sortOrder" to JsonNum(routine.sortOrder.toString()),
            "moment" to JsonStr(routine.moment),
            "actions" to JsonArr(routine.actions.map(::encodeRoutineAction)),
        ),
    )

    private fun encodeRoutineAction(action: BackupRoutineAction): JsonObj = JsonObj(
        linkedMapOf(
            "title" to JsonStr(action.title),
            "emoji" to JsonStr(action.emoji),
            "durationSeconds" to JsonNum(action.durationSeconds.toString()),
            "note" to JsonStr(action.note),
            "sortOrder" to JsonNum(action.sortOrder.toString()),
            "isEnabled" to JsonBool(action.isEnabled),
            "subActions" to JsonArr(action.subActions.map(::encodeSubAction)),
        ),
    )

    private fun encodeSubAction(sub: BackupRoutineSubAction): JsonObj = JsonObj(
        linkedMapOf(
            "title" to JsonStr(sub.title),
            "emoji" to JsonStr(sub.emoji),
            "sortOrder" to JsonNum(sub.sortOrder.toString()),
        ),
    )

    private fun encodeLibraryAction(action: BackupLibraryAction): JsonObj = JsonObj(
        linkedMapOf(
            "title" to JsonStr(action.title),
            "emoji" to JsonStr(action.emoji),
            "defaultDurationSeconds" to JsonNum(action.defaultDurationSeconds.toString()),
            "note" to JsonStr(action.note),
            "category" to JsonStr(action.category),
            "createdAtMillis" to JsonNum(action.createdAtMillis.toString()),
            "sourceBuiltInId" to (action.sourceBuiltInId?.let(::JsonStr) ?: JsonNull),
            "isDeleted" to JsonBool(action.isDeleted),
        ),
    )

    private fun encodeCompletionLog(log: BackupCompletionLog): JsonObj = JsonObj(
        linkedMapOf(
            "routineId" to JsonNum(log.routineId.toString()),
            "routineName" to JsonStr(log.routineName),
            "routineEmoji" to JsonStr(log.routineEmoji),
            "completedDate" to JsonStr(log.completedDate),
            "completedAtMillis" to JsonNum(log.completedAtMillis.toString()),
            "totalDurationSeconds" to JsonNum(log.totalDurationSeconds.toString()),
            "completedStepsCount" to JsonNum(log.completedStepsCount.toString()),
            "totalStepsCount" to JsonNum(log.totalStepsCount.toString()),
            "mood" to (log.mood?.let(::JsonStr) ?: JsonNull),
            "note" to (log.note?.let(::JsonStr) ?: JsonNull),
            "steps" to JsonArr(log.steps.map(::encodeCompletionStepLog)),
        ),
    )

    private fun encodeCompletionStepLog(step: BackupCompletionStepLog): JsonObj = JsonObj(
        linkedMapOf(
            "actionTitle" to JsonStr(step.actionTitle),
            "actionEmoji" to JsonStr(step.actionEmoji),
            "plannedDurationSeconds" to JsonNum(step.plannedDurationSeconds.toString()),
            "actualDurationSeconds" to JsonNum(step.actualDurationSeconds.toString()),
            "wasSkipped" to JsonBool(step.wasSkipped),
            "stepOrder" to JsonNum(step.stepOrder.toString()),
            "isSubAction" to JsonBool(step.isSubAction),
            "parentActionTitle" to JsonStr(step.parentActionTitle),
        ),
    )

    private fun encodePreferences(prefs: BackupPreferences): JsonObj = JsonObj(
        linkedMapOf(
            "onboardingDone" to JsonBool(prefs.onboardingDone),
            "autoAdvance" to JsonBool(prefs.autoAdvance),
            "keepScreenOn" to JsonBool(prefs.keepScreenOn),
            "chimeSound" to JsonStr(prefs.chimeSound),
            "themeMode" to JsonStr(prefs.themeMode),
            "colorPalette" to JsonStr(prefs.colorPalette),
            "priorityHabits" to JsonArr(
                prefs.priorityHabits
                    .map(UserPreferencesRepository::normalizeHabitKey)
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
                    .map(::JsonStr),
            ),
            "remindersPaused" to JsonBool(prefs.remindersPaused),
        ),
    )

    private fun decodeRoutine(value: JsonValue, index: Int): BackupRoutine {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Une routine du fichier est mal formée.",
        )
        val name = obj.requireNonBlankString("name", "Le nom d'une routine est manquant.")
        val emoji = obj.optString("emoji", "☀️").ifBlank { "☀️" }
        val momentRaw = obj.optString("moment", RoutineMoment.ANYTIME.name)
        val validMoment = RoutineMoment.entries.firstOrNull { it.name == momentRaw }
            ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le moment de la routine « $name » est invalide.",
            )
        val actionsArr = obj.requireArray("actions")
        val actions = actionsArr.items.mapIndexed { actionIdx, item ->
            decodeRoutineAction(item, actionIdx)
        }
        return BackupRoutine(
            id = obj.optLong("id", default = 0L, min = 0L),
            name = name,
            emoji = emoji,
            isDefault = obj.optBoolean("isDefault", default = false),
            reminderEnabled = obj.optBoolean("reminderEnabled", default = false),
            reminderHour = obj.optInt("reminderHour", default = 7, min = 0, max = 23),
            reminderMinute = obj.optInt("reminderMinute", default = 30, min = 0, max = 59),
            reminderDaysMask = obj.optInt("reminderDaysMask", default = 31, min = 0, max = 127),
            sortOrder = obj.optInt("sortOrder", default = index, min = 0),
            moment = validMoment.name,
            actions = actions,
        )
    }

    private fun decodeRoutineAction(value: JsonValue, index: Int): BackupRoutineAction {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Une étape de routine est mal formée.",
        )
        val title = obj.requireNonBlankString("title", "Le titre d'une étape est manquant.")
        val emoji = obj.optString("emoji", "✨").ifBlank { "✨" }
        val durationSeconds = obj.requireInt("durationSeconds", min = 1)
        val subActionsArr = obj.optArray("subActions")
        val subActions = subActionsArr.items.mapIndexed { subIdx, item ->
            decodeSubAction(item, subIdx)
        }
        return BackupRoutineAction(
            title = title,
            emoji = emoji,
            durationSeconds = durationSeconds,
            note = obj.optString("note", ""),
            sortOrder = obj.optInt("sortOrder", default = index, min = 0),
            isEnabled = obj.optBoolean("isEnabled", default = true),
            subActions = subActions,
        )
    }

    private fun decodeSubAction(value: JsonValue, index: Int): BackupRoutineSubAction {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Une sous-action est mal formée.",
        )
        val title = obj.requireNonBlankString("title", "Le titre d'une sous-action est manquant.")
        val emoji = obj.optString("emoji", "✨").ifBlank { "✨" }
        return BackupRoutineSubAction(
            title = title,
            emoji = emoji,
            sortOrder = obj.optInt("sortOrder", default = index, min = 0),
        )
    }

    private fun decodeLibraryAction(value: JsonValue, @Suppress("UNUSED_PARAMETER") index: Int): BackupLibraryAction {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Une action de la bibliothèque est mal formée.",
        )
        val title = obj.requireNonBlankString("title", "Le titre d'une action de la bibliothèque est manquant.")
        val emoji = obj.optString("emoji", "✨").ifBlank { "✨" }
        val defaultDurationSeconds = obj.requireInt("defaultDurationSeconds", min = 1)
        val categoryRaw = obj.optString("category", ActionCategory.ESPRIT.name)
        val validCategory = ActionCategory.entries.firstOrNull { it.name == categoryRaw }
            ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "La catégorie de l'action « $title » est invalide.",
            )
        val sourceBuiltInId = obj.optNullableString("sourceBuiltInId")?.trim()?.takeIf { it.isNotEmpty() }
        return BackupLibraryAction(
            title = title,
            emoji = emoji,
            defaultDurationSeconds = defaultDurationSeconds,
            note = obj.optString("note", ""),
            category = validCategory.name,
            createdAtMillis = obj.optLong("createdAtMillis", default = 0L, min = 0L),
            sourceBuiltInId = sourceBuiltInId,
            isDeleted = obj.optBoolean("isDeleted", default = false),
        )
    }

    private fun decodeCompletionLog(value: JsonValue, @Suppress("UNUSED_PARAMETER") index: Int): BackupCompletionLog {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Une session d'historique est mal formée.",
        )
        val routineName = obj.requireNonBlankString("routineName", "Le nom de routine d'une session est manquant.")
        val routineEmoji = obj.optString("routineEmoji", "☀️").ifBlank { "☀️" }
        val completedDate = obj.requireNonBlankString("completedDate", "La date d'une session est manquante.")
        if (!ISO_DATE_REGEX.matches(completedDate) || runCatching { LocalDate.parse(completedDate) }.isFailure) {
            throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Une date de l'historique est invalide ($completedDate).",
            )
        }
        val completedAtMillis = obj.requireLong("completedAtMillis", min = 0L)
        val totalDurationSeconds = obj.requireInt("totalDurationSeconds", min = 0)
        val completedStepsCount = obj.requireInt("completedStepsCount", min = 0)
        val totalStepsCount = obj.requireInt("totalStepsCount", min = 0)
        val moodRaw = obj.optNullableString("mood")?.trim()?.takeIf { it.isNotEmpty() }
        val validMood = if (moodRaw != null) {
            SessionMood.fromStored(moodRaw)?.name ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "L'humeur enregistrée pour une session est invalide.",
            )
        } else {
            null
        }
        val note = SessionMood.sanitizeNote(obj.optNullableString("note"))
        val stepsArr = obj.optArray("steps")
        val steps = stepsArr.items.mapIndexed { stepIdx, item ->
            decodeCompletionStepLog(item, stepIdx)
        }
        return BackupCompletionLog(
            routineId = obj.optLong("routineId", default = 0L, min = 0L),
            routineName = routineName,
            routineEmoji = routineEmoji,
            completedDate = completedDate,
            completedAtMillis = completedAtMillis,
            totalDurationSeconds = totalDurationSeconds,
            completedStepsCount = completedStepsCount,
            totalStepsCount = totalStepsCount,
            mood = validMood,
            note = note,
            steps = steps,
        )
    }

    private fun decodeCompletionStepLog(value: JsonValue, index: Int): BackupCompletionStepLog {
        val obj = value as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le détail d'une étape d'historique est mal formé.",
        )
        val actionTitle = obj.requireNonBlankString("actionTitle", "Le titre d'une étape d'historique est manquant.")
        val actionEmoji = obj.optString("actionEmoji", "✨").ifBlank { "✨" }
        return BackupCompletionStepLog(
            actionTitle = actionTitle,
            actionEmoji = actionEmoji,
            plannedDurationSeconds = obj.requireInt("plannedDurationSeconds", min = 0),
            actualDurationSeconds = obj.requireInt("actualDurationSeconds", min = 0),
            wasSkipped = obj.requireBoolean("wasSkipped"),
            stepOrder = obj.optInt("stepOrder", default = index, min = 0),
            isSubAction = obj.optBoolean("isSubAction", default = false),
            parentActionTitle = obj.optString("parentActionTitle", ""),
        )
    }

    private fun decodePreferences(obj: JsonObj): BackupPreferences {
        val chimeRaw = obj.optString("chimeSound", ChimeSound.CARILLON.name)
        val validChime = ChimeSound.entries.firstOrNull { it.name == chimeRaw }
            ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le son de fin d'étape enregistré est invalide.",
            )
        val themeRaw = obj.optString("themeMode", ThemeMode.SYSTEM.name)
        val validTheme = ThemeMode.entries.firstOrNull { it.name == themeRaw }
            ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le thème enregistré est invalide.",
            )
        val paletteRaw = obj.optString("colorPalette", AppColorPalette.AUBE_PECHE.name)
        val validPalette = AppColorPalette.entries.firstOrNull { it.name == paletteRaw }
            ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "La palette de couleurs enregistrée est invalide.",
            )
        val prioritiesArr = obj.optArray("priorityHabits")
        val priorityHabits = prioritiesArr.items.map { item ->
            val str = item as? JsonStr ?: throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "La liste des habitudes prioritaires est invalide.",
            )
            UserPreferencesRepository.normalizeHabitKey(str.value)
        }.filter { it.isNotEmpty() }.distinct().sorted()

        return BackupPreferences(
            onboardingDone = obj.optBoolean("onboardingDone", default = true),
            autoAdvance = obj.optBoolean("autoAdvance", default = false),
            keepScreenOn = obj.optBoolean("keepScreenOn", default = true),
            chimeSound = validChime.name,
            themeMode = validTheme.name,
            colorPalette = validPalette.name,
            priorityHabits = priorityHabits,
            remindersPaused = obj.optBoolean("remindersPaused", default = false),
        )
    }

    private fun missingField(field: String): BackupParseResult.Error = BackupParseResult.Error(
        reason = BackupErrorReason.MISSING_REQUIRED_FIELD,
        userMessage = "Le fichier de sauvegarde est incomplet (champ manquant : $field).",
    )

    private fun invalidData(message: String): BackupParseResult.Error = BackupParseResult.Error(
        reason = BackupErrorReason.INVALID_DATA,
        userMessage = message,
    )

    private class ValidationException(
        val reason: BackupErrorReason,
        val userMessage: String,
    ) : Exception(userMessage)

    private fun JsonObj.requireObject(key: String): JsonObj {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            "Le fichier de sauvegarde est incomplet (section « $key » manquante).",
        )
        return raw as? JsonObj ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "La section « $key » du fichier est invalide.",
        )
    }

    private fun JsonObj.requireArray(key: String): JsonArr {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            "Le fichier de sauvegarde est incomplet (section « $key » manquante).",
        )
        return raw as? JsonArr ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "La section « $key » du fichier est invalide.",
        )
    }

    private fun JsonObj.optArray(key: String): JsonArr {
        val raw = entries[key] ?: return JsonArr(emptyList())
        return raw as? JsonArr ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "La liste « $key » du fichier est invalide.",
        )
    }

    private fun JsonObj.requireNonBlankString(key: String, errorMsg: String): String {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            errorMsg,
        )
        val str = (raw as? JsonStr)?.value?.trim()
            ?: throw ValidationException(BackupErrorReason.INVALID_DATA, errorMsg)
        if (str.isEmpty()) {
            throw ValidationException(BackupErrorReason.INVALID_DATA, errorMsg)
        }
        return str
    }

    private fun JsonObj.optString(key: String, default: String): String {
        val raw = entries[key] ?: return default
        if (raw is JsonNull) return default
        return (raw as? JsonStr)?.value ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » a un format invalide.",
        )
    }

    private fun JsonObj.optNullableString(key: String): String? {
        val raw = entries[key] ?: return null
        if (raw is JsonNull) return null
        return (raw as? JsonStr)?.value ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » a un format invalide.",
        )
    }

    private fun JsonObj.requireBoolean(key: String): Boolean {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            "Le fichier de sauvegarde est incomplet (champ « $key » manquant).",
        )
        return (raw as? JsonBool)?.value ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » a un format invalide.",
        )
    }

    private fun JsonObj.optBoolean(key: String, default: Boolean): Boolean {
        val raw = entries[key] ?: return default
        return (raw as? JsonBool)?.value ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » a un format invalide.",
        )
    }

    private fun JsonObj.requireInt(key: String, min: Int = Int.MIN_VALUE, max: Int = Int.MAX_VALUE): Int {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            "Le fichier de sauvegarde est incomplet (champ « $key » manquant).",
        )
        val num = (raw as? JsonNum)?.toIntOrNull() ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » doit être un nombre entier.",
        )
        if (num < min || num > max) {
            throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le champ « $key » contient une valeur hors limites.",
            )
        }
        return num
    }

    private fun JsonObj.optInt(
        key: String,
        default: Int,
        min: Int = Int.MIN_VALUE,
        max: Int = Int.MAX_VALUE,
    ): Int {
        val raw = entries[key] ?: return default
        val num = (raw as? JsonNum)?.toIntOrNull() ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » doit être un nombre entier.",
        )
        if (num < min || num > max) {
            throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le champ « $key » contient une valeur hors limites.",
            )
        }
        return num
    }

    private fun JsonObj.requireLong(key: String, min: Long = Long.MIN_VALUE): Long {
        val raw = entries[key] ?: throw ValidationException(
            BackupErrorReason.MISSING_REQUIRED_FIELD,
            "Le fichier de sauvegarde est incomplet (champ « $key » manquant).",
        )
        val num = (raw as? JsonNum)?.toLongOrNull() ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » doit être un nombre entier.",
        )
        if (num < min) {
            throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le champ « $key » contient une valeur invalide.",
            )
        }
        return num
    }

    private fun JsonObj.optLong(key: String, default: Long, min: Long = Long.MIN_VALUE): Long {
        val raw = entries[key] ?: return default
        val num = (raw as? JsonNum)?.toLongOrNull() ?: throw ValidationException(
            BackupErrorReason.INVALID_DATA,
            "Le champ « $key » doit être un nombre entier.",
        )
        if (num < min) {
            throw ValidationException(
                BackupErrorReason.INVALID_DATA,
                "Le champ « $key » contient une valeur invalide.",
            )
        }
        return num
    }
}
