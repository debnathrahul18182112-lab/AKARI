package com.example.sources

import android.util.Base64
import android.util.LruCache
import com.example.model.ArtistRef
import com.example.model.PlayableStream
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.ShelfStyle
import com.example.model.SourceOrigin
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Direct JioSaavn public API client (zero login, zero API key).
 *
 * Supplies massive Hindi, Bengali, Punjabi, Tamil, Telugu, Indie & Global catalogues
 * with direct 320 kbps / 160 kbps AAC streams (`aac.saavncdn.com`) decrypted from
 * `encrypted_media_url`. Includes a 160-track in-memory LRU cache for instant playback.
 */
class SaavnClient(private val http: OkHttpClient) {

    private val encryptedUrlCache = ConcurrentHashMap<String, String>()
    private val directUrlsCache = ConcurrentHashMap<String, List<Pair<Int, String>>>()
    private val has320Cache = ConcurrentHashMap<String, Boolean>()
    private val streamLruCache = object : LruCache<String, PlayableStream>(STREAM_CACHE_SIZE) {}
    private val queryStreamLruCache = object : LruCache<String, PlayableStream>(STREAM_CACHE_SIZE) {}

    private val probeClient: OkHttpClient = http.newBuilder()
        .connectTimeout(1800, java.util.concurrent.TimeUnit.MILLISECONDS)
        .readTimeout(1800, java.util.concurrent.TimeUnit.MILLISECONDS)
        .callTimeout(2600, java.util.concurrent.TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    fun invalidateCachedStream(trackId: String, title: String? = null, artist: String? = null) {
        val rawId = trackId.removePrefix(ID_PREFIX)
        encryptedUrlCache.remove(rawId)
        directUrlsCache.remove(rawId)
        synchronized(streamLruCache) {
            listOf("low", "balanced", "high", "false", "true").forEach { q ->
                streamLruCache.remove("id:$rawId:$q")
            }
        }
        if (!title.isNullOrBlank()) {
            synchronized(queryStreamLruCache) {
                listOf("low", "balanced", "high", "false", "true").forEach { q ->
                    queryStreamLruCache.remove(queryCacheKey(title, artist.orEmpty(), q))
                }
            }
        }
    }

    private fun effectiveQuality(dataSaver: Boolean, audioQuality: String): String =
        if (dataSaver) "low" else when (audioQuality.trim().lowercase()) {
            "low", "balanced", "high" -> audioQuality.trim().lowercase()
            else -> "high"
        }

    private fun queryCacheKey(title: String, artist: String, quality: String): String {
        val cleanTitle = OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim().lowercase() }
        val primaryArtist = OriginalTrackMatcher.extractPrimaryArtist(artist).lowercase()
        return "q:$cleanTitle|$primaryArtist|$quality"
    }

    private fun isFresh(stream: PlayableStream): Boolean =
        System.currentTimeMillis() < stream.expiresAtMs - 120_000L

    suspend fun searchSongs(query: String, limit: Int = 20): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        runCatching {
            val direct = fetchSaavnSearchWithSubtitle(trimmed, limit)
            val parsed = if (direct.isNotEmpty()) {
                direct
            } else {
                val cleaned = OriginalTrackMatcher.normalizeTitle(trimmed)
                if (cleaned.isNotBlank() && !cleaned.equals(trimmed, ignoreCase = true)) {
                    fetchSaavnSearchWithSubtitle(cleaned, limit)
                } else {
                    emptyList()
                }
            }
            parsed
                .filterNot { (track, subtitle) ->
                    OriginalTrackMatcher.isUnwantedVariant(
                        candidateTitle = track.title,
                        candidateArtist = track.artistText,
                        targetTitle = trimmed,
                        candidateAlbum = track.albumTitle,
                        candidateSubtitle = subtitle,
                    )
                }
                .map { it.first }
        }.getOrDefault(emptyList())
    }

    private fun fetchSaavnSearch(q: String, limit: Int): List<Track> =
        fetchSaavnSearchWithSubtitle(q, limit).map { it.first }

    private fun fetchSaavnSearchWithSubtitle(q: String, limit: Int): List<Pair<Track, String>> {
        val encoded = URLEncoder.encode(q, "UTF-8")
        val url = "$BASE?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=$limit&p=1&q=$encoded"
        val root = getJson(url) ?: return emptyList()
        return parseSongArrayWithSubtitle(root.optJSONArray("results"))
    }

    suspend fun trendingShelves(): List<Shelf> = withContext(Dispatchers.IO) {
        runCatching {
            val hindiUrl = "$BASE?__call=content.getTrending&_format=json&_marker=0&api_version=4&ctx=web6dot0&entity_type=song&entity_language=hindi"
            val englishUrl = "$BASE?__call=content.getTrending&_format=json&_marker=0&api_version=4&ctx=web6dot0&entity_type=song&entity_language=english"
            val shelves = mutableListOf<Shelf>()

            val hindi = parseSongArray(getJsonArray(hindiUrl)).take(14)
            if (hindi.isNotEmpty()) {
                shelves.add(
                    Shelf(
                        id = "saavn_trending_hindi",
                        title = "Trending · JioSaavn India",
                        strapline = "320 KBPS · HINDI & BOLLYWOOD",
                        items = hindi.map { ShelfItem.SongItem(it) },
                        style = ShelfStyle.CARDS,
                    ),
                )
            }

            val global = parseSongArray(getJsonArray(englishUrl)).take(14)
            if (global.isNotEmpty()) {
                shelves.add(
                    Shelf(
                        id = "saavn_trending_global",
                        title = "Global Hits · JioSaavn",
                        strapline = "320 KBPS · TOP CHARTS",
                        items = global.map { ShelfItem.SongItem(it) },
                        style = ShelfStyle.CARDS,
                    ),
                )
            }
            shelves
        }.getOrDefault(emptyList())
    }

    suspend fun recommendations(trackId: String): List<Track> = withContext(Dispatchers.IO) {
        val rawId = trackId.removePrefix(ID_PREFIX)
        if (rawId.isBlank()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(rawId, "UTF-8")
            val url = "$BASE?__call=reco.getreco&_format=json&_marker=0&api_version=4&ctx=web6dot0&pid=$encoded"
            parseSongArray(getJsonArray(url)).take(18)
        }.getOrDefault(emptyList())
    }

    suspend fun recommendationsByQuery(title: String, artist: String): List<Track> = withContext(Dispatchers.IO) {
        val cleanTitle = OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim() }
        val primaryArtist = OriginalTrackMatcher.extractPrimaryArtist(artist)
        val query = listOf(cleanTitle, primaryArtist)
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
            .joinToString(" ")
            .trim()
        if (query.isBlank()) return@withContext emptyList()
        val hits = searchSongs(query, limit = 8)
        val best = OriginalTrackMatcher.pickBestOriginal(hits, title, artist) ?: hits.firstOrNull() ?: return@withContext emptyList()
        recommendations(best.id)
    }

    suspend fun resolveStream(
        trackId: String,
        dataSaver: Boolean = false,
        bypassCache: Boolean = false,
        audioQuality: String = "high",
    ): PlayableStream? =
        withContext(Dispatchers.IO) {
            val rawId = trackId.removePrefix(ID_PREFIX)
            val quality = effectiveQuality(dataSaver, audioQuality)
            val cacheKey = "id:$rawId:$quality"
            if (bypassCache) {
                encryptedUrlCache.remove(rawId)
                directUrlsCache.remove(rawId)
                synchronized(streamLruCache) { streamLruCache.remove(cacheKey) }
            } else {
                synchronized(streamLruCache) { streamLruCache.get(cacheKey) }
                    ?.takeIf(::isFresh)
                    ?.let { return@withContext it }
            }

            var encrypted = if (bypassCache) null else encryptedUrlCache[rawId]
            var directCandidates = if (bypassCache) null else directUrlsCache[rawId]
            if (encrypted.isNullOrBlank() && directCandidates.isNullOrEmpty()) {
                fetchSongMediaInfo(rawId)
                encrypted = encryptedUrlCache[rawId]
                directCandidates = directUrlsCache[rawId]
            }
            val has320 = has320Cache[rawId] ?: true
            val resolved = (!encrypted.isNullOrBlank()).let { hasEnc ->
                if (hasEnc) decryptAndVerifyMediaUrl(encrypted!!, quality, has320) else null
            } ?: selectDirectMediaUrl(directCandidates.orEmpty(), quality)
                ?: return@withContext null

            val (streamUrl, kbps) = resolved
            PlayableStream(
                url = streamUrl,
                mimeType = "audio/mp4",
                codec = "mp4a.40.2",
                bitrateBps = kbps * 1000,
                sampleRateHz = 44_100,
                headers = mapOf("User-Agent" to UA),
                expiresAtMs = System.currentTimeMillis() + 3_600_000L,
                isLocal = false,
                cacheKey = "saavn:$rawId:$kbps",
                resolvedSource = SourceOrigin.SAAVN,
            ).also { stream ->
                synchronized(streamLruCache) { streamLruCache.put(cacheKey, stream) }
            }
        }

    /**
     * Strict cross-platform lookup: resolves 320kbps/160kbps/96kbps direct CDN streams from JioSaavn
     * ONLY when a candidate passes strict original-vocal verification (no instrumental/BGM/karaoke/
     * cover/slowed/reverb/lofi/status/dialogue, meaningful title overlap, primary artist or verified
     * album/soundtrack match, and duration within ±25s when known). Returns null otherwise.
     */
    suspend fun resolveByQuery(
        title: String,
        artist: String,
        durationMs: Long = 0L,
        dataSaver: Boolean = false,
        bypassCache: Boolean = false,
        audioQuality: String = "high",
        targetAlbum: String? = null,
    ): PlayableStream? = withContext(Dispatchers.IO) {
        val quality = effectiveQuality(dataSaver, audioQuality)
        val qKey = queryCacheKey(title, artist, quality)
        if (bypassCache) {
            synchronized(queryStreamLruCache) { queryStreamLruCache.remove(qKey) }
        } else {
            synchronized(queryStreamLruCache) { queryStreamLruCache.get(qKey) }
                ?.takeIf(::isFresh)
                ?.let { return@withContext it }
        }

        val cleanTitle = OriginalTrackMatcher.normalizeTitle(title).ifBlank { title.trim() }
        val primaryArtist = OriginalTrackMatcher.extractPrimaryArtist(artist)
        val queryWithArtist = listOf(cleanTitle, primaryArtist)
            .filter { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) && !it.equals("YouTube", ignoreCase = true) }
            .joinToString(" ")
            .trim()
        if (queryWithArtist.isBlank()) return@withContext null

        val primaryHits = fetchSaavnSearchWithSubtitle(queryWithArtist, limit = 15)
            .filterNot { (cand, sub) ->
                OriginalTrackMatcher.isUnwantedVariant(
                    candidateTitle = cand.title,
                    candidateArtist = cand.artistText,
                    targetTitle = title,
                    candidateAlbum = cand.albumTitle,
                    candidateSubtitle = sub,
                )
            }
            .map { it.first }
        var ranked = OriginalTrackMatcher.rankOriginals(
            candidates = primaryHits,
            targetTitle = title,
            targetArtist = artist,
            targetDurationMs = durationMs,
            targetAlbum = targetAlbum,
        )

        // If title + primaryArtist had zero verified hits (e.g., film/romanization spelling difference),
        // also inspect clean title hits — STILL subject to strict OriginalTrackMatcher verification.
        if (ranked.isEmpty() && cleanTitle.isNotBlank() && !cleanTitle.equals(queryWithArtist, ignoreCase = true)) {
            val titleHits = fetchSaavnSearchWithSubtitle(cleanTitle, limit = 15)
                .filterNot { (cand, sub) ->
                    OriginalTrackMatcher.isUnwantedVariant(
                        candidateTitle = cand.title,
                        candidateArtist = cand.artistText,
                        targetTitle = title,
                        candidateAlbum = cand.albumTitle,
                        candidateSubtitle = sub,
                    )
                }
                .map { it.first }
            val combined = (primaryHits + titleHits).distinctBy { it.id }
            ranked = OriginalTrackMatcher.rankOriginals(
                candidates = combined,
                targetTitle = title,
                targetArtist = artist,
                targetDurationMs = durationMs,
                targetAlbum = targetAlbum,
            )
        }

        for (candidate in ranked.take(3)) {
            resolveStream(
                trackId = candidate.id,
                dataSaver = dataSaver,
                bypassCache = bypassCache,
                audioQuality = quality,
            )?.let { stream ->
                synchronized(queryStreamLruCache) { queryStreamLruCache.put(qKey, stream) }
                return@withContext stream
            }
        }
        null
    }

    private fun fetchSongMediaInfo(rawId: String) {
        runCatching {
            val encoded = URLEncoder.encode(rawId, "UTF-8")
            val url = "$BASE?__call=song.getDetails&_format=json&_marker=0&api_version=4&ctx=web6dot0&pids=$encoded"
            val root = getJson(url) ?: return@runCatching
            val songsArr = root.optJSONArray("songs")
            val songObj = songsArr?.optJSONObject(0) ?: root.optJSONObject(rawId) ?: return@runCatching
            cacheMediaFieldsFromJson(rawId, songObj, songObj.optJSONObject("more_info"))
        }
    }

    private fun cacheMediaFieldsFromJson(rawId: String, songObj: JSONObject, more: JSONObject?) {
        val flag320 = more?.optString("320kbps")?.ifBlank { null } ?: songObj.optString("320kbps").ifBlank { null }
        if (flag320 != null) {
            has320Cache[rawId] = flag320.equals("true", ignoreCase = true)
        }
        val enc = more?.optString("encrypted_media_url")?.takeIf { it.isNotBlank() }
            ?: songObj.optString("encrypted_media_url").takeIf { it.isNotBlank() }
        if (enc != null) {
            encryptedUrlCache[rawId] = enc
        }
        val directList = extractDirectDownloadUrls(songObj, more)
        if (directList.isNotEmpty()) {
            directUrlsCache[rawId] = directList
        }
    }

    private fun extractDirectDownloadUrls(songObj: JSONObject, more: JSONObject?): List<Pair<Int, String>> {
        val out = mutableListOf<Pair<Int, String>>()
        fun addUrl(url: String?, kbpsHint: Int = 0) {
            val normalized = url?.trim()?.replace("http://", "https://").orEmpty()
            if (!normalized.startsWith("https://")) return
            val kbps = when {
                kbpsHint > 0 -> kbpsHint
                normalized.contains("_320") -> 320
                normalized.contains("_160") -> 160
                normalized.contains("_96") -> 96
                else -> 160
            }
            out.add(kbps to normalized)
        }

        val dlArr = songObj.optJSONArray("downloadUrl") ?: more?.optJSONArray("downloadUrl")
        if (dlArr != null) {
            for (i in 0 until dlArr.length()) {
                val item = dlArr.optJSONObject(i)
                if (item != null) {
                    val q = item.optString("quality").filter { it.isDigit() }.toIntOrNull() ?: 0
                    val u = item.optString("url").ifBlank { item.optString("link") }
                    addUrl(u, q)
                } else {
                    addUrl(dlArr.optString(i))
                }
            }
        }
        addUrl(songObj.optString("downloadUrl").takeIf { it.startsWith("http") })
        addUrl(more?.optString("downloadUrl")?.takeIf { it.startsWith("http") })
        addUrl(songObj.optString("media_url").takeIf { it.startsWith("http") })
        addUrl(more?.optString("media_url")?.takeIf { it.startsWith("http") })
        addUrl(songObj.optString("vlink").takeIf { it.startsWith("http") })
        addUrl(more?.optString("vlink")?.takeIf { it.startsWith("http") })
        return out.distinctBy { it.second }
    }

    private fun selectDirectMediaUrl(candidates: List<Pair<Int, String>>, quality: String): Pair<String, Int>? {
        if (candidates.isEmpty()) return null
        val ordered = when (quality) {
            "low" -> candidates.sortedWith(compareBy<Pair<Int, String>> { it.first > 115 }.thenBy { it.first })
            "balanced" -> candidates.sortedWith(compareBy<Pair<Int, String>> { it.first !in 110..210 }.thenByDescending { it.first })
            else -> candidates.sortedByDescending { it.first }
        }
        for ((kbps, url) in ordered) {
            if (probeUrl(url)) return url to kbps
        }
        val fallback = ordered.first()
        return fallback.second to fallback.first
    }

    private fun parseSongArray(arr: JSONArray?): List<Track> =
        parseSongArrayWithSubtitle(arr).map { it.first }

    private fun parseSongArrayWithSubtitle(arr: JSONArray?): List<Pair<Track, String>> {
        if (arr == null) return emptyList()
        val out = mutableListOf<Pair<Track, String>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseSong(obj)?.let { track ->
                val more = obj.optJSONObject("more_info")
                val sub = unescapeHtml(
                    obj.optString("subtitle")
                        .ifBlank { more?.optString("label").orEmpty() },
                )
                out.add(track to sub)
            }
        }
        return out
    }

    private fun parseSong(obj: JSONObject): Track? {
        val rawId = obj.optString("id").trim()
        val title = unescapeHtml(obj.optString("title").ifBlank { obj.optString("song") })
        if (rawId.isBlank() || title.isBlank()) return null

        val more = obj.optJSONObject("more_info")
        cacheMediaFieldsFromJson(rawId, obj, more)

        val artists = extractArtists(obj, more)
        val albumTitle = unescapeHtml(more?.optString("album").orEmpty().ifBlank { obj.optString("album") })
            .takeIf { it.isNotBlank() }
        val durationSec = more?.optString("duration")?.toLongOrNull()
            ?: obj.optString("duration").toLongOrNull()
            ?: 0L
        val art = obj.optString("image")
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
            .replace("http://", "https://")
            .takeIf { it.isNotBlank() }
        val explicit = obj.optString("explicit_content") == "1"
        val languageHint = obj.optString("language").ifBlank { more?.optString("language").orEmpty() }.takeIf { it.isNotBlank() }
        val yearHint = obj.optString("year").toIntOrNull()
            ?: more?.optString("release_date")?.take(4)?.toIntOrNull()
        val subtitleHint = unescapeHtml(obj.optString("subtitle").ifBlank { more?.optString("label").orEmpty() })
            .takeIf { it.isNotBlank() }
        val fullId = "$ID_PREFIX$rawId"
        com.example.player.SmartRadioEngine.recordMetadata(
            trackId = fullId,
            language = languageHint,
            year = yearHint,
            subtitle = subtitleHint,
        )

        return Track(
            id = fullId,
            title = title,
            artists = artists,
            albumTitle = albumTitle,
            artworkUrl = art,
            durationMs = durationSec * 1000L,
            source = SourceOrigin.SAAVN,
            isExplicit = explicit,
        )
    }

    private fun extractArtists(obj: JSONObject, more: JSONObject?): List<ArtistRef> {
        val list = mutableListOf<ArtistRef>()
        val primary = more?.optJSONObject("artistMap")?.optJSONArray("primary_artists")
        if (primary != null) {
            for (i in 0 until primary.length()) {
                val a = primary.optJSONObject(i) ?: continue
                val n = unescapeHtml(a.optString("name"))
                if (n.isNotBlank()) list.add(ArtistRef(id = null, name = n))
            }
        }
        if (list.isEmpty()) {
            val rawSubtitle = unescapeHtml(
                obj.optString("subtitle")
                    .ifBlank { more?.optString("singers").orEmpty() }
                    .ifBlank { obj.optString("primary_artists") },
            )
            val cleaned = rawSubtitle.substringBefore(" - ").trim()
            if (cleaned.isNotBlank()) {
                cleaned.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(3).forEach {
                    list.add(ArtistRef(id = null, name = it))
                }
            }
        }
        return list.ifEmpty { listOf(ArtistRef(name = "JioSaavn")) }
    }

    private fun decryptAndVerifyMediaUrl(
        encrypted: String,
        quality: String,
        has320: Boolean,
    ): Pair<String, Int>? = runCatching {
        val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec)
        val decoded = Base64.decode(encrypted.trim(), Base64.DEFAULT)
        val plain = String(cipher.doFinal(decoded), Charsets.UTF_8)
            .trim()
            .replace("http://", "https://")
        if (plain.isBlank()) return@runCatching null

        fun withSuffix(suffix: String): String = plain
            .replace("_96_p.mp4", suffix)
            .replace("_96.mp4", suffix)
            .replace("_160.mp4", suffix)
            .replace("_320.mp4", suffix)

        val candidates = buildList {
            when (quality) {
                "low" -> {
                    add(withSuffix("_96.mp4") to 96)
                    add(withSuffix("_160.mp4") to 160)
                    add(plain to 96)
                }
                "balanced" -> {
                    add(withSuffix("_160.mp4") to 160)
                    add(withSuffix("_96.mp4") to 96)
                    if (has320) add(withSuffix("_320.mp4") to 320)
                    add(plain to 160)
                }
                else -> {
                    if (has320) add(withSuffix("_320.mp4") to 320)
                    add(withSuffix("_160.mp4") to 160)
                    add(withSuffix("_96.mp4") to 96)
                    add(plain to 96)
                }
            }
        }.distinctBy { it.first }

        for (cand in candidates) {
            if (probeUrl(cand.first)) return@runCatching cand
        }
        candidates.firstOrNull()
    }.getOrNull()

    private fun probeUrl(url: String): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Range", "bytes=0-1023")
            .get()
            .build()
        probeClient.newCall(req).execute().use { resp -> resp.isSuccessful }
    }.getOrDefault(false)

    private fun getJson(url: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string()?.trim().orEmpty()
            if (raw.startsWith("{")) JSONObject(raw) else null
        }
    }

    private fun getJsonArray(url: String): JSONArray? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string()?.trim().orEmpty()
            when {
                raw.startsWith("[") -> JSONArray(raw)
                raw.startsWith("{") -> JSONObject(raw).optJSONArray("results")
                else -> null
            }
        }
    }

    private fun unescapeHtml(text: String): String = text
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()

    companion object {
        const val ID_PREFIX = "saavn_"
        private const val STREAM_CACHE_SIZE = 160
        private const val BASE = "https://www.jiosaavn.com/api.php"
        private const val DES_KEY = "38346591"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
