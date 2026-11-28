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
 * Zero-login, zero-API-key Spotify Link Bridge.
 *
 * Accepts any Spotify track, playlist, album, or artist link copied/shared from Brave
 * or Spotify (including `spotify.link` short links and `spotify:` URIs), extracts the
 * public track metadata via Spotify's embed/oEmbed pages, and matches every song to a
 * free playable YouTube Music stream via [YtMusicClient].
 */
class SpotifyBridge(
    private val http: OkHttpClient,
    private val ytMusicClient: YtMusicClient,
) {
    fun containsSpotifyLink(input: String): Boolean {
        val text = input.trim()
        return text.contains("open.spotify.com/", ignoreCase = true) ||
            text.contains("play.spotify.com/", ignoreCase = true) ||
            text.contains("spotify.link/", ignoreCase = true) ||
            text.contains("spotify.app.link/", ignoreCase = true) ||
            SPOTIFY_URI_REGEX.containsMatchIn(text)
    }

    suspend fun importLink(
        rawInput: String,
        onProgress: (status: String, matched: Int, total: Int) -> Unit = { _, _, _ -> },
    ): SpotifyImportResult? = withContext(Dispatchers.IO) {
        onProgress("Reading Spotify link…", 0, 0)
        val ref = parseOrResolveLink(rawInput) ?: return@withContext null

        onProgress("Fetching Spotify tracklist…", 0, 0)
        val extracted = fetchFromEmbed(ref) ?: fetchFromOEmbedFallback(ref) ?: return@withContext null
        if (extracted.seeds.isEmpty()) return@withContext null

        val total = extracted.seeds.size
        val matched = mutableListOf<Track>()

        // Match in small concurrent chunks of 4 for fast, gentle resolution
        val chunks = extracted.seeds.chunked(4)
        var processed = 0
        for (chunk in chunks) {
            val batch = coroutineScope {
                chunk.map { seed ->
                    async(Dispatchers.IO) { matchTrack(seed) }
                }.awaitAll()
            }
            for (t in batch) {
                processed++
                if (t != null) matched.add(t)
                onProgress("Matching songs ($processed / $total)…", matched.size, total)
            }
        }

        val deduped = matched.distinctBy { it.id }
        SpotifyImportResult(
            ref = ref,
            title = extracted.title.ifBlank { "Spotify Import" },
            subtitle = extracted.subtitle.ifBlank {
                "${deduped.size} of $total songs matched from Spotify"
            },
            artworkUrl = extracted.artworkUrl ?: deduped.firstOrNull()?.artworkUrl,
            matchedTracks = deduped,
            totalSeeds = total,
        )
    }

    private fun parseOrResolveLink(rawInput: String): SpotifyLinkRef? {
        val trimmed = rawInput.trim()

        // 1. Direct spotify:track:xxxx URI
        SPOTIFY_URI_REGEX.find(trimmed)?.let { m ->
            val kind = kindFromString(m.groupValues[1]) ?: return null
            val id = m.groupValues[2]
            return SpotifyLinkRef(kind, id, "https://open.spotify.com/${kind.pathSegment}/$id")
        }

        // 2. Direct open.spotify.com / play.spotify.com URL anywhere in shared text
        SPOTIFY_URL_REGEX.find(trimmed)?.let { m ->
            val kind = kindFromString(m.groupValues[1]) ?: return null
            val id = m.groupValues[2]
            return SpotifyLinkRef(kind, id, "https://open.spotify.com/${kind.pathSegment}/$id")
        }

        // 3. Short link (spotify.link / spotify.app.link) — follow redirect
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

    private data class ExtractedSpotify(
        val title: String,
        val subtitle: String,
        val artworkUrl: String?,
        val seeds: List<SpotifyTrackSeed>,
    )

    private fun fetchFromEmbed(ref: SpotifyLinkRef): ExtractedSpotify? = runCatching {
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
            val artists = extractArtistNames(entity.optJSONArray("artists"))
                .ifBlank { subtitle }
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
        ExtractedSpotify(
            title = name,
            subtitle = subtitle,
            artworkUrl = art,
            seeds = seeds,
        )
    }.getOrNull()

    private fun fetchFromOEmbedFallback(ref: SpotifyLinkRef): ExtractedSpotify? = runCatching {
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
        ExtractedSpotify(
            title = title,
            subtitle = artist,
            artworkUrl = artwork,
            seeds = listOf(SpotifyTrackSeed(title = title, artist = artist)),
        )
    }.getOrNull()

    private suspend fun matchTrack(seed: SpotifyTrackSeed): Track? {
        val query = listOf(seed.title, seed.artist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (query.isBlank()) return null

        val songsTracks = ytMusicClient.search(query, SearchFilter.SONGS)
            .shelves
            .flatMap { it.items }
            .filterIsInstance<ShelfItem.SongItem>()
            .map { it.track }
        val candidates = if (songsTracks.isNotEmpty()) {
            songsTracks
        } else {
            ytMusicClient.search(query, SearchFilter.ALL)
                .shelves
                .flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }
        }
        if (candidates.isEmpty()) return null

        if (seed.durationMs > 0L) {
            val scored = candidates.take(5).minByOrNull { t ->
                val durDiff = if (t.durationMs > 0L) kotlin.math.abs(t.durationMs - seed.durationMs) else 30_000L
                val titlePenalty = if (t.title.contains(seed.title, ignoreCase = true) ||
                    seed.title.contains(t.title, ignoreCase = true)
                ) 0L else 25_000L
                durDiff + titlePenalty
            }
            if (scored != null) return scored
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
        val NEXT_DATA_REGEX = Regex(
            """<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val OG_TITLE_REGEX = Regex("""<meta[^>]*property="og:title"[^>]*content="([^"]+)"""")
        val OG_DESC_REGEX = Regex("""<meta[^>]*property="og:description"[^>]*content="([^"]+)"""")
    }
}
