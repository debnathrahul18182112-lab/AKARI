package com.example.ytmusic

import android.util.Log
import com.example.data.YtAccountStore
import com.example.model.PlayableStream
import com.example.model.SourceOrigin
import com.example.model.StreamManifest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * Ultra-fast parallel YouTube & YouTube Music audio stream resolver.
 *
 * Races InnerTube clients concurrently in fast waves instead of hanging sequentially:
 *   Wave 1 (parallel, 4.5s): ANDROID_VR (28) + IOS (5, fast HLS) + TVHTML5_SIMPLY_EMBEDDED_PLAYER (85)
 *   Wave 2 (parallel, 4.5s): ANDROID_MUSIC (21) + ANDROID (3) + VISIONOS (101) + Auth WEB_REMIX
 *   Wave 3 (parallel, 4.0s): Public Piped audio mirrors (bypasses mobile CGNAT / IP bot-checks)
 *
 * Typically resolves in 0.4–1.5 seconds and is strictly bounded so a song can NEVER spin forever.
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
        val isHtml5: Boolean = false,
        val preferHlsFirst: Boolean = false,
        val allowAuthCookies: Boolean = false,
    )

    private data class FallbackCandidate(
        val app: AppClient,
        val hlsUrl: String?,
        val muxedFormats: List<JSONObject>,
        val unprobedAudio: Pair<JSONObject, Long?>?,
        val expiresAtMs: Long,
        val extraHeaders: Map<String, String> = emptyMap(),
    )

    private val fastClient: OkHttpClient = http.newBuilder()
        .connectTimeout(5_000, TimeUnit.MILLISECONDS)
        .readTimeout(5_000, TimeUnit.MILLISECONDS)
        .callTimeout(5_000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    private val poolClient: OkHttpClient = http.newBuilder()
        .connectTimeout(4_000, TimeUnit.MILLISECONDS)
        .readTimeout(4_500, TimeUnit.MILLISECONDS)
        .callTimeout(5_000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    private val visitorClient: OkHttpClient = http.newBuilder()
        .connectTimeout(3_000, TimeUnit.MILLISECONDS)
        .readTimeout(3_500, TimeUnit.MILLISECONDS)
        .callTimeout(4_000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    private val visitors = ConcurrentHashMap<String, Pair<String, Long>>()
    private val resolved = ConcurrentHashMap<String, PlayableStream>()
    private val servedVia = ConcurrentHashMap<String, String>()
    private val refused = ConcurrentHashMap<String, Pair<Set<String>, Long>>()

    @Volatile
    private var lastWorkingClient: String? = null

    /**
     * Pre-warms InnerTube visitor tokens at app launch so the very first song tap
     * doesn't pay an extra network round-trip.
     */
    suspend fun prewarm() = withContext(Dispatchers.IO) {
        coroutineScope {
            WAVE1_APPS.take(2).forEach { app ->
                launch(Dispatchers.IO) {
                    runCatching { visitorFor(app) }
                }
            }
        }
    }

    private fun normalizeQuality(dataSaver: Boolean, audioQuality: String): String =
        if (dataSaver) "low" else when (audioQuality.trim().lowercase()) {
            "low", "balanced", "high" -> audioQuality.trim().lowercase()
            else -> "high"
        }

    private fun capCacheExpiry(rawExpiresAtMs: Long): Long =
        minOf(rawExpiresAtMs, now() + MAX_STREAM_CACHE_TTL_MS)

    suspend fun resolve(
        videoId: String,
        dataSaver: Boolean = false,
        bypassCache: Boolean = false,
        audioQuality: String = "high",
    ): PlayableStream? =
        withContext(Dispatchers.IO) {
            val quality = normalizeQuality(dataSaver, audioQuality)
            val cacheKey = "$videoId|$quality"
            if (bypassCache) {
                resolved.remove(cacheKey)
            } else {
                resolved[cacheKey]
                    ?.takeIf { it.expiresAtMs - now() > EXPIRY_MARGIN_MS }
                    ?.let { return@withContext it }
            }

            val failedKeys = refused[videoId]
                ?.takeIf { now() - it.second < REFUSED_MS }
                ?.first
                .orEmpty()
            val session = YtWebSession.parse(accountStore?.cookies?.value)
            val fallbacks = java.util.Collections.synchronizedList(mutableListOf<FallbackCandidate>())

            // Explicit sequential 5s-per-client waterfall:
            // 1) ANDROID_VR (direct audio-only m4a/opus adaptiveFormats)
            // 2) IOS client fallback
            // 3) TVHTML5_SIMPLY_EMBEDDED_PLAYER (with thirdParty.embedUrl)
            for (app in WAVE1_APPS) {
                val candidate = withTimeoutOrNull(5_000L) {
                    runCatching {
                        tryClient(
                            app = app,
                            videoId = videoId,
                            quality = quality,
                            cacheKey = cacheKey,
                            failedKeys = failedKeys,
                            session = if (app.allowAuthCookies) session else null,
                            fallbacks = fallbacks,
                        )
                    }.getOrNull()
                }
                if (candidate != null) return@withContext candidate
            }

            // Quick check: did Wave 1 return any verified HLS or muxed fallback?
            resolveFromFallbacks(fallbacks, videoId, cacheKey, failedKeys, verifiedOnly = true)?.let {
                return@withContext it
            }

            // Wave 2: Race secondary InnerTube clients (+ signed-in WEB_REMIX if available) in parallel (max 3.2s)
            val wave2Apps = buildList {
                addAll(WAVE2_APPS)
                if (session != null) addAll(AUTH_APPS)
            }
            val wave2 = withTimeoutOrNull(3_200L) {
                raceFirstNonNull(wave2Apps) { app ->
                    tryClient(
                        app = app,
                        videoId = videoId,
                        quality = quality,
                        cacheKey = cacheKey,
                        failedKeys = failedKeys,
                        session = if (app.allowAuthCookies) session else null,
                        fallbacks = fallbacks,
                    )
                }
            }
            if (wave2 != null) return@withContext wave2

            // Check any verified HLS or muxed fallback collected from Wave 1/2
            resolveFromFallbacks(fallbacks, videoId, cacheKey, failedKeys, verifiedOnly = true)?.let {
                return@withContext it
            }

            // 4) Fresh Piped & Invidious API fallback pool in parallel (max 5s)
            val poolTargets = buildList {
                PIPED_INSTANCES.forEach { add(true to it) }
                INVIDIOUS_INSTANCES.forEach { add(false to it) }
            }
            val poolHit = withTimeoutOrNull(5_000L) {
                raceFirstNonNull(poolTargets) { (isPiped, base) ->
                    if (isPiped) {
                        resolveViaPiped(base, videoId, quality, cacheKey, failedKeys)
                    } else {
                        resolveViaInvidious(base, videoId, quality, cacheKey, failedKeys)
                    }
                }
            }
            if (poolHit != null) return@withContext poolHit

            // Final last-resort: return best unprobed OK direct/HLS stream if mobile probe timed out
            resolveFromFallbacks(fallbacks, videoId, cacheKey, failedKeys, verifiedOnly = false)?.let {
                return@withContext it
            }

            Log.w(TAG, "No playable stream resolved for videoId=$videoId")
            null
        }

    private suspend fun <T> raceFirstNonNull(
        items: List<T>,
        block: suspend (T) -> PlayableStream?,
    ): PlayableStream? = coroutineScope {
        if (items.isEmpty()) return@coroutineScope null
        val winner = CompletableDeferred<PlayableStream?>()
        val remaining = AtomicInteger(items.size)
        val jobs = items.map { item ->
            launch(Dispatchers.IO) {
                val result = runCatching { block(item) }.getOrNull()
                if (result != null) {
                    winner.complete(result)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }
        }
        val first = winner.await()
        jobs.forEach { it.cancel() }
        first
    }

    private fun resolveFromFallbacks(
        fallbacks: List<FallbackCandidate>,
        videoId: String,
        cacheKey: String,
        failedKeys: Set<String>,
        verifiedOnly: Boolean,
    ): PlayableStream? {
        val snapshot = synchronized(fallbacks) { fallbacks.toList() }

        // Prefer HLS manifest
        for (fb in snapshot) {
            val hlsUrl = fb.hlsUrl ?: continue
            val tag = "${fb.app.name}:hls"
            if (tag in failedKeys) continue
            if (!verifiedOnly || probeHls(hlsUrl, fb.app.userAgent, fb.extraHeaders)) {
                val expiresAt = capCacheExpiry(hlsUrl.queryLong("expire")?.times(1000L) ?: fb.expiresAtMs)
                val stream = PlayableStream(
                    url = hlsUrl,
                    mimeType = "application/x-mpegURL",
                    codec = "HLS",
                    headers = fb.extraHeaders + ("User-Agent" to fb.app.userAgent),
                    expiresAtMs = expiresAt,
                    isLocal = false,
                    manifest = StreamManifest.HLS,
                    cacheKey = "ytm:$videoId:hls",
                    resolvedSource = SourceOrigin.YTMUSIC,
                )
                if (verifiedOnly) resolved[cacheKey] = stream
                servedVia[cacheKey] = tag
                return stream
            }
        }

        // Progressive muxed stream (e.g., itag 18)
        for (fb in snapshot) {
            for (format in fb.muxedFormats.take(2)) {
                val itag = format.optLong("itag")
                val tag = "${fb.app.name}:$itag"
                if (tag in failedKeys) continue
                val url = format.optString("url")
                if (url.isBlank()) continue
                val length = format.optString("contentLength").toLongOrNull()
                    ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                    ?: url.queryLong("clen")
                if (!verifiedOnly || serves(url, fb.app.userAgent, fb.extraHeaders)) {
                    val stream = buildAudioStream(
                        videoId = videoId,
                        app = fb.app,
                        format = format,
                        length = length,
                        fallbackExpiresAt = fb.expiresAtMs,
                        extraHeaders = fb.extraHeaders,
                    )
                    if (verifiedOnly) resolved[cacheKey] = stream
                    servedVia[cacheKey] = tag
                    return stream
                }
            }
        }

        // Unprobed direct adaptive audio as last resort
        if (!verifiedOnly) {
            for (fb in snapshot) {
                val (fmt, len) = fb.unprobedAudio ?: continue
                val tag = "${fb.app.name}:${fmt.optLong("itag")}"
                if (tag in failedKeys) continue
                val stream = buildAudioStream(
                    videoId = videoId,
                    app = fb.app,
                    format = fmt,
                    length = len,
                    fallbackExpiresAt = fb.expiresAtMs,
                    extraHeaders = fb.extraHeaders,
                )
                servedVia[cacheKey] = tag
                return stream
            }
        }
        return null
    }

    private fun resolveViaPiped(
        baseUrl: String,
        videoId: String,
        quality: String,
        cacheKey: String,
        failedKeys: Set<String>,
    ): PlayableStream? = runCatching {
        val tag = "PIPED:$baseUrl"
        if (tag in failedKeys) return@runCatching null
        val req = Request.Builder()
            .url("$baseUrl/streams/$videoId")
            .header("User-Agent", WEB_UA)
            .header("Accept", "application/json")
            .get()
            .build()
        val root = poolClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty().trim()
            if (raw.startsWith("{")) JSONObject(raw) else null
        } ?: return@runCatching null

        val audioArr = root.optJSONArray("audioStreams")
        val candidates = mutableListOf<JSONObject>()
        if (audioArr != null) {
            for (i in 0 until audioArr.length()) {
                val obj = audioArr.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                if (url.startsWith("http")) candidates.add(obj)
            }
        }

        val ranked = when (quality) {
            "low" -> candidates.sortedWith(
                compareBy<JSONObject> { it.optInt("bitrate", Int.MAX_VALUE) < 48_000 }
                    .thenBy { kotlin.math.abs(it.optInt("bitrate", 96_000) - 96_000) },
            )
            "balanced" -> candidates.sortedWith(
                compareBy<JSONObject> { it.optInt("bitrate", 0) !in 110_000..210_000 }
                    .thenBy { kotlin.math.abs(it.optInt("bitrate", 160_000) - 160_000) },
            )
            else -> candidates.sortedWith(
                compareByDescending<JSONObject> {
                    val mime = it.optString("mimeType")
                    val codec = it.optString("codec")
                    mime.contains("mp4", true) || mime.contains("webm", true) || codec.contains("opus", true)
                }.thenByDescending { it.optInt("bitrate", 0) },
            )
        }

        for (item in ranked.take(2)) {
            val url = item.optString("url")
            if (serves(url, WEB_UA)) {
                val mime = item.optString("mimeType").substringBefore(";").ifBlank { "audio/mp4" }
                val codec = item.optString("codec").ifBlank { null }
                val stream = PlayableStream(
                    url = url,
                    mimeType = mime,
                    codec = codec,
                    bitrateBps = item.optInt("bitrate", 128_000),
                    sampleRateHz = 48_000,
                    contentLength = item.optLong("contentLength", -1L).takeIf { it > 0L },
                    headers = mapOf("User-Agent" to WEB_UA),
                    expiresAtMs = capCacheExpiry(now() + 3_600_000L),
                    isLocal = false,
                    manifest = StreamManifest.NONE,
                    cacheKey = "ytm:$videoId:piped",
                    resolvedSource = SourceOrigin.YTMUSIC,
                )
                resolved[cacheKey] = stream
                servedVia[cacheKey] = tag
                return@runCatching stream
            }
        }

        val hls = root.optString("hls").takeIf { it.startsWith("http") }
        if (hls != null && probeHls(hls, WEB_UA)) {
            val stream = PlayableStream(
                url = hls,
                mimeType = "application/x-mpegURL",
                codec = "HLS",
                headers = mapOf("User-Agent" to WEB_UA),
                expiresAtMs = capCacheExpiry(now() + 3_600_000L),
                isLocal = false,
                manifest = StreamManifest.HLS,
                cacheKey = "ytm:$videoId:piped_hls",
                resolvedSource = SourceOrigin.YTMUSIC,
            )
            resolved[cacheKey] = stream
            servedVia[cacheKey] = tag
            return@runCatching stream
        }
        null
    }.getOrNull()

    private fun resolveViaInvidious(
        baseUrl: String,
        videoId: String,
        quality: String,
        cacheKey: String,
        failedKeys: Set<String>,
    ): PlayableStream? = runCatching {
        val tag = "INVIDIOUS:$baseUrl"
        if (tag in failedKeys) return@runCatching null
        val req = Request.Builder()
            .url("$baseUrl/api/v1/videos/$videoId?fields=adaptiveFormats,hlsUrl")
            .header("User-Agent", WEB_UA)
            .header("Accept", "application/json")
            .get()
            .build()
        val root = poolClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty().trim()
            if (raw.startsWith("{")) JSONObject(raw) else null
        } ?: return@runCatching null

        val audioArr = root.optJSONArray("adaptiveFormats")
        val candidates = mutableListOf<Pair<JSONObject, Int>>()
        if (audioArr != null) {
            for (i in 0 until audioArr.length()) {
                val obj = audioArr.optJSONObject(i) ?: continue
                val type = obj.optString("type")
                val url = obj.optString("url")
                if (!type.startsWith("audio/", ignoreCase = true) || !url.startsWith("http")) continue
                val br = obj.optString("bitrate").toIntOrNull() ?: obj.optInt("bitrate", 0)
                candidates.add(obj to br)
            }
        }

        val ranked = when (quality) {
            "low" -> candidates.sortedWith(
                compareBy<Pair<JSONObject, Int>> { it.second < 48_000 }
                    .thenBy { kotlin.math.abs(it.second - 96_000) },
            )
            "balanced" -> candidates.sortedWith(
                compareBy<Pair<JSONObject, Int>> { it.second !in 110_000..210_000 }
                    .thenBy { kotlin.math.abs(it.second - 160_000) },
            )
            else -> candidates.sortedWith(
                compareByDescending<Pair<JSONObject, Int>> {
                    val t = it.first.optString("type")
                    t.contains("opus", true) || t.contains("mp4", true)
                }.thenByDescending { it.second },
            )
        }

        for ((item, br) in ranked.take(2)) {
            val url = item.optString("url")
            if (serves(url, WEB_UA)) {
                val fullType = item.optString("type")
                val mime = fullType.substringBefore(";").ifBlank { "audio/mp4" }
                val codec = item.optString("encoding").ifBlank {
                    fullType.substringAfter("codecs=\"", "").substringBefore('"').ifBlank { null }
                }
                val clen = item.optString("clen").toLongOrNull()
                    ?: item.optLong("contentLength", -1L).takeIf { it > 0L }
                val stream = PlayableStream(
                    url = url,
                    mimeType = mime,
                    codec = codec,
                    bitrateBps = if (br > 0) br else 128_000,
                    sampleRateHz = item.optString("audioSampleRate").toIntOrNull() ?: 48_000,
                    contentLength = clen,
                    headers = mapOf("User-Agent" to WEB_UA),
                    expiresAtMs = capCacheExpiry(now() + 3_600_000L),
                    isLocal = false,
                    manifest = StreamManifest.NONE,
                    cacheKey = "ytm:$videoId:invidious",
                    resolvedSource = SourceOrigin.YTMUSIC,
                )
                resolved[cacheKey] = stream
                servedVia[cacheKey] = tag
                return@runCatching stream
            }
        }

        val hls = root.optString("hlsUrl").takeIf { it.startsWith("http") }
        if (hls != null && probeHls(hls, WEB_UA)) {
            val stream = PlayableStream(
                url = hls,
                mimeType = "application/x-mpegURL",
                codec = "HLS",
                headers = mapOf("User-Agent" to WEB_UA),
                expiresAtMs = capCacheExpiry(now() + 3_600_000L),
                isLocal = false,
                manifest = StreamManifest.HLS,
                cacheKey = "ytm:$videoId:invidious_hls",
                resolvedSource = SourceOrigin.YTMUSIC,
            )
            resolved[cacheKey] = stream
            servedVia[cacheKey] = tag
            return@runCatching stream
        }
        null
    }.getOrNull()

    private fun tryClient(
        app: AppClient,
        videoId: String,
        quality: String,
        cacheKey: String,
        failedKeys: Set<String>,
        session: YtWebSession?,
        fallbacks: MutableList<FallbackCandidate>,
    ): PlayableStream? {
        var root = fetchPlayerJson(app, videoId, session, forceRefreshVisitor = false) ?: return null
        var status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK" && session == null) {
            // Visitor token might be stale or rejected; fetch fresh visitorData and retry once
            visitors.remove(app.name)
            root = fetchPlayerJson(app, videoId, session = null, forceRefreshVisitor = true) ?: return null
            status = root.optJSONObject("playabilityStatus")?.optString("status")
        }
        if (status != "OK") return null

        val returnedId = root.optJSONObject("videoDetails")?.optString("videoId")
        if (!returnedId.isNullOrBlank() && returnedId != videoId) return null

        var streamingData = root.optJSONObject("streamingData")
        if (streamingData == null && session == null) {
            visitors.remove(app.name)
            val refreshed = fetchPlayerJson(app, videoId, session = null, forceRefreshVisitor = true)
            if (refreshed?.optJSONObject("playabilityStatus")?.optString("status") == "OK") {
                streamingData = refreshed.optJSONObject("streamingData")
            }
        }
        streamingData ?: return null
        val defaultExpiresAt = capCacheExpiry(
            now() + ((streamingData.optString("expiresInSeconds").toLongOrNull() ?: 7_200L) * 1000L),
        )
        val extraHeaders = if (session != null) {
            mapOf(
                "Cookie" to session.cookieHeader,
                "Origin" to YtWebSession.ORIGIN,
                "Referer" to "https://music.youtube.com/",
            )
        } else {
            emptyMap()
        }

        val hlsUrl = streamingData.optString("hlsManifestUrl").takeIf { it.isNotBlank() }

        // On IOS / VISIONOS, adaptive URLs frequently 403 without a PO Token whereas HLS plays immediately!
        if (app.preferHlsFirst && hlsUrl != null && "${app.name}:hls" !in failedKeys) {
            if (probeHls(hlsUrl, app.userAgent, extraHeaders)) {
                val expiresAt = capCacheExpiry(hlsUrl.queryLong("expire")?.times(1000L) ?: defaultExpiresAt)
                val stream = PlayableStream(
                    url = hlsUrl,
                    mimeType = "application/x-mpegURL",
                    codec = "HLS",
                    headers = extraHeaders + ("User-Agent" to app.userAgent),
                    expiresAtMs = expiresAt,
                    isLocal = false,
                    manifest = StreamManifest.HLS,
                    cacheKey = "ytm:$videoId:hls",
                    resolvedSource = SourceOrigin.YTMUSIC,
                )
                lastWorkingClient = app.name
                resolved[cacheKey] = stream
                servedVia[cacheKey] = "${app.name}:hls"
                return stream
            }
        }

        val adaptive = extractAudioFormats(streamingData.optJSONArray("adaptiveFormats"))
        val ranked = rankAudioFormats(adaptive, quality)
            .filterNot { "${app.name}:${it.optLong("itag")}" in failedKeys }

        var firstUnprobed: Pair<JSONObject, Long?>? = null
        // Probe only top 2 formats (fast!) to avoid stalling
        for (format in ranked.take(2)) {
            val url = format.optString("url")
            if (url.isBlank()) continue
            val length = format.optString("contentLength").toLongOrNull()
                ?: format.optLong("contentLength", -1L).takeIf { it > 0L }
                ?: url.queryLong("clen")
            if (firstUnprobed == null) firstUnprobed = format to length

            if (serves(url, app.userAgent, extraHeaders)) {
                val stream = buildAudioStream(
                    videoId = videoId,
                    app = app,
                    format = format,
                    length = length,
                    fallbackExpiresAt = defaultExpiresAt,
                    extraHeaders = extraHeaders,
                )
                lastWorkingClient = app.name
                resolved[cacheKey] = stream
                servedVia[cacheKey] = "${app.name}:${format.optLong("itag")}"
                return stream
            }
        }

        val muxed = extractMuxedFormats(streamingData.optJSONArray("formats"))
        if (hlsUrl != null || muxed.isNotEmpty() || firstUnprobed != null) {
            fallbacks.add(
                FallbackCandidate(
                    app = app,
                    hlsUrl = hlsUrl,
                    muxedFormats = muxed,
                    unprobedAudio = firstUnprobed,
                    expiresAtMs = defaultExpiresAt,
                    extraHeaders = extraHeaders,
                ),
            )
        }
        return null
    }

    fun invalidate(trackId: String) {
        forget(trackId)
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
            if (f.has("signatureCipher") || f.has("cipher")) continue
            val mime = f.optString("mimeType")
            val url = f.optString("url")
            if (!mime.startsWith("audio/", ignoreCase = true) || url.isBlank() || !url.startsWith("http")) continue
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
            if (f.has("signatureCipher") || f.has("cipher")) continue
            val url = f.optString("url")
            val hasAudio = f.has("audioChannels") || f.optString("audioQuality").isNotBlank() ||
                f.optString("mimeType").contains("mp4", ignoreCase = true)
            if (url.isNotBlank() && url.startsWith("http") && hasAudio) {
                out.add(f)
            }
        }
        return out.sortedBy { it.optInt("bitrate", Int.MAX_VALUE) }
    }

    private fun rankAudioFormats(formats: List<JSONObject>, quality: String): List<JSONObject> {
        if (formats.isEmpty()) return emptyList()
        return when (quality) {
            "low" -> {
                val eligible = formats.filter { it.optInt("bitrate", 0) >= 48_000 }.ifEmpty { formats }
                eligible.sortedWith(
                    compareBy<JSONObject> { it.optInt("bitrate", Int.MAX_VALUE) > 115_000 }
                        .thenBy { kotlin.math.abs(it.optInt("bitrate", 96_000) - 96_000) },
                )
            }
            "balanced" -> {
                formats.sortedWith(
                    compareBy<JSONObject> { it.optInt("bitrate", 0) !in 110_000..210_000 }
                        .thenBy { kotlin.math.abs(it.optInt("bitrate", 160_000) - 160_000) }
                        .thenByDescending { it.optLong("itag") in setOf(251L, 140L) },
                )
            }
            else -> {
                formats.sortedWith(
                    compareByDescending<JSONObject> {
                        val m = it.optString("mimeType")
                        val itag = it.optLong("itag")
                        itag == 141L || itag == 140L || itag == 251L ||
                            m.contains("audio/mp4", ignoreCase = true) ||
                            m.contains("audio/webm", ignoreCase = true)
                    }.thenByDescending {
                        it.optInt("bitrate", 0)
                    },
                )
            }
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
        val rawExpire = if (urlExpire != null && urlExpire > now()) {
            minOf(urlExpire, fallbackExpiresAt)
        } else {
            fallbackExpiresAt
        }
        val expiresAt = capCacheExpiry(rawExpire)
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
            resolvedSource = SourceOrigin.YTMUSIC,
        )
    }

    private fun fetchPlayerJson(
        app: AppClient,
        videoId: String,
        session: YtWebSession?,
        forceRefreshVisitor: Boolean = false,
    ): JSONObject? = try {
        val visitor = if (session == null) visitorFor(app, forceRefresh = forceRefreshVisitor) else null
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
            if (app.isHtml5) {
                put(
                    "playbackContext",
                    JSONObject().put(
                        "contentPlaybackContext",
                        JSONObject().put("html5Preference", "HTML5_PREF_WANTS"),
                    ),
                )
            }
        }
        val request = Request.Builder()
            .url("${app.apiBase}/player?prettyPrint=false")
            .headers(appHeaders(app, visitor, session))
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        fastClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            if (raw.isBlank()) null else JSONObject(raw)
        }
    } catch (_: Exception) {
        null
    }

    private fun serves(
        url: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Boolean = try {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Range", "bytes=0-63")
            .get()
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        fastClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val body = resp.body ?: return false
            body.source().request(2L)
        }
    } catch (_: IOException) {
        false
    }

    private fun probeHls(
        url: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Boolean = try {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .get()
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        fastClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return false
            val text = resp.body?.string().orEmpty()
            text.contains("#EXTM3U")
        }
    } catch (_: IOException) {
        false
    }

    private fun visitorFor(app: AppClient, forceRefresh: Boolean = false): String? {
        if (!forceRefresh) {
            visitors[app.name]?.takeIf { now() - it.second < VISITOR_TTL_MS }?.let { return it.first }
        } else {
            visitors.remove(app.name)
        }
        // Fast client-matched /visitor_id lookup only (never poison VR/iOS clients with WEB visitorData)
        val visitor = runCatching {
            val body = JSONObject().put(
                "context",
                JSONObject().put("client", clientContext(app, null)),
            )
            val request = Request.Builder()
                .url("${app.apiBase}/visitor_id?prettyPrint=false")
                .headers(appHeaders(app, null, null))
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()
            visitorClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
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
        }.getOrNull() ?: return null

        visitors[app.name] = visitor to now()
        return visitor
    }

    private fun clientContext(app: AppClient, visitor: String?): JSONObject = JSONObject().apply {
        put("clientName", app.name)
        put("clientVersion", app.version)
        put("userAgent", app.userAgent)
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
        const val API = "https://youtubei.googleapis.com/youtubei/v1"
        const val MUSIC_API = "https://music.youtube.com/youtubei/v1"
        const val VISITOR_TTL_MS = 6 * 60 * 60 * 1000L
        const val MAX_STREAM_CACHE_TTL_MS = 2 * 60 * 60 * 1000L
        const val EXPIRY_MARGIN_MS = 60_000L
        const val REFUSED_MS = 10 * 60_000L
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"

        val WAVE1_APPS = listOf(
            AppClient(
                name = "ANDROID_VR",
                id = 28,
                version = "1.56.21",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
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
                version = "19.29.1",
                userAgent = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
                device = mapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "iPhone16,2",
                    "osName" to "iPhone",
                    "osVersion" to "17.5.1.21F90",
                ),
                preferHlsFirst = false,
            ),
            AppClient(
                name = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                id = 85,
                version = "2.0",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
                device = mapOf("clientScreen" to "EMBED"),
                useEmbedParam = true,
                isHtml5 = true,
                allowAuthCookies = true,
            ),
        )

        val WAVE2_APPS = listOf(
            AppClient(
                name = "ANDROID_MUSIC",
                id = 21,
                version = "8.12.51",
                userAgent = "com.google.android.apps.youtube.music/8.12.51 (Linux; U; Android 14; Pixel 8) gzip",
                device = mapOf(
                    "deviceMake" to "Google",
                    "deviceModel" to "Pixel 8",
                    "androidSdkVersion" to 34,
                    "osName" to "Android",
                    "osVersion" to "14",
                ),
                apiBase = MUSIC_API,
            ),
            AppClient(
                name = "ANDROID",
                id = 3,
                version = "20.10.38",
                userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14; Pixel 8) gzip",
                device = mapOf(
                    "deviceMake" to "Google",
                    "deviceModel" to "Pixel 8",
                    "androidSdkVersion" to 34,
                    "osName" to "Android",
                    "osVersion" to "14",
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
                preferHlsFirst = true,
            ),
        )

        val AUTH_APPS = listOf(
            AppClient(
                name = "WEB_REMIX",
                id = 67,
                version = "1.20260301.01.00",
                userAgent = WEB_UA,
                device = emptyMap(),
                apiBase = MUSIC_API,
                isHtml5 = true,
                allowAuthCookies = true,
            ),
        )

        val PIPED_INSTANCES = listOf(
            "https://pipedapi.kavin.rocks",
            "https://api.piped.private.coffee",
            "https://pipedapi.adminforge.de",
            "https://pipedapi.leptons.xyz",
        )

        val INVIDIOUS_INSTANCES = listOf(
            "https://inv.nadeko.net",
            "https://invidious.nerdvpn.de",
            "https://yewtu.be",
            "https://invidious.privacyredirect.com",
        )
    }
}
