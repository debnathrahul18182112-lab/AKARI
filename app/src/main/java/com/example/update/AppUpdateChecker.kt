package com.example.update

import androidx.compose.runtime.Immutable
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class ReleaseUpdateInfo(
    val latestVersion: String,
    val latestVersionCode: Int,
    val releaseNotes: String,
    val apkUrl: String,
)

/**
 * Instant 0-second update checker against the public eclipse-lab-dev/AKARI repository.
 *
 * Fetch order:
 * 1. GitHub Contents API (`remote.json`) with raw media type & no-cache headers (0-second updates)
 * 2. Raw GitHub URL (`main/remote.json?_t=<timestamp>`) cache-busted fallback
 * 3. GitHub Releases Latest API (`releases/latest`) fallback parsing `tag_name`, `body`, and `.apk` assets
 */
object AppUpdateChecker {
    private const val PUBLIC_RELEASE_REPO = "eclipse-lab-dev/AKARI"
    const val PERMANENT_APK_URL =
        "https://github.com/$PUBLIC_RELEASE_REPO/releases/latest/download/AKARI-latest.apk"

    private const val PRIMARY_CONTENTS_API_URL =
        "https://api.github.com/repos/$PUBLIC_RELEASE_REPO/contents/remote.json"
    private const val FALLBACK_RAW_REMOTE_JSON_BASE =
        "https://raw.githubusercontent.com/$PUBLIC_RELEASE_REPO/main/remote.json"
    private const val FALLBACK_RELEASES_API_URL =
        "https://api.github.com/repos/$PUBLIC_RELEASE_REPO/releases/latest"

    private const val USER_AGENT = "AKARI-Android"
    private const val TIMEOUT_MS = 8000

    suspend fun fetchLatestRelease(customOverrideUrl: String = ""): ReleaseUpdateInfo? =
        withContext(Dispatchers.IO) {
            val override = customOverrideUrl.trim()
            if (override.startsWith("https://", ignoreCase = true) &&
                !override.substringBefore('?').endsWith(".apk", ignoreCase = true)
            ) {
                val overrideJson = httpGetString(
                    urlString = override,
                    headers = mapOf(
                        "Accept" to "application/vnd.github.raw+json",
                        "Cache-Control" to "no-cache",
                        "User-Agent" to USER_AGENT,
                    ),
                )
                parseRemoteJson(overrideJson)?.let { return@withContext it }
            }

            // 1. Primary: GitHub Contents API (instant cache-free updates)
            val primaryJson = httpGetString(
                urlString = PRIMARY_CONTENTS_API_URL,
                headers = mapOf(
                    "Accept" to "application/vnd.github.raw+json",
                    "Cache-Control" to "no-cache",
                    "User-Agent" to USER_AGENT,
                ),
            )
            parseRemoteJson(primaryJson)?.let { return@withContext it }

            // 2. Fallback 1: Raw GitHub remote.json with cache-buster
            val rawUrl = "$FALLBACK_RAW_REMOTE_JSON_BASE?_t=${System.currentTimeMillis()}"
            val rawJson = httpGetString(
                urlString = rawUrl,
                headers = mapOf(
                    "Cache-Control" to "no-cache",
                    "User-Agent" to USER_AGENT,
                ),
            )
            parseRemoteJson(rawJson)?.let { return@withContext it }

            // 3. Fallback 2: GitHub Releases Latest API
            val releaseJson = httpGetString(
                urlString = FALLBACK_RELEASES_API_URL,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "Cache-Control" to "no-cache",
                    "User-Agent" to USER_AGENT,
                ),
            )
            parseReleasesApiJson(releaseJson)
        }

    fun isUpdateAvailable(info: ReleaseUpdateInfo): Boolean =
        info.latestVersionCode > BuildConfig.VERSION_CODE ||
            compareSemver(info.latestVersion, BuildConfig.VERSION_NAME) > 0

    internal fun parseRemoteJson(raw: String?): ReleaseUpdateInfo? {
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

    internal fun parseReleasesApiJson(raw: String?): ReleaseUpdateInfo? {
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
                    } else if (firstApk.isBlank() && name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        firstApk = url
                    }
                }
            }

            val isNewer = compareSemver(tag, BuildConfig.VERSION_NAME) > 0
            ReleaseUpdateInfo(
                latestVersion = tag,
                latestVersionCode = if (isNewer) BuildConfig.VERSION_CODE + 1 else BuildConfig.VERSION_CODE,
                releaseNotes = body,
                apkUrl = firstApk.ifBlank { latestApk }.ifBlank { PERMANENT_APK_URL },
            )
        }.getOrNull()
    }

    internal fun parseReleaseNotes(obj: JSONObject): String {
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
        return raw.replace("\\n", "\n")
    }

    internal fun compareSemver(a: String, b: String): Int {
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

    internal fun openConnectionFollowingRedirects(
        initialUrl: String,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = TIMEOUT_MS,
        readTimeoutMs: Int = if (headers.isEmpty()) 25_000 else TIMEOUT_MS,
    ): Pair<HttpURLConnection, Int> {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < 10) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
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
}
