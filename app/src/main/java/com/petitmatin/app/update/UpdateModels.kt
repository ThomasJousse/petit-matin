package com.petitmatin.app.update

import java.io.File

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    companion object {
        private val regex = Regex("""v?(\d+)(?:\.(\d+))?(?:\.(\d+))?""")

        fun parse(raw: String): SemanticVersion? {
            val match = regex.find(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            return SemanticVersion(major, minor, patch)
        }
    }
}

object VersionComparator {
    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remote = SemanticVersion.parse(remoteVersion) ?: return false
        val current = SemanticVersion.parse(currentVersion) ?: return false
        return remote > current
    }
}

data class AvailableUpdate(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val apkFileName: String,
    val htmlUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState
    data class Downloading(val update: AvailableUpdate, val progress: Float?) : UpdateState
    data class ReadyToInstall(
        val update: AvailableUpdate,
        val apkFile: File,
        val needsInstallPermission: Boolean = false,
    ) : UpdateState
    data class Error(
        val message: String,
        val failedUpdate: AvailableUpdate? = null,
    ) : UpdateState
}
