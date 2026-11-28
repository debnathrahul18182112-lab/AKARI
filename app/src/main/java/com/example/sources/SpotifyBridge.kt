package com.example.sources

import com.example.model.SearchFilter
import com.example.model.ShelfItem
import com.example.model.Track
import com.example.ytmusic.YtMusicClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

enum class SpotifyLinkKind(val pathSegment: String) {
    TRACK("track"),
    PLAYLIST("playlist"),
    ALBUM("album"),
    ARTIST("artist"),
}

data class SpotifyLinkRef(
    val kind: SpotifyLinkKind,
    val id: String,
    val canonicalUrl: String,
    val platform: String = "Spotify",
)

data class SpotifyTrackSeed(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
)

data class SpotifyImportResult(
    val ref: SpotifyLinkRef,
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val matchedTracks: List<Track>,
    val totalSeeds: Int,
)

/**
 * Universal Free Music Link Bridge (zero login, zero API key).
 *
 * Accepts links copied or shared from Brave / browser across:
 *   - Spotify (open.spotify.com, spotify.link, spotify:)
 *   - YouTube & YouTube Music (music.youtube.com, youtube.com, youtu.be)
 *   - JioSaavn (jiosaavn.com)
 *   - Amazon Music (music.amazon.com, music.amazon.in, music.amazon.*)
 *   - Gaana (gaana.com)
 *
 * Extracts public track/playlist metadata and matches every song to a free
 * playable stream across YouTube Music AND JioSaavn 320 kbps.
 */
class SpotifyBridge(
    private val http: OkHttpClient,
    private val ytMusicClient: YtMusicClient,
    private val saavnClient: SaavnClient? = null,
) {
    fun containsSpotifyLink(input: String): Boolean {
        val text = input.trim()
        return text.contains("open.spotify.com/", ignoreCase = true) ||
            text.contains("play.spotify.com/", ignoreCase = true) ||
            text.contains("spotify.link/", ignoreCase = true) ||
            text.contains("spotify.app.link/", ignoreCase = true) ||
            text.contains("music.youtube.com/", ignoreCase = true) ||
            text.contains("youtu.be/", ignoreCase = true) ||
            text.contains("youtube.com/watch", ignoreCase = true) ||
            text.contains("jiosaavn.com/", ignoreCase = true) ||
            text.contains("music.amazon.", ignoreCase = true) ||
            text.contains("gaana.com/", ignoreCase = true) ||
            SPOTIFY_URI_REGEX.containsMatchIn(text)
    }

    suspend fun importLink(
        rawInput: String,
        onProgress: (status: String, matched: Int, total: Int) -> Unit = { _, _, _ -> },
    ): SpotifyImportResult? = withContext(Dispatchers.IO) {
        onProgress("Reading music link…", 0, 0)
        val trimmed = rawInput.trim()

        // 1. Direct YouTube / YouTube Music link
        YT_VIDEO_REGEX.find(trimmed)?.let { m ->
            val videoId = m.groupValues[1]
            onProgress("Loading YouTube Music track…", 0, 1)
            val fetched = ytMusicClient.search(videoId, SearchFilter.SONGS)
                .shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }
                .firstOrNull()
                ?: ytMusicClient.upNextRadio(videoId).firstOrNull()
            if (fetched != null) {
                return@withContext SpotifyImportResult(
                    ref = SpotifyLinkRef(SpotifyLinkKind.TRACK, videoId, "https://music.youtube.com/watch?v=$videoId", "YouTube Music"),
                    title = fetched.title,
                    subtitle = fetched.artistText,
                    artworkUrl = fetched.artworkUrl,
                    matchedTracks = listOf(fetched),
                    totalSeeds = 1,
                )
            }
        }

        // 2. Spotify link
        val spotifyRef = parseOrResolveSpotifyLink(trimmed)
        if (spotifyRef != null) {
            onProgress("Fetching Spotify tracklist…", 0, 0)
            val extracted = fetchFromSpotifyEmbed(spotifyRef)
                ?: fetchFromOEmbedFallback(spotifyRef)
                ?: return@withContext null
            return@withContext matchExtractedSeeds(spotifyRef, extracted, onProgress)
        }

        // 3. JioSaavn / Amazon Music / Gaana link via public OG metadata
        val webUrl = ANY_MUSIC_URL_REGEX.find(trimmed)?.value ?: return@withContext null
        val platform = when {
            webUrl.contains("jiosaavn.com", true) -> "JioSaavn"
            webUrl.contains("music.amazon.", true) -> "Amazon Music"
            webUrl.contains("gaana.com", true) -> "Gaana"
            else -> "Music Link"
        }
        onProgress("Reading $platform link…", 0, 0)
        val extracted = fetchFromPublicOgPage(webUrl, platform) ?: return@withContext null
        val kind = if (webUrl.contains("/playlist", true) || webUrl.contains("/album", true)) {
            SpotifyLinkKind.PLAYLIST
        } else {
            SpotifyLinkKind.TRACK
        }
        val ref = SpotifyLinkRef(
            kind = kind,
            id = webUrl.hashCode().toUInt().toString(16),
            canonicalUrl = webUrl,
            platform = platform,
        )
        matchExtractedSeeds(ref, extracted, onProgress)
    }

    private suspend fun matchExtractedSeeds(
        ref: SpotifyLinkRef,
        extracted: ExtractedLinkData,
        onProgress: (status: String, matched: Int, total: Int) -> Unit,
    ): SpotifyImportResult? {
        if (extracted.seeds.isEmpty()) return null
        val total = extracted.seeds.size
        val matched = mutableListOf<Track>()
        val chunks = extracted.seeds.chunked(4)
        var processed = 0
        for (chunk in chunks) {
            val batch = coroutineScope {
                chunk.map { seed ->
                    async(Dispatchers.IO) { matchTrackAcrossSources(seed) }
                }.awaitAll()
            }
            for (t in batch) {
                processed++
                if (t != null) matched.add(t)
                onProgress("Matching songs ($processed / $total)…", matched.size, total)
            }
        }

        val deduped = matched.distinctBy { it.id }
        return SpotifyImportResult(
            ref = ref,
            title = extracted.title.ifBlank { "${ref.platform} Import" },
            subtitle = extracted.subtitle.ifBlank {
                "${deduped.size} of $total songs matched from ${ref.platform}"
            },
            artworkUrl = extracted.artworkUrl ?: deduped.firstOrNull()?.artworkUrl,
            matchedTracks = deduped,
            totalSeeds = total,
        )
    }

    private fun parseOrResolveSpotifyLink(rawInput: String): SpotifyLinkRef? {
        val trimmed = rawInput.trim()

        SPOTIFY_URI_REGEX.find(trimmed)?.let { m ->
            val kind = kindFromString(m.groupValues[1]) ?: return null
            val id = m.groupValues[2]
            return SpotifyLinkRef(kind, id, "https://open.spotify.com/${kind.pathSegment}/$id")
        }

        SPOTIFY_URL_REGEX.find(trimmed)?.let { m ->
            val kind = kindFromString(m.groupValues[1]) ?: return null
            val id = m.groupValues[2]
            return SpotifyLinkRef(kind, id, "https://open.spotify.com/${kind.pathSegment}/$id")
        }

        SHORT_URL_REGEX.find(trimmed)?.value?.let { shortUrl ->
            val finalUrl = resolveRedirect(shortUrl) ?: return null
            SPOTIFY_URL_REGEX.find(finalUrl)?.let { m ->
                val kind = kindFromString(m.groupValues[1]) ?: return null
                val id = m.groupValues[2]
                return SpotifyLinkRef(kind, id, "https://open.spotify.com/${kind.pathSegment}/$id")
            }
        }

        return null
    }

    private fun resolveRedirect(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            resp.request.url.toString()
        }
    }.getOrNull()

    private data class ExtractedLinkData(
        val title: String,
        val subtitle: String,
        val artworkUrl: String?,
        val seeds: List<SpotifyTrackSeed>,
    )

    private fun fetchFromSpotifyEmbed(ref: SpotifyLinkRef): ExtractedLinkData? = runCatching {
        val embedUrl = "https://open.spotify.com/embed/${ref.kind.pathSegment}/${ref.id}"
        val req = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .get()
            .build()
        val html = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string().orEmpty()
        }
        val match = NEXT_DATA_REGEX.find(html) ?: return null
        val json = JSONObject(match.groupValues[1])
        val entity = json
            .optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")
            ?: return null

        val name = entity.optString("name").ifBlank { entity.optString("title") }
        val subtitle = entity.optString("subtitle")
        val art = extractArtwork(entity)
        val seeds = mutableListOf<SpotifyTrackSeed>()

        if (ref.kind == SpotifyLinkKind.TRACK) {
            val artists = extractArtistNames(entity.optJSONArray("artists")).ifBlank { subtitle }
            val duration = entity.optLong("duration", 0L)
            if (name.isNotBlank()) {
                seeds.add(SpotifyTrackSeed(title = name, artist = artists, durationMs = duration))
            }
        } else {
            val trackList = entity.optJSONArray("trackList")
            if (trackList != null) {
                for (i in 0 until trackList.length()) {
                    val item = trackList.optJSONObject(i) ?: continue
                    val tTitle = item.optString("title").ifBlank { item.optString("name") }
                    val tArtist = item.optString("subtitle")
                        .ifBlank { extractArtistNames(item.optJSONArray("artists")) }
                        .replace("\u00A0", " ")
                    val tDur = item.optLong("duration", 0L)
                    if (tTitle.isNotBlank()) {
                        seeds.add(SpotifyTrackSeed(title = tTitle, artist = tArtist, durationMs = tDur))
                    }
                }
            }
        }

        if (seeds.isEmpty()) return null
        ExtractedLinkData(name, subtitle, art, seeds)
    }.getOrNull()

    private fun fetchFromOEmbedFallback(ref: SpotifyLinkRef): ExtractedLinkData? = runCatching {
        val encoded = URLEncoder.encode(ref.canonicalUrl, "UTF-8")
        val oembedReq = Request.Builder()
            .url("https://open.spotify.com/oembed?url=$encoded")
            .header("User-Agent", BROWSER_UA)
            .get()
            .build()
        var title = ""
        var artwork: String? = null
        http.newCall(oembedReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val obj = JSONObject(resp.body?.string().orEmpty())
                title = obj.optString("title")
                artwork = obj.optString("thumbnail_url").takeIf { it.isNotBlank() }
            }
        }

        var artist = ""
        val pageReq = Request.Builder()
            .url(ref.canonicalUrl)
            .header("User-Agent", BROWSER_UA)
            .get()
            .build()
        http.newCall(pageReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val html = resp.body?.string().orEmpty()
                if (title.isBlank()) {
                    title = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
                }
                val desc = OG_DESC_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
                if (desc.isNotBlank()) {
                    artist = desc.substringBefore("·").substringBefore("•").trim()
                }
            }
        }

        if (title.isBlank()) return null
        ExtractedLinkData(title, artist, artwork, listOf(SpotifyTrackSeed(title, artist)))
    }.getOrNull()

    private fun fetchFromPublicOgPage(url: String, platform: String): ExtractedLinkData? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml")
            .get()
            .build()
        val html = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string().orEmpty()
        }
        val rawTitle = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
            .replace(" - JioSaavn", "", ignoreCase = true)
            .replace(" | JioSaavn", "", ignoreCase = true)
            .replace(" on Amazon Music", "", ignoreCase = true)
            .replace(" - Amazon Music", "", ignoreCase = true)
            .replace(" - Gaana.com", "", ignoreCase = true)
            .replace(" MP3 Song", "", ignoreCase = true)
            .replace(" Song Download", "", ignoreCase = true)
            .trim()
        val desc = OG_DESC_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val img = OG_IMAGE_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        if (rawTitle.isBlank()) return null

        val artistHint = desc.substringAfter("by ", "")
            .substringBefore(".")
            .substringBefore(" on ")
            .trim()
        ExtractedLinkData(
            title = rawTitle,
            subtitle = artistHint.ifBlank { platform },
            artworkUrl = img,
            seeds = listOf(SpotifyTrackSeed(title = rawTitle, artist = artistHint)),
        )
    }.getOrNull()

    private suspend fun matchTrackAcrossSources(seed: SpotifyTrackSeed): Track? {
        val query = listOf(seed.title, seed.artist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (query.isBlank()) return null

        // 1. Try YouTube Music first
        val songsTracks = ytMusicClient.search(query, SearchFilter.SONGS)
            .shelves
            .flatMap { it.items }
            .filterIsInstance<ShelfItem.SongItem>()
            .map { it.track }
        val ytCandidates = if (songsTracks.isNotEmpty()) {
            songsTracks
        } else {
            ytMusicClient.search(query, SearchFilter.ALL)
                .shelves
                .flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }
        }
        val ytBest = pickBestCandidate(ytCandidates, seed)
        if (ytBest != null) return ytBest

        // 2. Fallback to JioSaavn 320 kbps if YouTube Music had no match
        val saavnCandidates = saavnClient?.searchSongs(query, limit = 6).orEmpty()
        return pickBestCandidate(saavnCandidates, seed)
    }

    private fun pickBestCandidate(candidates: List<Track>, seed: SpotifyTrackSeed): Track? {
        if (candidates.isEmpty()) return null
        if (seed.durationMs > 0L) {
            return candidates.take(5).minByOrNull { t ->
                val durDiff = if (t.durationMs > 0L) kotlin.math.abs(t.durationMs - seed.durationMs) else 30_000L
                val titlePenalty = if (t.title.contains(seed.title, ignoreCase = true) ||
                    seed.title.contains(t.title, ignoreCase = true)
                ) 0L else 25_000L
                durDiff + titlePenalty
            }
        }
        return candidates.firstOrNull()
    }

    private fun extractArtistNames(array: JSONArray?): String {
        if (array == null) return ""
        val names = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val n = array.optJSONObject(i)?.optString("name").orEmpty()
            if (n.isNotBlank()) names.add(n)
        }
        return names.joinToString(", ")
    }

    private fun extractArtwork(entity: JSONObject): String? {
        val visual = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
        if (visual != null && visual.length() > 0) {
            val url = visual.optJSONObject(0)?.optString("url")
            if (!url.isNullOrBlank()) return url
        }
        val cover = entity.optJSONObject("coverArt")?.optJSONArray("sources")
        if (cover != null && cover.length() > 0) {
            val url = cover.optJSONObject(0)?.optString("url")
            if (!url.isNullOrBlank()) return url
        }
        return null
    }

    private fun kindFromString(raw: String): SpotifyLinkKind? = when (raw.lowercase()) {
        "track" -> SpotifyLinkKind.TRACK
        "playlist" -> SpotifyLinkKind.PLAYLIST
        "album" -> SpotifyLinkKind.ALBUM
        "artist" -> SpotifyLinkKind.ARTIST
        else -> null
    }

    private companion object {
        const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        val SPOTIFY_URL_REGEX = Regex(
            """https?://(?:open|play)\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?(track|playlist|album|artist)/([A-Za-z0-9]+)""",
            RegexOption.IGNORE_CASE,
        )
        val SPOTIFY_URI_REGEX = Regex(
            """spotify:(track|playlist|album|artist):([A-Za-z0-9]+)""",
            RegexOption.IGNORE_CASE,
        )
        val SHORT_URL_REGEX = Regex(
            """https?://(?:spotify\.link|spotify\.app\.link)/[A-Za-z0-9_-]+""",
            RegexOption.IGNORE_CASE,
        )
        val YT_VIDEO_REGEX = Regex(
            """(?:music\.youtube\.com/watch\?v=|youtube\.com/watch\?v=|youtu\.be/)([A-Za-z0-9_-]{11})""",
            RegexOption.IGNORE_CASE,
        )
        val ANY_MUSIC_URL_REGEX = Regex(
            """https?://[^\s"'<>]+""",
            RegexOption.IGNORE_CASE,
        )
        val NEXT_DATA_REGEX = Regex(
            """<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val OG_TITLE_REGEX = Regex("""<meta[^>]*property="og:title"[^>]*content="([^"]+)"""")
        val OG_DESC_REGEX = Regex("""<meta[^>]*property="og:description"[^>]*content="([^"]+)"""")
        val OG_IMAGE_REGEX = Regex("""<meta[^>]*property="og:image"[^>]*content="([^"]+)"""")
    }
}
