package com.example.sources

import androidx.compose.runtime.Immutable
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class RemoteConfigPayload(
    val latestVersion: String = BuildConfig.VERSION_NAME,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val noticeTitle: String = "",
    val noticeMessage: String = "",
    val noticeUrl: String = "",
    val featuredShelfTitle: String = "",
    val featuredShelfQuery: String = "",
    val remoteAccentHex: String = "",
    val sourceLabel: String = "",
) {
    val hasUpdate: Boolean
        get() = latestVersionCode > BuildConfig.VERSION_CODE ||
            RemoteConfigClient.compareSemver(latestVersion, BuildConfig.VERSION_NAME) > 0

    val hasNotice: Boolean
        get() = noticeTitle.isNotBlank() || noticeMessage.isNotBlank()
}

/**
 * Fetches Live Remote Config (`remote.json` / `akari-remote.json` / `auris-remote.json`) and GitHub Release metadata
 * from the public repository (`eclipse-lab-dev/AKARI`) without reinstalling
 * the APK. Never downloads or executes code; updates simply direct the user to the permanent Direct
 * APK download link.
 */
class RemoteConfigClient(private val http: OkHttpClient) {

    suspend fun fetch(
        githubRepoInput: String,
        customConfigUrl: String = "",
    ): RemoteConfigPayload? = withContext(Dispatchers.IO) {
        val normalizedRepo = resolvePublicReleaseRepo(githubRepoInput)
        val permanentApkUrl = if (normalizedRepo.isNotBlank()) {
            "https://github.com/$normalizedRepo/releases/latest/download/$PERMANENT_APK_NAME"
        } else {
            DEFAULT_PERMANENT_DOWNLOAD_URL
        }
        val candidateUrls = buildList {
            if (customConfigUrl.isNotBlank()) add(customConfigUrl.trim())
            if (normalizedRepo.isNotBlank()) {
                add("https://github.com/$normalizedRepo/releases/latest/download/akari-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/main/akari-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/master/akari-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/main/auris-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/master/auris-remote.json")
                add("https://github.com/$normalizedRepo/releases/latest/download/remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/main/remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/master/remote.json")
            }
        }

        var configPayload: RemoteConfigPayload? = null
        for (url in candidateUrls) {
            val json = getJson(url)
            if (json != null) {
                val rawDownload = json.optString("downloadUrl").trim()
                    .ifBlank { json.optString("apkUrl").trim() }
                val notesArray = json.optJSONArray("releaseNotes")
                val parsedNotes = if (notesArray != null) {
                    (0 until notesArray.length())
                        .mapNotNull { idx -> notesArray.optString(idx, "").trim().takeIf { it.isNotBlank() } }
                        .joinToString("\n")
                } else {
                    val rawNotes = json.optString("releaseNotes", "").trim()
                    if (rawNotes.startsWith("[") && rawNotes.endsWith("]")) {
                        runCatching { JSONArray(rawNotes) }.getOrNull()?.let { arr ->
                            (0 until arr.length())
                                .mapNotNull { idx -> arr.optString(idx, "").trim().takeIf { it.isNotBlank() } }
                                .joinToString("\n")
                        } ?: rawNotes
                    } else {
                        rawNotes
                    }
                }
                configPayload = RemoteConfigPayload(
                    latestVersion = json.optString("latestVersion", BuildConfig.VERSION_NAME).trim().ifBlank { BuildConfig.VERSION_NAME },
                    latestVersionCode = json.optInt("latestVersionCode", BuildConfig.VERSION_CODE),
                    releaseNotes = parsedNotes,
                    downloadUrl = rawDownload.ifBlank { permanentApkUrl },
                    noticeTitle = json.optString("noticeTitle", "").trim(),
                    noticeMessage = json.optString("noticeMessage", "").trim(),
                    noticeUrl = json.optString("noticeUrl", "").trim(),
                    featuredShelfTitle = json.optString("featuredShelfTitle", "").trim(),
                    featuredShelfQuery = json.optString("featuredShelfQuery", "").trim(),
                    remoteAccentHex = json.optString("remoteAccentHex", "").trim(),
                    sourceLabel = if (normalizedRepo.isNotBlank()) "GitHub · $normalizedRepo" else "Remote Config",
                )
                break
            }
        }

        // Also check GitHub Releases API if repo is known (picks up tagged releases automatically)
        if (normalizedRepo.isNotBlank()) {
            val releaseJson = getJson("https://api.github.com/repos/$normalizedRepo/releases/latest")
            if (releaseJson != null) {
                val tag = releaseJson.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
                val htmlUrl = releaseJson.optString("html_url", "").trim()
                val body = releaseJson.optString("body", "").trim()
                var latestAssetUrl = ""
                var fallbackApkAssetUrl = ""
                val assets = releaseJson.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val url = asset.optString("browser_download_url", "").trim()
                        if (name.equals(PERMANENT_APK_NAME, ignoreCase = true) && url.isNotBlank()) {
                            latestAssetUrl = permanentApkUrl
                            break
                        }
                        if (fallbackApkAssetUrl.isBlank() && name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                            fallbackApkAssetUrl = url
                        }
                    }
                }
                val apkAssetUrl = latestAssetUrl.ifBlank { fallbackApkAssetUrl }
                val bestUrl = apkAssetUrl.ifBlank { htmlUrl }.ifBlank { permanentApkUrl }
                if (tag.isNotBlank()) {
                    val base = configPayload ?: RemoteConfigPayload(sourceLabel = "GitHub · $normalizedRepo")
                    val releaseIsNewer = compareSemver(tag, base.latestVersion) > 0
                    configPayload = if (releaseIsNewer) {
                        base.copy(
                            latestVersion = tag,
                            releaseNotes = body.ifBlank { base.releaseNotes },
                            downloadUrl = bestUrl,
                        )
                    } else {
                        base.copy(downloadUrl = apkAssetUrl.ifBlank { base.downloadUrl }.ifBlank { bestUrl })
                    }
                }
            } else if (configPayload == null) {
                return@withContext RemoteConfigPayload(
                    latestVersion = BuildConfig.VERSION_NAME,
                    latestVersionCode = BuildConfig.VERSION_CODE,
                    downloadUrl = permanentApkUrl,
                    sourceLabel = "GitHub · $normalizedRepo",
                )
            }
        }

        configPayload
    }

    private fun getJson(url: String): JSONObject? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AKARI/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/vnd.github+json, application/json")
            .header("Cache-Control", "no-cache")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty().trim()
            if (body.startsWith("{")) JSONObject(body) else null
        }
    }.getOrNull()

    companion object {
        const val PUBLIC_RELEASE_REPO = "eclipse-lab-dev/AKARI"
        const val PERMANENT_APK_NAME = "AKARI-latest.apk"
        const val DEFAULT_PERMANENT_DOWNLOAD_URL =
            "https://github.com/$PUBLIC_RELEASE_REPO/releases/latest/download/$PERMANENT_APK_NAME"

        private val LEGACY_REPOS = setOf(
            "eclipse-lab-dev/akari-release",
            "eclipse-lab-dev/auris",
        )

        fun resolvePublicReleaseRepo(raw: String): String {
            val candidate = normalizeRepo(raw.ifBlank { BuildConfig.GITHUB_REPO })
            return if (candidate.isBlank() || candidate.lowercase() in LEGACY_REPOS) {
                normalizeRepo(BuildConfig.GITHUB_REPO).ifBlank { PUBLIC_RELEASE_REPO }
            } else if (candidate.equals(PUBLIC_RELEASE_REPO, ignoreCase = true)) {
                PUBLIC_RELEASE_REPO
            } else {
                candidate
            }
        }

        fun normalizeRepo(raw: String): String {
            val clean = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')
            val parts = clean.split('/').filter { it.isNotBlank() }
            return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
        }

        fun compareSemver(a: String, b: String): Int {
            val pa = a.removePrefix("v").removePrefix("V").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            val pb = b.removePrefix("v").removePrefix("V").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            val max = maxOf(pa.size, pb.size)
            for (i in 0 until max) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
