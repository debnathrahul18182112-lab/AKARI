package com.example.player

import com.example.remote.EclipseRemoteManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class SponsorSegment(
    val uuid: String,
    val startMs: Long,
    val endMs: Long,
    val category: String,
)

class SponsorBlockClient {
    private val segmentCache = ConcurrentHashMap<String, List<SponsorSegment>>()

    fun isFeatureEnabled(): Boolean =
        EclipseRemoteManager.isFeatureEnabled("sponsorblock_enabled", true)

    suspend fun fetchSkipSegments(videoId: String): List<SponsorSegment> {
        if (!isFeatureEnabled()) return emptyList()
        val cleanId = videoId.trim()
        if (!YT_VIDEO_ID_REGEX.matches(cleanId)) return emptyList()
        segmentCache[cleanId]?.let { return it }

        val segments = withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val encodedId = URLEncoder.encode(cleanId, "UTF-8")
                val encodedCategories = URLEncoder.encode(CATEGORIES_JSON, "UTF-8")
                val endpoint = "https://sponsor.ajay.app/api/skipSegments?videoID=$encodedId&categories=$encodedCategories"
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "AlyaBeat/3.1 (Android)")
                }
                val status = conn.responseCode
                if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext emptyList<SponsorSegment>()
                }
                if (status !in 200..299) {
                    return@withContext emptyList<SponsorSegment>()
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val pair = obj.optJSONArray("segment") ?: continue
                        if (pair.length() < 2) continue
                        val startSec = pair.optDouble(0, -1.0)
                        val endSec = pair.optDouble(1, -1.0)
                        if (startSec < 0.0 || endSec <= startSec) continue
                        val startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L)
                        val endMs = (endSec * 1000.0).toLong().coerceAtLeast(0L)
                        if (endMs - startMs < 400L) continue
                        val category = obj.optString("category").ifBlank { "music_offtopic" }
                        val uuid = obj.optString("UUID").ifBlank { "${cleanId}_${i}_${startMs}" }
                        add(
                            SponsorSegment(
                                uuid = uuid,
                                startMs = startMs,
                                endMs = endMs,
                                category = category,
                            ),
                        )
                    }
                }.sortedBy { it.startMs }
            } catch (_: Exception) {
                emptyList()
            } finally {
                conn?.disconnect()
            }
        }

        segmentCache[cleanId] = segments
        return segments
    }

    private companion object {
        const val TIMEOUT_MS = 3_000
        const val CATEGORIES_JSON = """["music_offtopic","intro","outro","sponsor"]"""
        val YT_VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    }
}
