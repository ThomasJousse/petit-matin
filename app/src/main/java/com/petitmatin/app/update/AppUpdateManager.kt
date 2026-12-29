package com.petitmatin.app.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.petitmatin.app.BuildConfig
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class AppUpdateManager(
    private val appContext: Context,
    private val preferencesRepository: UserPreferencesRepository,
) {
    companion object {
        private const val TAG = "AppUpdateManager"
        private const val GITHUB_OWNER = "ThomasJousse"
        private const val GITHUB_REPO = "petit-matin"
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        private const val AUTO_CHECK_INTERVAL_MS = 2 * 60 * 1000L // 2 minutes (uses ETag 304)
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    private sealed interface ReleaseFetchResult {
        data object NotModified : ReleaseFetchResult
        data class Body(val jsonText: String, val etag: String?) : ReleaseFetchResult
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val quietCheckInFlight = AtomicBoolean(false)
    private val hasCheckedInCurrentSession = AtomicBoolean(false)
    @Volatile
    private var lastUpToDateEtag: String? = null

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _bannerDismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _bannerDismissed.asStateFlow()

    fun dismissHomeBanner() {
        _bannerDismissed.value = true
    }

    /**
     * Called when the app returns to foreground: resumes install if unknown-sources permission
     * was just granted, or triggers a quiet background check if the 30-min interval has elapsed.
     */
    fun onAppResumed() {
        val ready = _state.value as? UpdateState.ReadyToInstall
        if (ready != null && ready.needsInstallPermission && appContext.packageManager.canRequestPackageInstalls()) {
            retryInstallIfReady()
            return
        }
        checkQuietlyIfDue()
    }

    /**
     * Quiet background check on app startup or resume (always once on cold start,
     * then at most once every 2 min using ETag 304, silent on network failure).
     */
    fun checkQuietlyIfDue() {
        val currentState = _state.value
        if (!UpdatePromptPolicy.shouldRunQuietCheck(
                state = currentState,
                lastCheckMillis = 0L,
                nowMillis = 1L,
                intervalMs = 0L,
                hasCheckedInCurrentSession = hasCheckedInCurrentSession.get(),
            )
        ) {
            return
        }
        if (!quietCheckInFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val prefs = preferencesRepository.preferences.first()
                val now = System.currentTimeMillis()
                if (!UpdatePromptPolicy.shouldRunQuietCheck(
                        state = _state.value,
                        lastCheckMillis = prefs.lastUpdateCheckMillis,
                        nowMillis = now,
                        intervalMs = AUTO_CHECK_INTERVAL_MS,
                        hasCheckedInCurrentSession = hasCheckedInCurrentSession.get(),
                    )
                ) {
                    return@launch
                }
                checkForUpdatesInternal(silent = true)
            } finally {
                quietCheckInFlight.set(false)
            }
        }
    }

    fun retryFailedDownloadOrCheck() {
        val err = _state.value as? UpdateState.Error
        if (err?.failedUpdate != null) {
            downloadAndInstall(err.failedUpdate)
        } else {
            checkForUpdates()
        }
    }

    /**
     * Explicit user-triggered check from Settings.
     */
    fun checkForUpdates() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _bannerDismissed.value = false
        scope.launch {
            checkForUpdatesInternal(silent = false)
        }
    }

    fun downloadAndInstall(update: AvailableUpdate) {
        val url = update.apkDownloadUrl
        if (url.isNullOrBlank()) {
            openReleasePage(update.htmlUrl)
            return
        }
        if (_state.value is UpdateState.Downloading) return

        scope.launch {
            _state.value = UpdateState.Downloading(update, progress = null)
            try {
                val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
                // Clean old cached APKs to keep storage tidy
                updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

                val safeName = update.apkFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val targetFile = File(updatesDir, safeName)

                downloadFile(url, targetFile) { progress ->
                    _state.value = UpdateState.Downloading(update, progress)
                }

                withContext(Dispatchers.Main) {
                    launchInstallerOrRequestPermission(update, targetFile)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to download update ${update.tagName}", e)
                _state.value = UpdateState.Error(
                    message = "Impossible de télécharger la mise à jour. Vérifie ta connexion Internet.",
                    failedUpdate = update,
                )
            }
        }
    }

    fun retryInstallIfReady() {
        val current = _state.value as? UpdateState.ReadyToInstall ?: return
        if (!current.apkFile.exists()) {
            _state.value = UpdateState.Available(current.update)
            return
        }
        launchInstallerOrRequestPermission(current.update, current.apkFile)
    }

    fun openReleasePage(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }
    }

    private suspend fun checkForUpdatesInternal(silent: Boolean) {
        if (!silent) {
            _state.value = UpdateState.Checking
        }

        try {
            val ifNoneMatch = if (silent) lastUpToDateEtag else null
            val fetchResult = fetchLatestReleaseJson(ifNoneMatch = ifNoneMatch)
            hasCheckedInCurrentSession.set(true)
            preferencesRepository.setLastUpdateCheckMillis(System.currentTimeMillis())

            when (fetchResult) {
                ReleaseFetchResult.NotModified -> {
                    if (!silent) {
                        _state.value = UpdateState.UpToDate
                    }
                }
                is ReleaseFetchResult.Body -> {
                    val parsed = parseLatestRelease(fetchResult.jsonText)
                    if (parsed != null && VersionComparator.isNewerVersion(parsed.tagName, BuildConfig.VERSION_NAME)) {
                        lastUpToDateEtag = null
                        _bannerDismissed.value = false
                        _state.value = UpdateState.Available(parsed)
                    } else {
                        lastUpToDateEtag = fetchResult.etag
                        if (!silent) {
                            _state.value = UpdateState.UpToDate
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed (silent=$silent)", e)
            if (!silent) {
                _state.value = UpdateState.Error(
                    "Vérification impossible pour le moment. Es-tu bien connectée à Internet ?",
                )
            }
        }
    }

    private fun fetchLatestReleaseJson(ifNoneMatch: String?): ReleaseFetchResult {
        val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "PetitMatin-Android/${BuildConfig.VERSION_NAME}")
            if (!ifNoneMatch.isNullOrBlank()) {
                setRequestProperty("If-None-Match", ifNoneMatch)
            }
        }
        try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return ReleaseFetchResult.NotModified
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val etag = conn.getHeaderField("ETag")?.takeIf { it.isNotBlank() }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return ReleaseFetchResult.Body(jsonText = body, etag = etag)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(
        urlString: String,
        targetFile: File,
        onProgress: (Float?) -> Unit,
    ) {
        var currentUrl = urlString
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "PetitMatin-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                currentUrl = next
                redirects++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code")
            }

            try {
                val totalBytes = conn.contentLengthLong
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (totalBytes > 0 && now - lastEmit >= 120L) {
                                lastEmit = now
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(1f)
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun launchInstallerOrRequestPermission(update: AvailableUpdate, apkFile: File) {
        val canInstall = appContext.packageManager.canRequestPackageInstalls()
        if (!canInstall) {
            _state.value = UpdateState.ReadyToInstall(
                update = update,
                apkFile = apkFile,
                needsInstallPermission = true,
            )
            runCatching {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    "package:${appContext.packageName}".toUri(),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(settingsIntent)
            }
            return
        }

        _state.value = UpdateState.ReadyToInstall(
            update = update,
            apkFile = apkFile,
            needsInstallPermission = false,
        )

        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            appContext.startActivity(installIntent)
        }.onFailure { e ->
            Log.w(TAG, "Failed to launch Android package installer", e)
            _state.value = UpdateState.Error(
                message = "Impossible d'ouvrir l'installateur Android.",
                failedUpdate = update,
            )
        }
    }

    internal fun parseLatestRelease(jsonText: String): AvailableUpdate? {
        val obj = JSONObject(jsonText)
        if (obj.optBoolean("draft", false)) return null
        val tagName = obj.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val cleanVersion = tagName.removePrefix("v")
        val releaseNotes = obj.optString("body").trim()
        val htmlUrl = obj.optString("html_url").ifBlank {
            "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
        }

        var apkUrl: String? = null
        var apkName = "petit-matin-$tagName.apk"
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                    apkName = name
                    break
                }
            }
        }

        return AvailableUpdate(
            tagName = tagName,
            versionName = cleanVersion,
            releaseNotes = releaseNotes,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            htmlUrl = htmlUrl,
        )
    }
}
