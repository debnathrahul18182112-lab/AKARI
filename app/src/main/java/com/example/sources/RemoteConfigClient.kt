package com.example.sources

import androidx.compose.runtime.Immutable
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
 * Fetches Live Remote Config (`auris-remote.json`) and GitHub Release metadata
 * without reinstalling the APK. Never downloads or executes code; updates simply
 * direct the user to their GitHub download page.
 */
class RemoteConfigClient(private val http: OkHttpClient) {

    suspend fun fetch(
        githubRepoInput: String,
        customConfigUrl: String = "",
    ): RemoteConfigPayload? = withContext(Dispatchers.IO) {
        val normalizedRepo = normalizeRepo(githubRepoInput.ifBlank { BuildConfig.GITHUB_REPO })
        val candidateUrls = buildList {
            if (customConfigUrl.isNotBlank()) add(customConfigUrl.trim())
            if (normalizedRepo.isNotBlank()) {
                add("https://raw.githubusercontent.com/$normalizedRepo/main/akari-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/master/akari-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/main/auris-remote.json")
                add("https://raw.githubusercontent.com/$normalizedRepo/master/auris-remote.json")
            }
        }

        var configPayload: RemoteConfigPayload? = null
        for (url in candidateUrls) {
            val json = getJson(url)
            if (json != null) {
                val repoActionsUrl = if (normalizedRepo.isNotBlank()) {
                    "https://github.com/$normalizedRepo/actions"
                } else ""
                val rawDownload = json.optString("downloadUrl").trim()
                configPayload = RemoteConfigPayload(
                    latestVersion = json.optString("latestVersion", BuildConfig.VERSION_NAME).trim().ifBlank { BuildConfig.VERSION_NAME },
                    latestVersionCode = json.optInt("latestVersionCode", BuildConfig.VERSION_CODE),
                    releaseNotes = json.optString("releaseNotes", "").trim(),
                    downloadUrl = rawDownload.ifBlank { repoActionsUrl },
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
                var apkAssetUrl = ""
                val assets = releaseJson.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkAssetUrl = asset.optString("browser_download_url", "").trim()
                            break
                        }
                    }
                }
                val bestUrl = apkAssetUrl.ifBlank { htmlUrl }.ifBlank { "https://github.com/$normalizedRepo/actions" }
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
                        base.copy(downloadUrl = base.downloadUrl.ifBlank { bestUrl })
                    }
                }
            } else if (configPayload == null) {
                // Repo reachable check fallback so user always gets a valid link to Actions
                return@withContext RemoteConfigPayload(
                    latestVersion = BuildConfig.VERSION_NAME,
                    latestVersionCode = BuildConfig.VERSION_CODE,
                    downloadUrl = "https://github.com/$normalizedRepo/actions",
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
