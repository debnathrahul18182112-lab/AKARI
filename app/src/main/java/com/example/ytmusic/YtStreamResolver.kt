package com.example.ytmusic

import android.util.Log
import com.example.model.PlayableStream
import com.example.model.StreamManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Resolves playable audio streams for YouTube Music videoIds.
 *
 * Uses YouTube's guest InnerTube clients in measured working order:
 *   VISIONOS (101) -> IOS (5) -> ANDROID_VR (28)
 *
 * Each app gets its own guest visitorData via `/visitor_id`, and every candidate
 * adaptive stream is verified at BOTH ends in parallel (`Range: bytes=0-` reading 2 bytes
 * AND `Range: bytes=<len-2>-<len-1>`) so streams that fail with HTTP 403 past byte 1
 * are rejected before reaching ExoPlayer.
 *
 * If all adaptive audio formats are refused for a track, falls back cleanly to a verified
 * HLS manifest (`hlsManifestUrl`) or progressive muxed format from the same responses.
 */
class YtStreamResolver(
    private val http: OkHttpClient,
    private val region: () -> String = {
        Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "US"
    },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class AppClient(
        val name: String,
        val id: Int,
        val version: String,
        val userAgent: String,
        val device: Map<String, Any>,
    )

    private data class FallbackCandidate(
        val app: AppClient,
        val hlsUrl: String?,
        val muxedFormats: List<JSONObject>,
        val expiresAtMs: Long,
    )

    private val probeClient: OkHttpClient = http.newBuilder()
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val visitors = ConcurrentHashMap<String, Pair<String, Long>>()
    private val resolved = ConcurrentHashMap<String, PlayableStream>()
    private val servedVia = ConcurrentHashMap<String, String>()
    private val refused = ConcurrentHashMap<String, Pair<Set<String>, Long>>()

    @Volatile
    private var lastServed: String? = null

    suspend fun resolve(videoId: String, dataSaver: Boolean = false): PlayableStream? =
        withContext(Dispatchers.IO) {
            val cacheKey = "$videoId|$dataSaver"
            resolved[cacheKey]
                ?.takeIf { it.expiresAtMs - now() > EXPIRY_MARGIN_MS }
                ?.let { return@withContext it }

            val order = APPS.sortedBy { if (it.name == lastServed) 0 else 1 }
            val fallbacks = mutableListOf<FallbackCandidate>()
            val failedKeys = refused[videoId]
                ?.takeIf { now() - it.second < REFUSED_MS }
                ?.first
                .orEmpty()

            for (app in order) {
                val root = fetchPlayerJson(app, videoId) ?: continue
                val playability = root.optJSONObject("playabilityStatus")
                val status = playability?.optString("status")
                if (status != "OK") {
                    if (status == "ERROR") return@withContext null
                    continue
                }
                val returnedId = root.optJSONObject("videoDetails")?.optString("videoId")
                if (!returnedId.isNullOrBlank() && returnedId != videoId) continue

                val streamingData = root.optJSONObject("streamingData") ?: continue
                val defaultExpiresAt = now() + ((streamingData.optString("expiresInSeconds").toLongOrNull() ?: 18_000L) * 1000L)

                val adaptive = extractAudioFormats(streamingData.optJSONArray("adaptiveFormats"))
                val ranked = rankAudioFormats(adaptive, dataSaver)

                for (format in ranked.filterNot { "${app.name}:${it.optLong("itag")}" in failedKeys }.take(3)) {
                    val url = format.optString("url")
                    if (url.isBlank()) continue
                    val length = format.optString("contentLength").toLongOrNull()
                        ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                        ?: url.queryLong("clen")

                    if (serves(url, app.userAgent, length)) {
                        val stream = buildAudioStream(
                            videoId = videoId,
                            app = app,
                            format = format,
                            length = length,
                            fallbackExpiresAt = defaultExpiresAt,
                        )
                        lastServed = app.name
                        resolved[cacheKey] = stream
                        servedVia[cacheKey] = "${app.name}:${format.optLong("itag")}"
                        return@withContext stream
                    }
                }

                // Remember HLS / progressive fallbacks from this same response so we don't refetch
                val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }
                val muxed = extractMuxedFormats(streamingData.optJSONArray("formats"))
                if (hlsUrl != null || muxed.isNotEmpty()) {
                    fallbacks.add(FallbackCandidate(app, hlsUrl, muxed, defaultExpiresAt))
                }
            }

            // Secondary pass 1: verified HLS manifest (e.g., VISIONOS / IOS)
            for (fb in fallbacks) {
                val hlsUrl = fb.hlsUrl ?: continue
                val tag = "${fb.app.name}:hls"
                if (tag in failedKeys) continue
                if (probeHls(hlsUrl, fb.app.userAgent)) {
                    val expiresAt = hlsUrl.queryLong("expire")?.times(1000L) ?: fb.expiresAtMs
                    val stream = PlayableStream(
                        url = hlsUrl,
                        mimeType = "application/x-mpegURL",
                        codec = "HLS",
                        headers = mapOf("User-Agent" to fb.app.userAgent),
                        expiresAtMs = expiresAt,
                        isLocal = false,
                        manifest = StreamManifest.HLS,
                        cacheKey = "ytm:$videoId:hls",
                    )
                    lastServed = fb.app.name
                    resolved[cacheKey] = stream
                    servedVia[cacheKey] = tag
                    return@withContext stream
                }
            }

            // Secondary pass 2: verified progressive muxed stream (audio+video fallback, e.g. itag 18)
            for (fb in fallbacks) {
                for (format in fb.muxedFormats.take(2)) {
                    val itag = format.optLong("itag")
                    val tag = "${fb.app.name}:$itag"
                    if (tag in failedKeys) continue
                    val url = format.optString("url")
                    if (url.isBlank()) continue
                    val length = format.optString("contentLength").toLongOrNull()
                        ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                        ?: url.queryLong("clen")
                    if (serves(url, fb.app.userAgent, length)) {
                        val stream = buildAudioStream(
                            videoId = videoId,
                            app = fb.app,
                            format = format,
                            length = length,
                            fallbackExpiresAt = fb.expiresAtMs,
                        )
                        lastServed = fb.app.name
                        resolved[cacheKey] = stream
                        servedVia[cacheKey] = tag
                        return@withContext stream
                    }
                }
            }

            Log.w(TAG, "No playable stream resolved for videoId=$videoId")
            null
        }

    /**
     * Marks the previously served app+itag for [videoId] as refused for 10 minutes
     * and evicts cached entries so the next resolve() chooses a different format or client.
     */
    fun forget(videoId: String) {
        val failed = servedVia.filterKeys { it.startsWith("$videoId|") }.values.toSet()
        if (failed.isNotEmpty()) {
            val earlier = refused[videoId]?.takeIf { now() - it.second < REFUSED_MS }?.first.orEmpty()
            refused[videoId] = (earlier + failed) to now()
        }
        servedVia.keys.removeAll { it.startsWith("$videoId|") }
        resolved.keys.removeAll { it.startsWith("$videoId|") }
    }

    private fun extractAudioFormats(array: JSONArray?): List<JSONObject> {
        if (array == null) return emptyList()
        val out = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val f = array.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            if (!mime.startsWith("audio/") || url.isBlank()) continue
            // Skip DRC (dynamic-range-compressed) tracks which are quieter/flatter
            val isDrc = f.optBoolean("isDrc", false) ||
                f.optString("xtags").contains("drc", ignoreCase = true)
            if (isDrc) continue
            out.add(f)
        }
        return out
    }

    private fun extractMuxedFormats(array: JSONArray?): List<JSONObject> {
        if (array == null) return emptyList()
        val out = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val f = array.optJSONObject(i) ?: continue
            val url = f.optString("url")
            val hasAudio = f.has("audioChannels") || f.optString("audioQuality").isNotBlank()
            if (url.isNotBlank() && hasAudio) {
                out.add(f)
            }
        }
        return out.sortedBy { it.optInt("bitrate", Int.MAX_VALUE) }
    }

    private fun rankAudioFormats(formats: List<JSONObject>, dataSaver: Boolean): List<JSONObject> {
        if (formats.isEmpty()) return emptyList()
        return if (dataSaver) {
            val sorted = formats.sortedBy { it.optInt("bitrate", Int.MAX_VALUE) }
            sorted.dropWhile { it.optInt("bitrate", 0) < 60_000 }.ifEmpty { sorted }
        } else {
            // Opus first, then AAC; higher bitrate first within each codec family
            formats.sortedWith(
                compareByDescending<JSONObject> { it.optString("mimeType").contains("opus", ignoreCase = true) }
                    .thenByDescending { it.optInt("bitrate", 0) },
            )
        }
    }

    private fun buildAudioStream(
        videoId: String,
        app: AppClient,
        format: JSONObject,
        length: Long?,
        fallbackExpiresAt: Long,
    ): PlayableStream {
        val url = format.getString("url")
        val fullMime = format.optString("mimeType")
        val baseMime = fullMime.substringBefore(";").ifBlank { null }
        val codec = fullMime
            .substringAfter("codecs=\"", "")
            .substringBefore('"')
            .ifBlank { null }
        val urlExpire = url.queryLong("expire")?.times(1000L)
        val expiresAt = if (urlExpire != null && urlExpire > now()) {
            minOf(urlExpire, fallbackExpiresAt)
        } else {
            fallbackExpiresAt
        }
        val itag = format.optLong("itag")
        return PlayableStream(
            url = url,
            mimeType = baseMime,
            codec = codec,
            bitrateBps = format.optInt("bitrate", 0),
            sampleRateHz = format.optString("audioSampleRate").toIntOrNull() ?: 48_000,
            contentLength = length,
            headers = mapOf("User-Agent" to app.userAgent),
            expiresAtMs = expiresAt,
            isLocal = false,
            manifest = StreamManifest.NONE,
            cacheKey = "ytm:$videoId:$itag",
        )
    }

    private fun fetchPlayerJson(app: AppClient, videoId: String): JSONObject? = try {
        val visitor = visitorFor(app)
        val body = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put("client", clientContext(app, visitor))
                    put("user", JSONObject().put("lockedSafetyMode", false))
                },
            )
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put(
                "playbackContext",
                JSONObject().put(
                    "contentPlaybackContext",
                    JSONObject().put("html5Preference", "HTML5_PREF_WANTS"),
                ),
            )
        }
        val request = Request.Builder()
            .url("$API/player?prettyPrint=false")
            .headers(appHeaders(app, visitor))
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        http.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Verifies BOTH ends of the stream in parallel:
     * 1) Open-ended `Range: bytes=0-` (exact request ExoPlayer sends) reading 2 bytes.
     * 2) Tail `Range: bytes=<len-2>-<len-1>` reading 2 bytes.
     */
    private suspend fun serves(url: String, userAgent: String, length: Long?): Boolean = coroutineScope {
        val head = async(Dispatchers.IO) { rangeOk(url, userAgent, "0-") }
        val tail = async(Dispatchers.IO) {
            if (length != null && length > 2L) {
                rangeOk(url, userAgent, "${length - 2}-${length - 1}")
            } else {
                true
            }
        }
        head.await() && tail.await()
    }

    private fun rangeOk(url: String, userAgent: String, range: String): Boolean = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Range", "bytes=$range")
            .get()
            .build()
        probeClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val body = resp.body ?: return false
            body.source().request(2L)
        }
    } catch (_: IOException) {
        false
    }

    private fun probeHls(url: String, userAgent: String): Boolean = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .get()
            .build()
        probeClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val text = resp.body?.string().orEmpty()
            text.contains("#EXTM3U")
        }
    } catch (_: IOException) {
        false
    }

    private fun visitorFor(app: AppClient): String? {
        visitors[app.name]?.takeIf { now() - it.second < VISITOR_TTL_MS }?.let { return it.first }
        val body = JSONObject().put(
            "context",
            JSONObject().put("client", clientContext(app, null)),
        )
        val request = Request.Builder()
            .url("$API/visitor_id?prettyPrint=false")
            .headers(appHeaders(app, null))
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        val visitor = try {
            http.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) {
                    null
                } else {
                    JSONObject(raw)
                        .optJSONObject("responseContext")
                        ?.optString("visitorData")
                        ?.takeIf { it.isNotBlank() }
                }
            }
        } catch (_: Exception) {
            null
        } ?: return null
        visitors[app.name] = visitor to now()
        return visitor
    }

    private fun clientContext(app: AppClient, visitor: String?): JSONObject = JSONObject().apply {
        put("clientName", app.name)
        put("clientVersion", app.version)
        app.device.forEach { (k, v) -> put(k, v) }
        put("hl", "en")
        put("gl", region().takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "US")
        visitor?.let { put("visitorData", it) }
    }

    private fun appHeaders(app: AppClient, visitor: String?): Headers = Headers.Builder().apply {
        add("Content-Type", "application/json")
        add("User-Agent", app.userAgent)
        add("X-Youtube-Client-Name", app.id.toString())
        add("X-Youtube-Client-Version", app.version)
        visitor?.let { add("X-Goog-Visitor-Id", it) }
    }.build()

    private fun String.queryLong(name: String): Long? =
        substringAfter('?', "")
            .split('&')
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.toLongOrNull()

    private companion object {
        const val TAG = "YtStreamResolver"
        const val API = "https://www.youtube.com/youtubei/v1"
        const val VISITOR_TTL_MS = 6 * 60 * 60 * 1000L
        const val EXPIRY_MARGIN_MS = 60_000L
        const val REFUSED_MS = 10 * 60_000L
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        // Proven YouTube InnerTube app identities, in measured working order.
        val APPS = listOf(
            AppClient(
                name = "VISIONOS",
                id = 101,
                version = "1.02",
                userAgent = "com.google.visionos.youtube/1.02(RealityDevice14,1; U; CPU visionOS 25_6_0 like Mac OS X; US)",
                device = mapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "RealityDevice14,1",
                    "osName" to "visionOS",
                    "osVersion" to "25.6.0.23O471",
                ),
            ),
            AppClient(
                name = "IOS",
                id = 5,
                version = "21.03.2",
                userAgent = "com.google.ios.youtube/21.03.2(iPhone16,2; U; CPU iOS 18_7_2 like Mac OS X; US)",
                device = mapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "iPhone16,2",
                    "osName" to "iPhone",
                    "osVersion" to "18.7.2.22H124",
                ),
            ),
            AppClient(
                name = "ANDROID_VR",
                id = 28,
                version = "1.65.10",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                device = mapOf(
                    "deviceMake" to "Oculus",
                    "deviceModel" to "Quest 3",
                    "androidSdkVersion" to 32,
                    "osName" to "Android",
                    "osVersion" to "12L",
                ),
            ),
        )
    }
}
