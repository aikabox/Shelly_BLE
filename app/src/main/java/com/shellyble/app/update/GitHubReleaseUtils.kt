package com.shellyble.app.update

import java.util.Locale

data class GitHubRepoRef(
    val owner: String,
    val repo: String,
) {
    val canonicalReleasesUrl: String
        get() = "https://github.com/$owner/$repo/releases"

    val latestReleaseApiUrl: String
        get() = "https://api.github.com/repos/$owner/$repo/releases/latest"

    val releasesListApiUrl: String
        get() = "https://api.github.com/repos/$owner/$repo/releases?per_page=5"
}

data class GitHubReleaseInfo(
    val tagName: String,
    val version: String,
    val releaseName: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
)

object GitHubReleaseUtils {

    const val DEFAULT_RELEASES_URL = "https://github.com/aikabox/Shelly_BLE/releases"

    fun parseRepoUrl(rawInput: String): GitHubRepoRef? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .trimStart('/')

        val pathPart = when {
            withoutScheme.startsWith("github.com/", ignoreCase = true) ->
                withoutScheme.substringAfter("/")
            withoutScheme.startsWith("www.github.com/", ignoreCase = true) ->
                withoutScheme.substringAfter("/")
            withoutScheme.startsWith("api.github.com/repos/", ignoreCase = true) ->
                withoutScheme.substringAfter("repos/")
            !withoutScheme.contains(".") && withoutScheme.contains("/") ->
                withoutScheme
            else -> return null
        }

        val segments = pathPart
            .substringBefore("?")
            .substringBefore("#")
            .split("/")
            .filter { it.isNotBlank() }

        if (segments.size < 2) return null
        val owner = segments[0].trim()
        val repo = segments[1].removeSuffix(".git").trim()
        if (owner.isEmpty() || repo.isEmpty()) return null
        val validSegmentRegex = Regex("^[A-Za-z0-9_.-]+$")
        if (!validSegmentRegex.matches(owner) || !validSegmentRegex.matches(repo)) return null

        return GitHubRepoRef(owner = owner, repo = repo)
    }

    fun normalizeRepositoryUrl(rawInput: String): String? {
        val ref = parseRepoUrl(rawInput) ?: return null
        return ref.canonicalReleasesUrl
    }

    fun normalizeVersion(tagOrVersion: String): String =
        tagOrVersion.trim().removePrefix("v").removePrefix("V")

    fun isRemoteNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remoteNorm = normalizeVersion(remoteVersion)
        val currentNorm = normalizeVersion(currentVersion)
        if (remoteNorm.isEmpty() || currentNorm.isEmpty()) return false

        val remoteCore = remoteNorm.substringBefore("-").substringBefore("+")
        val currentCore = currentNorm.substringBefore("-").substringBefore("+")

        val remoteParts = remoteCore.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = currentCore.split(".").mapNotNull { it.toIntOrNull() }
        if (remoteParts.isEmpty() || currentParts.isEmpty()) {
            return remoteNorm != currentNorm
        }

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }

        // Same numeric core (e.g. 1.0.2 vs 1.0.2-rc1): stable release is newer than pre-release
        val remotePre = remoteNorm.contains("-")
        val currentPre = currentNorm.contains("-")
        return !remotePre && currentPre
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.getDefault(), "%.1f MB", mb)
        } else {
            val kb = bytes / 1024.0
            String.format(Locale.getDefault(), "%.0f KB", kb)
        }
    }
}
