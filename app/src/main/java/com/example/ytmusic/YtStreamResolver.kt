package com.example.ytmusic

import android.util.Log
import com.example.data.YtAccountStore
import com.example.model.PlayableStream
import com.example.model.StreamManifest
import kotlinx.coroutines.Dispatchers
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
 * High-availability YouTube Music audio stream resolver.
 *
 * Uses 5 proven InnerTube client identities in measured working order:
 *   ANDROID_VR (28) -> IOS (5) -> VISIONOS (101) -> ANDROID_MUSIC (21) -> TVHTML5_SIMPLY_EMBEDDED_PLAYER (85)
 *
 * When a track is age-restricted or unavailable to guest clients and the user is signed in
 * via [YtAccountStore], falls back automatically to an authenticated request using SAPISIDHASH.
 *
 * Never aborts early when one client returns ERROR/UNPLAYABLE — always checks remaining clients,
 * HLS manifests, and progressive muxed fallbacks so maximum tracks play reliably.
 */
class YtStreamResolver(
    private val http: OkHttpClient,
    private val accountStore: YtAccountStore? = null,
    private val region: () -> String = {
        Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "IN"
    },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private data class AppClient(
        val name: String,
        val id: Int,
        val version: String,
        val userAgent: String,
        val device: Map<String, Any>,
        val apiBase: String = API,
        val useEmbedParam: Boolean = false,
        val allowAuthCookies: Boolean = false,
    )

    private data class FallbackCandidate(
        val app: AppClient,
        val hlsUrl: String?,
        val muxedFormats: List<JSONObject>,
        val expiresAtMs: Long,
        val extraHeaders: Map<String, String> = emptyMap(),
    )

    private val probeClient: OkHttpClient = http.newBuilder()
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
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

            val session = YtWebSession.parse(accountStore?.cookies?.value)

            // Pass 1: Guest InnerTube clients (fastest & most compatible across all regions)
            for (app in order) {
                val stream = tryClient(
                    app = app,
                    videoId = videoId,
                    dataSaver = dataSaver,
                    cacheKey = cacheKey,
                    failedKeys = failedKeys,
                    session = if (app.allowAuthCookies) session else null,
                    fallbacks = fallbacks,
                )
                if (stream != null) return@withContext stream
            }

            // Pass 2: If signed in and all guest clients failed (e.g. age-gated / private music),
            // retry with authenticated WEB_REMIX / TV_EMBEDDED cookies
            if (session != null) {
                for (authApp in AUTH_APPS) {
                    val stream = tryClient(
                        app = authApp,
                        videoId = videoId,
                        dataSaver = dataSaver,
                        cacheKey = cacheKey,
                        failedKeys = failedKeys,
                        session = session,
                        fallbacks = fallbacks,
                    )
                    if (stream != null) return@withContext stream
                }
            }

            // Secondary pass 1: verified HLS manifest (e.g., IOS / VISIONOS)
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
                        headers = fb.extraHeaders + ("User-Agent" to fb.app.userAgent),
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

            // Secondary pass 2: verified progressive muxed stream (e.g., itag 18)
            for (fb in fallbacks) {
                for (format in fb.muxedFormats.take(3)) {
                    val itag = format.optLong("itag")
                    val tag = "${fb.app.name}:$itag"
                    if (tag in failedKeys) continue
                    val url = format.optString("url")
                    if (url.isBlank()) continue
                    val length = format.optString("contentLength").toLongOrNull()
                        ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                        ?: url.queryLong("clen")
                    if (serves(url, fb.app.userAgent)) {
                        val stream = buildAudioStream(
                            videoId = videoId,
                            app = fb.app,
                            format = format,
                            length = length,
                            fallbackExpiresAt = fb.expiresAtMs,
                            extraHeaders = fb.extraHeaders,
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

    private fun tryClient(
        app: AppClient,
        videoId: String,
        dataSaver: Boolean,
        cacheKey: String,
        failedKeys: Set<String>,
        session: YtWebSession?,
        fallbacks: MutableList<FallbackCandidate>,
    ): PlayableStream? {
        val root = fetchPlayerJson(app, videoId, session) ?: return null
        val playability = root.optJSONObject("playabilityStatus")
        val status = playability?.optString("status")
        if (status != "OK") {
            // Do NOT abort early on ERROR/UNPLAYABLE — other clients (e.g. ANDROID_VR / TV_EMBEDDED) often succeed!
            return null
        }
        val returnedId = root.optJSONObject("videoDetails")?.optString("videoId")
        if (!returnedId.isNullOrBlank() && returnedId != videoId) return null

        val streamingData = root.optJSONObject("streamingData") ?: return null
        val defaultExpiresAt = now() + ((streamingData.optString("expiresInSeconds").toLongOrNull() ?: 18_000L) * 1000L)

        val adaptive = extractAudioFormats(streamingData.optJSONArray("adaptiveFormats"))
        val ranked = rankAudioFormats(adaptive, dataSaver)

        for (format in ranked.filterNot { "${app.name}:${it.optLong("itag")}" in failedKeys }.take(4)) {
            val url = format.optString("url")
            if (url.isBlank()) continue
            val length = format.optString("contentLength").toLongOrNull()
                ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                ?: url.queryLong("clen")

            if (serves(url, app.userAgent)) {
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
                return stream
            }
        }

        val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }
        val muxed = extractMuxedFormats(streamingData.optJSONArray("formats"))
        if (hlsUrl != null || muxed.isNotEmpty()) {
            fallbacks.add(FallbackCandidate(app, hlsUrl, muxed, defaultExpiresAt))
        }
        return null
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
        val nonDrc = mutableListOf<JSONObject>()
        val drcFallback = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val f = array.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            if (!mime.startsWith("audio/") || url.isBlank()) continue
            val isDrc = f.optBoolean("isDrc", false) ||
                f.optString("xtags").contains("drc", ignoreCase = true)
            if (isDrc) drcFallback.add(f) else nonDrc.add(f)
        }
        return nonDrc.ifEmpty { drcFallback }
    }

    private fun extractMuxedFormats(array: JSONArray?): List<JSONObject> {
        if (array == null) return emptyList()
        val out = mutableListOf<JSONObject>()
        for (i in 0 until array.length()) {
            val f = array.optJSONObject(i) ?: continue
            val url = f.optString("url")
            val hasAudio = f.has("audioChannels") || f.optString("audioQuality").isNotBlank() ||
                f.optString("mimeType").contains("mp4", ignoreCase = true)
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
        extraHeaders: Map<String, String> = emptyMap(),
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
            headers = extraHeaders + ("User-Agent" to app.userAgent),
            expiresAtMs = expiresAt,
            isLocal = false,
            manifest = StreamManifest.NONE,
            cacheKey = "ytm:$videoId:$itag",
        )
    }

    private fun fetchPlayerJson(app: AppClient, videoId: String, session: YtWebSession?): JSONObject? = try {
        val visitor = if (session == null) visitorFor(app) else null
        val body = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put("client", clientContext(app, visitor))
                    put("user", JSONObject().put("lockedSafetyMode", false))
                    if (app.useEmbedParam) {
                        put(
                            "thirdParty",
                            JSONObject().put("embedUrl", "https://www.youtube.com/watch?v=$videoId"),
                        )
                    }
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
            .url("${app.apiBase}/player?prettyPrint=false")
            .headers(appHeaders(app, visitor, session))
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
     * Verifies the stream responds cleanly to a fast 1 KB range request (accepts HTTP 200 or 206).
     * Avoids rejecting valid streams on mobile networks where tail-byte probes time out.
     */
    private fun serves(url: String, userAgent: String): Boolean = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Range", "bytes=0-1023")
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
            .url("${app.apiBase}/visitor_id?prettyPrint=false")
            .headers(appHeaders(app, null, null))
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
        put("gl", region().takeIf { it.length == 2 }?.uppercase(Locale.US) ?: "IN")
        visitor?.let { put("visitorData", it) }
    }

    private fun appHeaders(app: AppClient, visitor: String?, session: YtWebSession?): Headers =
        Headers.Builder().apply {
            add("Content-Type", "application/json")
            add("User-Agent", app.userAgent)
            add("X-Youtube-Client-Name", app.id.toString())
            add("X-Youtube-Client-Version", app.version)
            if (session != null) {
                add("Cookie", session.cookieHeader)
                add("Origin", YtWebSession.ORIGIN)
                add("X-Origin", YtWebSession.ORIGIN)
                add("X-Goog-AuthUser", "0")
                session.authorization()?.let { add("Authorization", it) }
            } else {
                visitor?.let { add("X-Goog-Visitor-Id", it) }
            }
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
        const val MUSIC_API = "https://music.youtube.com/youtubei/v1"
        const val VISITOR_TTL_MS = 6 * 60 * 60 * 1000L
        const val EXPIRY_MARGIN_MS = 60_000L
        const val REFUSED_MS = 10 * 60_000L
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        // 5 proven YouTube InnerTube client identities for maximum global & Indian song availability.
        val APPS = listOf(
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
                name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                id = 85,
                version = "2.0",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                device = mapOf(
                    "clientScreen" to "EMBED",
                ),
                useEmbedParam = true,
            ),
            AppClient(
                name = "ANDROID_MUSIC",
                id = 21,
                version = "7.29.52",
                userAgent = "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14; Pixel 8) gzip",
                device = mapOf(
                    "deviceMake" to "Google",
                    "deviceModel" to "Pixel 8",
                    "androidSdkVersion" to 34,
                    "osName" to "Android",
                    "osVersion" to "14",
                ),
                apiBase = MUSIC_API,
            ),
        )

        val AUTH_APPS = listOf(
            AppClient(
                name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                id = 85,
                version = "2.0",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                device = mapOf("clientScreen" to "EMBED"),
                useEmbedParam = true,
                allowAuthCookies = true,
            ),
            AppClient(
                name = "WEB_REMIX",
                id = 67,
                version = "1.20250401.01.00",
                userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36",
                device = emptyMap(),
                apiBase = MUSIC_API,
                allowAuthCookies = true,
            ),
        )
    }
}
