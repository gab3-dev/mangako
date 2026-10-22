package com.gabedev.mangako.updates

import kotlinx.serialization.Serializable

enum class UpdateInterval(val days: Long) {
    DAILY(1), WEEKLY(7), FORTNIGHTLY(14), MONTHLY(30),
}

/** Releases use numeric versions; never compare version strings lexicographically. */
data class AppVersion(val parts: List<Long>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        for (index in 0 until maxOf(parts.size, other.parts.size)) {
            val comparison = parts.getOrElse(index) { 0 }.compareTo(other.parts.getOrElse(index) { 0 })
            if (comparison != 0) return comparison
        }
        return 0
    }

    companion object {
        fun parse(value: String): AppVersion? {
            val normalized = value.removePrefix("v").removeSuffix("-debug")
            if (!normalized.matches(Regex("[0-9]+(?:\\.[0-9]+){1,3}"))) return null
            val parts = normalized.split('.').map { it.toLongOrNull() ?: return null }
            return AppVersion(parts)
        }
    }
}

@Serializable
data class AppRelease(
    val tag: String,
    val name: String,
    val changelog: String,
    val pageUrl: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String? = null,
) {
    fun isNewerThan(installedVersion: String): Boolean {
        val version = AppVersion.parse(tag) ?: return false
        val installed = AppVersion.parse(installedVersion) ?: return false
        return version > installed
    }
}

enum class UpdateError {
    NETWORK, RATE_LIMIT, INVALID_RELEASE, INVALID_APK, INCOMPATIBLE_APK, DOWNLOAD, INSTALL_PERMISSION, INSTALLATION, UNKNOWN,
}

class AppUpdateException(val reason: UpdateError) : Exception(reason.name)

data class AppUpdatePreferences(
    val automaticChecks: Boolean = true,
    val interval: UpdateInterval = UpdateInterval.WEEKLY,
    val lastCheckedAt: Long = 0,
    val latestRelease: AppRelease? = null,
    val dismissedTag: String? = null,
    val pendingRelease: AppRelease? = null,
    val readyTag: String? = null,
    val installerLaunchedTag: String? = null,
    val lastCheckError: UpdateError? = null,
    val lastDownloadError: UpdateError? = null,
)
