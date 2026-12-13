package com.shellyble.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.shellyble.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckStatus {
    data object Idle : UpdateCheckStatus
    data object Checking : UpdateCheckStatus
    data class UpToDate(val latestVersion: String) : UpdateCheckStatus
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckStatus
    data class Downloading(val release: GitHubReleaseInfo, val progressPercent: Int?) : UpdateCheckStatus
    data class Error(val message: String) : UpdateCheckStatus
}

data class AppUpdateState(
    val repositoryUrl: String = GitHubReleaseUtils.DEFAULT_RELEASES_URL,
    val status: UpdateCheckStatus = UpdateCheckStatus.Idle,
    val permissionNotice: Boolean = false,
)

class AppUpdateManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(
        AppUpdateState(
            repositoryUrl = prefs.getString(KEY_REPO_URL, GitHubReleaseUtils.DEFAULT_RELEASES_URL)
                ?.takeIf { it.isNotBlank() }
                ?: GitHubReleaseUtils.DEFAULT_RELEASES_URL,
        ),
    )
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var readyApkFile: File? = null
    private var readyApkVersion: String? = null
    private var pendingInstallAfterPermission: Boolean = false

    fun updateRepositoryUrl(rawUrl: String): Boolean {
        val normalized = GitHubReleaseUtils.normalizeRepositoryUrl(rawUrl)
        if (normalized == null) {
            _state.update {
                it.copy(
                    status = UpdateCheckStatus.Error("URL repository GitHub non valido"),
                    permissionNotice = false,
                )
            }
            return false
        }
        activeJob?.cancel()
        readyApkFile = null
        readyApkVersion = null
        pendingInstallAfterPermission = false
        prefs.edit().putString(KEY_REPO_URL, normalized).apply()
        _state.update {
            AppUpdateState(
                repositoryUrl = normalized,
                status = UpdateCheckStatus.Idle,
                permissionNotice = false,
            )
        }
        return true
    }

    fun resetRepositoryUrl() {
        updateRepositoryUrl(GitHubReleaseUtils.DEFAULT_RELEASES_URL)
    }

    fun checkForUpdates() {
        val repoRef = GitHubReleaseUtils.parseRepoUrl(_state.value.repositoryUrl)
        if (repoRef == null) {
            _state.update {
                it.copy(status = UpdateCheckStatus.Error("URL repository GitHub non valido"))
            }
            return
        }

        activeJob?.cancel()
        _state.update {
            it.copy(
                status = UpdateCheckStatus.Checking,
                permissionNotice = false,
            )
        }

        activeJob = scope.launch {
            val result = runCatching { fetchLatestRelease(repoRef) }
            result.fold(
                onSuccess = { release ->
                    if (release == null) {
                        _state.update {
                            it.copy(
                                status = UpdateCheckStatus.Error("Nessuna release con file .apk trovata"),
                            )
                        }
                        return@fold
                    }

                    if (GitHubReleaseUtils.isRemoteNewer(release.version, BuildConfig.VERSION_NAME)) {
                        _state.update {
                            it.copy(status = UpdateCheckStatus.UpdateAvailable(release))
                        }
                    } else {
                        _state.update {
                            it.copy(status = UpdateCheckStatus.UpToDate(release.version))
                        }
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            status = UpdateCheckStatus.Error(
                                error.message ?: "Errore durante la verifica aggiornamenti",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun downloadAndInstallUpdate() {
        val available = when (val currentStatus = _state.value.status) {
            is UpdateCheckStatus.UpdateAvailable -> currentStatus.release
            else -> return
        }

        val cached = readyApkFile
        if (cached != null && cached.exists() && readyApkVersion == available.version &&
            (available.apkSizeBytes <= 0L || cached.length() == available.apkSizeBytes)
        ) {
            launchInstallerOrRequestPermission(cached, available)
            return
        }

        activeJob?.cancel()
        _state.update {
            it.copy(
                status = UpdateCheckStatus.Downloading(available, progressPercent = 0),
                permissionNotice = false,
            )
        }

        activeJob = scope.launch {
            val downloadResult = runCatching { downloadApkWithRedirects(available) }
            downloadResult.fold(
                onSuccess = { apkFile ->
                    readyApkFile = apkFile
                    readyApkVersion = available.version
                    _state.update {
                        it.copy(status = UpdateCheckStatus.UpdateAvailable(available))
                    }
                    launchInstallerOrRequestPermission(apkFile, available)
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            status = UpdateCheckStatus.Error(
                                error.message ?: "Errore durante il download dell'aggiornamento",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun onAppResumed() {
        val apkFile = readyApkFile
        if (pendingInstallAfterPermission && apkFile != null && apkFile.exists() && canInstallPackages()) {
            pendingInstallAfterPermission = false
            _state.update { it.copy(permissionNotice = false) }
            launchApkInstaller(apkFile)
        }
    }

    fun close() {
        activeJob?.cancel()
        scope.cancel()
    }

    private fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun launchInstallerOrRequestPermission(apkFile: File, release: GitHubReleaseInfo) {
        if (!canInstallPackages() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            pendingInstallAfterPermission = true
            _state.update {
                it.copy(
                    status = UpdateCheckStatus.UpdateAvailable(release),
                    permissionNotice = true,
                )
            }
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return
        }

        pendingInstallAfterPermission = false
        _state.update { it.copy(permissionNotice = false) }
        launchApkInstaller(apkFile)
    }

    private fun launchApkInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(installIntent)
        }.onFailure { error ->
            _state.update {
                it.copy(
                    status = UpdateCheckStatus.Error(
                        error.message ?: "Impossibile avviare l'installer Android",
                    ),
                )
            }
        }
    }

    private fun fetchLatestRelease(repoRef: GitHubRepoRef): GitHubReleaseInfo? {
        val latestResponse = httpGetJson(repoRef.latestReleaseApiUrl)
        if (latestResponse.statusCode == HttpURLConnection.HTTP_OK && latestResponse.body != null) {
            val obj = JSONObject(latestResponse.body)
            parseReleaseObject(obj)?.let { return it }
        }

        if (latestResponse.statusCode == HttpURLConnection.HTTP_FORBIDDEN ||
            latestResponse.statusCode == 429
        ) {
            throw IllegalStateException("Limite richieste GitHub raggiunto, riprova tra poco")
        }

        if (latestResponse.statusCode != HttpURLConnection.HTTP_NOT_FOUND &&
            latestResponse.statusCode != HttpURLConnection.HTTP_OK
        ) {
            throw IllegalStateException("Errore GitHub HTTP ${latestResponse.statusCode}")
        }

        val listResponse = httpGetJson(repoRef.releasesListApiUrl)
        if (listResponse.statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
            throw IllegalStateException("Repository o release pubblica non trovata")
        }
        if (listResponse.statusCode != HttpURLConnection.HTTP_OK || listResponse.body == null) {
            throw IllegalStateException("Errore lettura release (HTTP ${listResponse.statusCode})")
        }

        val array = JSONArray(listResponse.body)
        if (array.length() == 0) {
            throw IllegalStateException("Nessuna release pubblicata nel repository")
        }

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            parseReleaseObject(obj)?.let { return it }
        }
        return null
    }

    private fun parseReleaseObject(obj: JSONObject): GitHubReleaseInfo? {
        if (obj.optBoolean("draft", false)) return null
        val tagName = obj.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        val releaseName = obj.optString("name", tagName).ifBlank { tagName }
        val assets = obj.optJSONArray("assets") ?: return null

        var bestName: String? = null
        var bestUrl: String? = null
        var bestSize = 0L

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue

            val size = asset.optLong("size", 0L)
            if (bestUrl == null || name.contains("ShellyBLE", ignoreCase = true)) {
                bestName = name
                bestUrl = url
                bestSize = size
                if (name.contains("ShellyBLE", ignoreCase = true)) break
            }
        }

        val apkUrl = bestUrl ?: return null
        val apkName = bestName ?: "ShellyBLE.apk"
        return GitHubReleaseInfo(
            tagName = tagName,
            version = GitHubReleaseUtils.normalizeVersion(tagName),
            releaseName = releaseName,
            apkName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = bestSize,
        )
    }

    private data class HttpResponse(val statusCode: Int, val body: String?)

    private fun httpGetJson(urlString: String): HttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "ShellyBLE-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }
            HttpResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadApkWithRedirects(release: GitHubReleaseInfo): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }

        val safeName = release.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val tempFile = File(updatesDir, "$safeName.part")
        val finalFile = File(updatesDir, safeName)

        var currentUrl = release.apkDownloadUrl
        var connection: HttpURLConnection? = null

        try {
            for (hop in 0 until 6) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "ShellyBLE-Android/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "application/octet-stream")
                }
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                    code == HttpURLConnection.HTTP_MOVED_TEMP ||
                    code == HttpURLConnection.HTTP_SEE_OTHER ||
                    code == 307 ||
                    code == 308
                ) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirect download non valido")
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                connection = conn
                break
            }

            val activeConn = connection ?: throw IllegalStateException("Troppi redirect durante il download")
            val code = activeConn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download fallito (HTTP $code)")
            }

            val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloadedBytes = 0L
            var lastReportedPct = -1

            activeConn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val pct = if (totalBytes > 0L) {
                            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        if (pct != null && pct != lastReportedPct && (pct - lastReportedPct >= 3 || pct == 100)) {
                            lastReportedPct = pct
                            _state.update {
                                it.copy(status = UpdateCheckStatus.Downloading(release, pct))
                            }
                        } else if (pct == null && lastReportedPct == -1) {
                            lastReportedPct = 0
                            _state.update {
                                it.copy(status = UpdateCheckStatus.Downloading(release, null))
                            }
                        }
                    }
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            return finalFile
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val PREFS_NAME = "shelly_ble_prefs"
        const val KEY_REPO_URL = "update_repo_url"
    }
}
