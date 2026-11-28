package com.example.ytmusic

import com.example.model.PlayableStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Resolves a playable audio stream URL for a YouTube Music videoId using
 * InnerTube player clients (ANDROID_VR -> IOS -> WEB_REMIX) with range verification.
 */
class YtStreamResolver(private val http: OkHttpClient) {

    private data class ClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientIdHeader: String,
        val userAgent: String,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
    )

    private val clients = listOf(
        ClientSpec(
            clientName = "ANDROID_VR",
            clientVersion = "1.60.19",
            clientIdHeader = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
        ),
        ClientSpec(
            clientName = "IOS",
            clientVersion = "20.10.4",
            clientIdHeader = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "18.3.2.22D82",
        ),
        ClientSpec(
            clientName = "ANDROID_TESTSUITE",
            clientVersion = "1.9",
            clientIdHeader = "30",
            userAgent = "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip",
        ),
    )

    private val cache = mutableMapOf<String, PlayableStream>()

    suspend fun resolve(videoId: String, dataSaver: Boolean = false): PlayableStream? =
        withContext(Dispatchers.IO) {
            val cacheKey = "$videoId:$dataSaver"
            val now = System.currentTimeMillis()
            synchronized(cache) {
                cache[cacheKey]?.takeIf { it.expiresAtMs > now + 60_000L }?.let { return@withContext it }
            }

            for (spec in clients) {
                val candidate = fetchFromClient(videoId, spec, dataSaver) ?: continue
                if (probeRange(candidate.url, spec.userAgent)) {
                    synchronized(cache) { cache[cacheKey] = candidate }
                    return@withContext candidate
                }
            }
            null
        }

    private fun fetchFromClient(videoId: String, spec: ClientSpec, dataSaver: Boolean): PlayableStream? =
        runCatching {
            val clientObj = JSONObject().apply {
                put("clientName", spec.clientName)
                put("clientVersion", spec.clientVersion)
                put("hl", "en")
                put("gl", "US")
                spec.deviceMake?.let { put("deviceMake", it) }
                spec.deviceModel?.let { put("deviceModel", it) }
                spec.osName?.let { put("osName", it) }
                spec.osVersion?.let { put("osVersion", it) }
            }
            val payload = JSONObject().apply {
                put("context", JSONObject().put("client", clientObj))
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            val req = Request.Builder()
                .url("https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false")
                .header("User-Agent", spec.userAgent)
                .header("X-YouTube-Client-Name", spec.clientIdHeader)
                .header("X-YouTube-Client-Version", spec.clientVersion)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string() ?: return null
                val root = JSONObject(raw)
                val status = root.optJSONObject("playabilityStatus")?.optString("status")
                if (status != "OK") return null
                val streamingData = root.optJSONObject("streamingData") ?: return null
                val expiresSec = streamingData.optString("expiresInSeconds").toLongOrNull() ?: 18000L
                val expiresAt = System.currentTimeMillis() + (expiresSec * 1000L)

                val adaptive = streamingData.optJSONArray("adaptiveFormats")
                val audioFormats = mutableListOf<JSONObject>()
                if (adaptive != null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        val mime = f.optString("mimeType")
                        val url = f.optString("url")
                        if (mime.startsWith("audio/") && url.isNotBlank()) {
                            audioFormats.add(f)
                        }
                    }
                }

                if (audioFormats.isNotEmpty()) {
                    val chosen = if (dataSaver) {
                        audioFormats.minByOrNull { it.optInt("bitrate", Int.MAX_VALUE) }
                    } else {
                        // Prefer opus/mp4a highest bitrate
                        audioFormats.maxByOrNull { f ->
                            val br = f.optInt("bitrate", 0)
                            val bonus = if (f.optString("mimeType").contains("opus", true)) 15_000 else 0
                            br + bonus
                        }
                    }
                    if (chosen != null) {
                        return PlayableStream(
                            url = chosen.getString("url"),
                            mimeType = chosen.optString("mimeType").substringBefore(";"),
                            bitrateBps = chosen.optInt("bitrate", 0),
                            sampleRateHz = chosen.optString("audioSampleRate").toIntOrNull() ?: 48000,
                            headers = mapOf("User-Agent" to spec.userAgent),
                            expiresAtMs = expiresAt,
                            isLocal = false,
                        )
                    }
                }

                // Fallback to HLS manifest if provided (common on iOS)
                val hls = streamingData.optString("hlsManifestUrl")
                if (hls.isNotBlank()) {
                    return PlayableStream(
                        url = hls,
                        mimeType = "application/x-mpegURL",
                        headers = mapOf("User-Agent" to spec.userAgent),
                        expiresAtMs = expiresAt,
                        isLocal = false,
                    )
                }
                null
            }
        }.getOrNull()

    private fun probeRange(url: String, userAgent: String): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Range", "bytes=0-1")
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            resp.code in 200..299
        }
    }.getOrDefault(false)

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
