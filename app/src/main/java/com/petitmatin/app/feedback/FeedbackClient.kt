package com.petitmatin.app.feedback

import android.os.Build
import com.petitmatin.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

enum class FeedbackCategory(val label: String, val emoji: String) {
    IDEA("Idée", "💡"),
    BUG("Petit souci", "🐛"),
    LOVE("Mot doux", "💛"),
}

data class FeedbackPayload(
    val category: FeedbackCategory,
    val message: String,
    val appVersion: String,
    val deviceInfo: String,
) {
    fun toJsonString(): String {
        fun esc(v: String): String = buildString(v.length + 4) {
            append('"')
            for (ch in v) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }
        return "{" +
            "\"category\":${esc("${category.emoji} ${category.label}")}," +
            "\"message\":${esc(message.trim())}," +
            "\"version\":${esc("v$appVersion")}," +
            "\"device\":${esc(deviceInfo)}" +
            "}"
    }
}

sealed interface FeedbackSubmitResult {
    data object Success : FeedbackSubmitResult
    data class Error(val message: String) : FeedbackSubmitResult
}

class FeedbackClient(
    private val endpointUrl: String = BuildConfig.FEEDBACK_ENDPOINT_URL,
) {
    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000

        fun currentDeviceInfo(): String {
            val brand = Build.MANUFACTURER.orEmpty().trim()
            val model = Build.MODEL.orEmpty().trim()
            val name = if (model.startsWith(brand, ignoreCase = true)) {
                model
            } else {
                "$brand $model".trim()
            }.ifBlank { "Android" }
            return "$name (Android ${Build.VERSION.RELEASE})"
        }
    }

    suspend fun sendFeedback(
        category: FeedbackCategory,
        message: String,
    ): FeedbackSubmitResult = withContext(Dispatchers.IO) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            return@withContext FeedbackSubmitResult.Error("Écris un petit message avant d'envoyer.")
        }
        if (endpointUrl.isBlank()) {
            return@withContext FeedbackSubmitResult.Error(
                "L'envoi de retours n'est pas encore activé sur cette version.",
            )
        }

        val payload = FeedbackPayload(
            category = category,
            message = trimmed,
            appVersion = BuildConfig.VERSION_NAME,
            deviceInfo = currentDeviceInfo(),
        )

        try {
            val bodyBytes = payload.toJsonString().toByteArray(Charsets.UTF_8)
            val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "PetitMatin-Android/${BuildConfig.VERSION_NAME}")
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(String(bodyBytes, Charsets.UTF_8))
                    writer.flush()
                }

                val code = conn.responseCode
                // Google Apps Script Web Apps respond with 302 -> script.googleusercontent.com after executing doPost
                val isOk = code in 200..299 || code in listOf(301, 302, 303)
                if (isOk) {
                    runCatching { conn.inputStream?.close() }
                    FeedbackSubmitResult.Success
                } else {
                    FeedbackSubmitResult.Error(
                        "Oups, impossible d'envoyer le message (code $code). Réessaie un peu plus tard.",
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            FeedbackSubmitResult.Error(
                "Envoi impossible pour le moment. Vérifie que tu es bien connectée à Internet.",
            )
        }
    }
}
