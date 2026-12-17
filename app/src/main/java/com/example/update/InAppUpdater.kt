package com.example.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.remote.EclipseRemoteManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class ReleaseUpdateInfo(
    val latestVersion: String,
    val latestVersionCode: Int,
    val releaseNotes: String,
    val apkUrl: String,
)

enum class UpdateDownloadPhase {
    IDLE,
    CHECKING,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    PERMISSION_REQUIRED,
    ERROR,
}

@Immutable
data class InAppUpdateState(
    val phase: UpdateDownloadPhase = UpdateDownloadPhase.IDLE,
    val availableUpdate: ReleaseUpdateInfo? = null,
    val dialogVisible: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progressFraction: Float = 0f,
    val downloadedApkPath: String? = null,
)

object InAppUpdater {
    private const val PUBLIC_RELEASE_REPO = "eclipse-lab-dev/AKARI"
    private const val PERMANENT_APK_URL =
        "https://github.com/$PUBLIC_RELEASE_REPO/releases/latest/download/AKARI-latest.apk"

    private const val PRIMARY_REMOTE_JSON_API_URL =
        "https://api.github.com/repos/$PUBLIC_RELEASE_REPO/contents/remote.json"
    private const val FALLBACK_RAW_REMOTE_JSON_BASE =
        "https://raw.githubusercontent.com/$PUBLIC_RELEASE_REPO/main/remote.json"
    private const val FALLBACK_RELEASES_API_URL =
        "https://api.github.com/repos/$PUBLIC_RELEASE_REPO/releases/latest"

    private const val USER_AGENT = "EclipseCore-Android"
    private const val TIMEOUT_MS = 8000
    private const val MIN_CHECK_INTERVAL_MS = 15_000L
    private const val PREFS_NAME = "akari_updater_prefs"
    private const val KEY_LAST_CHECK_MS = "last_update_check_ms"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isChecking = AtomicBoolean(false)
    private val lastCheckAttemptMs = AtomicLong(0L)

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var dismissedVersionCode: Int = -1

    private val _state = MutableStateFlow(InAppUpdateState())
    val state: StateFlow<InAppUpdateState> = _state.asStateFlow()

    fun checkForUpdates(
        context: Context,
        force: Boolean = false,
        manual: Boolean = false,
    ) {
        val appContext = context.applicationContext

        if (!EclipseRemoteManager.isFeatureEnabled("in_app_updater_enabled", true)) {
            if (manual) {
                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.IDLE,
                    statusMessage = "In-app updates are currently paused remotely.",
                    errorMessage = null,
                )
            }
            return
        }

        val now = System.currentTimeMillis()
        if (!force && !manual && (now - lastCheckAttemptMs.get() < MIN_CHECK_INTERVAL_MS)) {
            return
        }
        if (!isChecking.compareAndSet(false, true)) return
        lastCheckAttemptMs.set(now)
        runCatching {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_CHECK_MS, now)
                .apply()
        }

        val currentPhase = _state.value.phase
        if (currentPhase == UpdateDownloadPhase.DOWNLOADING || currentPhase == UpdateDownloadPhase.VERIFYING) {
            isChecking.set(false)
            return
        }

        if (manual) {
            _state.value = _state.value.copy(
                phase = UpdateDownloadPhase.CHECKING,
                statusMessage = "Checking for updates…",
                errorMessage = null,
            )
        }

        scope.launch {
            try {
                val releaseInfo = fetchReleaseMetadata()
                if (releaseInfo == null) {
                    if (manual) {
                        _state.value = _state.value.copy(
                            phase = UpdateDownloadPhase.ERROR,
                            statusMessage = "Could not check for updates. Please check your connection.",
                            errorMessage = "Unable to reach GitHub release metadata.",
                        )
                    }
                    return@launch
                }

                val hasNewerVersion = releaseInfo.latestVersionCode > BuildConfig.VERSION_CODE ||
                    compareSemver(releaseInfo.latestVersion, BuildConfig.VERSION_NAME) > 0
                if (hasNewerVersion) {
                    val shouldShowDialog = manual || dismissedVersionCode != releaseInfo.latestVersionCode
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.AVAILABLE,
                        availableUpdate = releaseInfo,
                        dialogVisible = shouldShowDialog,
                        statusMessage = "Update available: v${releaseInfo.latestVersion}",
                        errorMessage = null,
                    )
                } else {
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.UP_TO_DATE,
                        availableUpdate = null,
                        dialogVisible = false,
                        statusMessage = "Up to date (v${BuildConfig.VERSION_NAME})",
                        errorMessage = null,
                    )
                }
            } finally {
                isChecking.set(false)
            }
        }
    }

    fun openUpdateSheet() {
        val current = _state.value
        if (current.availableUpdate != null) {
            _state.value = current.copy(dialogVisible = true)
        }
    }

    fun dismissDialog() {
        val current = _state.value
        if (current.phase == UpdateDownloadPhase.DOWNLOADING || current.phase == UpdateDownloadPhase.VERIFYING) {
            _state.value = current.copy(dialogVisible = false)
            return
        }
        current.availableUpdate?.let {
            dismissedVersionCode = it.latestVersionCode
        }
        _state.value = current.copy(dialogVisible = false)
    }

    fun startDownloadAndInstall(context: Context) {
        val appContext = context.applicationContext
        val current = _state.value
        val update = current.availableUpdate ?: return

        if (current.phase == UpdateDownloadPhase.DOWNLOADING || current.phase == UpdateDownloadPhase.VERIFYING) {
            return
        }

        val existingPath = current.downloadedApkPath
        if (current.phase == UpdateDownloadPhase.READY_TO_INSTALL || current.phase == UpdateDownloadPhase.PERMISSION_REQUIRED) {
            if (!existingPath.isNullOrBlank()) {
                val existingFile = File(existingPath)
                if (existingFile.exists() && existingFile.length() > 0L) {
                    scope.launch {
                        val validSig = verifyApkSignatureMatches(appContext, existingFile)
                        if (validSig) {
                            launchApkInstaller(appContext, existingFile)
                        } else {
                            runCatching { existingFile.delete() }
                            _state.value = _state.value.copy(
                                phase = UpdateDownloadPhase.ERROR,
                                downloadedApkPath = null,
                                errorMessage = "Security check failed: the downloaded APK signature does not match your installed Alya Beat app. Installation aborted.",
                                statusMessage = "Signature verification failed.",
                            )
                        }
                    }
                    return
                }
            }
        }

        val remoteApkOverride = EclipseRemoteManager.getVar("akari_update_url", "").trim()
        val downloadUrl = when {
            remoteApkOverride.startsWith("https://", ignoreCase = true) &&
                remoteApkOverride.substringBefore('?').endsWith(".apk", ignoreCase = true) -> remoteApkOverride
            update.apkUrl.startsWith("https://", ignoreCase = true) -> update.apkUrl
            else -> PERMANENT_APK_URL
        }

        downloadJob?.cancel()
        downloadJob = scope.launch {
            val downloadsDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (downloadsDir == null) {
                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.ERROR,
                    errorMessage = "App download storage is unavailable on this device.",
                    statusMessage = "Download failed.",
                )
                return@launch
            }
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            val targetApk = File(downloadsDir, "AKARI-latest.apk")
            val tempApk = File(downloadsDir, "AKARI-latest.apk.part")
            runCatching { if (tempApk.exists()) tempApk.delete() }

            _state.value = _state.value.copy(
                phase = UpdateDownloadPhase.DOWNLOADING,
                dialogVisible = true,
                downloadedBytes = 0L,
                totalBytes = 0L,
                progressFraction = 0f,
                downloadedApkPath = null,
                errorMessage = null,
                statusMessage = "Connecting to server…",
            )

            var connection: HttpURLConnection? = null
            try {
                val (openedConn, statusCode) = openConnectionFollowingRedirects(downloadUrl)
                connection = openedConn
                if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.ERROR,
                        errorMessage = "Update APK not found on server (HTTP 404). Please try again later.",
                        statusMessage = "Download failed (HTTP 404).",
                    )
                    return@launch
                }
                if (statusCode != HttpURLConnection.HTTP_OK) {
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.ERROR,
                        errorMessage = "Download failed (HTTP $statusCode). Please try again later.",
                        statusMessage = "Download failed (HTTP $statusCode).",
                    )
                    return@launch
                }

                val total = openedConn.contentLengthLong.coerceAtLeast(0L)
                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastUiUpdateMs = 0L

                BufferedInputStream(openedConn.inputStream).use { input ->
                    FileOutputStream(tempApk).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdateMs >= 80L) {
                                lastUiUpdateMs = now
                                val fraction = if (total > 0L) {
                                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                _state.value = _state.value.copy(
                                    phase = UpdateDownloadPhase.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    progressFraction = fraction,
                                    statusMessage = "Downloading update…",
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (!tempApk.exists() || tempApk.length() <= 0L) {
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.ERROR,
                        errorMessage = "Downloaded APK file is empty. Please try again.",
                        statusMessage = "Download failed.",
                    )
                    return@launch
                }

                if (targetApk.exists()) targetApk.delete()
                if (!tempApk.renameTo(targetApk)) {
                    tempApk.copyTo(targetApk, overwrite = true)
                    tempApk.delete()
                }

                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.VERIFYING,
                    downloadedBytes = downloaded,
                    totalBytes = if (total > 0L) total else downloaded,
                    progressFraction = 1f,
                    statusMessage = "Verifying APK signing certificate…",
                    errorMessage = null,
                )

                val signatureMatches = verifyApkSignatureMatches(appContext, targetApk)
                if (!signatureMatches) {
                    runCatching { targetApk.delete() }
                    _state.value = _state.value.copy(
                        phase = UpdateDownloadPhase.ERROR,
                        downloadedApkPath = null,
                        errorMessage = "Security check failed: the downloaded APK signature does not match your installed Alya Beat app. Installation aborted.",
                        statusMessage = "Signature verification failed.",
                    )
                    return@launch
                }

                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.READY_TO_INSTALL,
                    downloadedApkPath = targetApk.absolutePath,
                    statusMessage = "Verified. Opening package installer…",
                    errorMessage = null,
                )

                launchApkInstaller(appContext, targetApk)
            } catch (e: Exception) {
                runCatching { if (tempApk.exists()) tempApk.delete() }
                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.ERROR,
                    errorMessage = "Download failed: ${e.message ?: "Network error"}",
                    statusMessage = "Download failed.",
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    private suspend fun launchApkInstaller(context: Context, apkFile: File) = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            _state.value = _state.value.copy(
                phase = UpdateDownloadPhase.PERMISSION_REQUIRED,
                downloadedApkPath = apkFile.absolutePath,
                statusMessage = "Allow Alya Beat to install updates in Settings, then tap Install Now.",
                errorMessage = null,
            )
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }.onFailure {
                _state.value = _state.value.copy(
                    phase = UpdateDownloadPhase.ERROR,
                    errorMessage = "Please enable \"Install unknown apps\" for Alya Beat in Android Settings.",
                )
            }
            return@withContext
        }

        runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }.onFailure { e ->
            _state.value = _state.value.copy(
                phase = UpdateDownloadPhase.ERROR,
                errorMessage = "Could not launch installer: ${e.message ?: "Unknown error"}",
                statusMessage = "Installer unavailable.",
            )
        }
    }

    private suspend fun fetchReleaseMetadata(): ReleaseUpdateInfo? = withContext(Dispatchers.IO) {
        val customUrl = EclipseRemoteManager.getVar("akari_update_url", "").trim()
        if (customUrl.startsWith("https://", ignoreCase = true) &&
            !customUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
        ) {
            val customJson = httpGetString(
                urlString = customUrl,
                headers = mapOf(
                    "Accept" to "application/vnd.github.raw+json",
                    "Cache-Control" to "no-cache",
                    "User-Agent" to USER_AGENT,
                ),
            )
            parseRemoteMetadata(customJson)?.let { return@withContext it }
        }

        // 1. Primary (0-second live GitHub Contents API)
        val primaryJson = httpGetString(
            urlString = PRIMARY_REMOTE_JSON_API_URL,
            headers = mapOf(
                "Accept" to "application/vnd.github.raw+json",
                "Cache-Control" to "no-cache",
                "User-Agent" to USER_AGENT,
            ),
        )
        parseRemoteMetadata(primaryJson)?.let { return@withContext it }

        // 2. Fallback 1 (Raw GitHub URL with cache buster)
        val rawUrl = "$FALLBACK_RAW_REMOTE_JSON_BASE?t=${System.currentTimeMillis()}"
        val rawJson = httpGetString(
            urlString = rawUrl,
            headers = mapOf(
                "Cache-Control" to "no-cache",
                "User-Agent" to USER_AGENT,
            ),
        )
        parseRemoteMetadata(rawJson)?.let { return@withContext it }

        // 3. Fallback 2 (GitHub Releases API)
        val releaseJson = httpGetString(
            urlString = FALLBACK_RELEASES_API_URL,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "Cache-Control" to "no-cache",
                "User-Agent" to USER_AGENT,
            ),
        )
        parseReleasesApiMetadata(releaseJson)
    }

    private fun parseRemoteMetadata(raw: String?): ReleaseUpdateInfo? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val versionName = obj.optString("latestVersion", "")
                .ifBlank { obj.optString("versionName", "") }
                .trim()
            val versionCode = obj.optInt("latestVersionCode", obj.optInt("versionCode", 0))
            if (versionName.isBlank() && versionCode <= 0) return null

            val resolvedCode = if (versionCode > 0) {
                versionCode
            } else if (compareSemver(versionName, BuildConfig.VERSION_NAME) > 0) {
                BuildConfig.VERSION_CODE + 1
            } else {
                BuildConfig.VERSION_CODE
            }

            val apkUrl = obj.optString("apkUrl", "")
                .ifBlank { obj.optString("downloadUrl", "") }
                .trim()
                .ifBlank { PERMANENT_APK_URL }
            val notes = parseReleaseNotes(obj)

            ReleaseUpdateInfo(
                latestVersion = versionName.ifBlank { BuildConfig.VERSION_NAME },
                latestVersionCode = resolvedCode,
                releaseNotes = notes,
                apkUrl = apkUrl,
            )
        }.getOrNull()
    }

    private fun parseReleaseNotes(obj: JSONObject): String {
        val notesArray = obj.optJSONArray("releaseNotes")
        if (notesArray != null) {
            return (0 until notesArray.length())
                .mapNotNull { idx -> notesArray.optString(idx, "").trim().takeIf { it.isNotBlank() } }
                .joinToString("\n")
        }
        val raw = obj.optString("releaseNotes", "").trim()
        if (raw.startsWith("[") && raw.endsWith("]")) {
            val parsedArray = runCatching { JSONArray(raw) }.getOrNull()
            if (parsedArray != null) {
                return (0 until parsedArray.length())
                    .mapNotNull { idx -> parsedArray.optString(idx, "").trim().takeIf { it.isNotBlank() } }
                    .joinToString("\n")
            }
        }
        return raw
    }

    private fun parseReleasesApiMetadata(raw: String?): ReleaseUpdateInfo? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val tag = obj.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
            if (tag.isBlank()) return null
            val body = obj.optString("body", "").trim()
            var latestApk = ""
            var firstApk = ""
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "").trim()
                    if (name.equals("AKARI-latest.apk", ignoreCase = true) && url.isNotBlank()) {
                        latestApk = url
                        break
                    }
                    if (firstApk.isBlank() && name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        firstApk = url
                    }
                }
            }
            val isNewer = compareSemver(tag, BuildConfig.VERSION_NAME) > 0
            ReleaseUpdateInfo(
                latestVersion = tag,
                latestVersionCode = if (isNewer) BuildConfig.VERSION_CODE + 1 else BuildConfig.VERSION_CODE,
                releaseNotes = body,
                apkUrl = latestApk.ifBlank { firstApk }.ifBlank { PERMANENT_APK_URL },
            )
        }.getOrNull()
    }

    private fun httpGetString(urlString: String, headers: Map<String, String>): String? {
        var connection: HttpURLConnection? = null
        return try {
            val (conn, code) = openConnectionFollowingRedirects(urlString, headers)
            connection = conn
            if (code == HttpURLConnection.HTTP_OK) {
                BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(
        initialUrl: String,
        headers: Map<String, String> = emptyMap(),
    ): Pair<HttpURLConnection, Int> {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 8) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = if (headers.isEmpty()) 20_000 else TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location").orEmpty().trim()
                conn.disconnect()
                if (location.isBlank()) {
                    throw IllegalStateException("Redirect location missing (HTTP $code)")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn to code
        }
        throw IllegalStateException("Too many redirects while fetching update.")
    }

    private fun verifyApkSignatureMatches(context: Context, apkFile: File): Boolean {
        return runCatching {
            val pm = context.packageManager
            val installedHashes = getInstalledSigningHashes(pm, context.packageName)
            val archiveHashes = getArchiveSigningHashes(pm, apkFile.absolutePath)
            installedHashes.isNotEmpty() &&
                archiveHashes.isNotEmpty() &&
                installedHashes.any { it in archiveHashes }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun getInstalledSigningHashes(pm: PackageManager, packageName: String): Set<String> {
        val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } else {
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }
        return extractSignatureHashes(info)
    }

    @Suppress("DEPRECATION")
    private fun getArchiveSigningHashes(pm: PackageManager, apkPath: String): Set<String> {
        val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkPath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } else {
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        } ?: return emptySet()
        return extractSignatureHashes(info)
    }

    @Suppress("DEPRECATION")
    private fun extractSignatureHashes(info: PackageInfo): Set<String> {
        val signatures: Array<out Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            val certs = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            certs ?: emptyArray()
        } else {
            info.signatures ?: emptyArray()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { sig ->
            sig?.toByteArray()?.let { bytes ->
                digest.digest(bytes).joinToString(":") { "%02X".format(it) }
            }
        }.toSet()
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = a.removePrefix("v").removePrefix("V").split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").removePrefix("V").split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val max = maxOf(pa.size, pb.size)
        for (i in 0 until max) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
