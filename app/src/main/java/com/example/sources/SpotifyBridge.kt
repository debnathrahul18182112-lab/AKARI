package com.example.sources

import com.example.model.ArtistRef
import com.example.model.SearchFilter
import com.example.model.ShelfItem
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.ytmusic.YtMusicClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
 * Extracts public track/playlist metadata and matches every song to a verified
 * stream across YouTube Music AND JioSaavn 320 kbps.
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
            text.contains("youtube.com/shorts/", ignoreCase = true) ||
            text.contains("youtube.com/live/", ignoreCase = true) ||
            text.contains("youtube.com/embed/", ignoreCase = true) ||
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

        // 1. Direct YouTube / YouTube Music link — always bind to the exact videoId from the URL
        extractYouTubeVideoId(trimmed)?.let { videoId ->
            onProgress("Loading exact YouTube Music track…", 0, 1)
            val exactTrack = resolveDirectYouTubeTrack(videoId)
            return@withContext SpotifyImportResult(
                ref = SpotifyLinkRef(
                    kind = SpotifyLinkKind.TRACK,
                    id = videoId,
                    canonicalUrl = "https://music.youtube.com/watch?v=$videoId",
                    platform = "YouTube Music",
                ),
                title = exactTrack.title,
                subtitle = exactTrack.artistText,
                artworkUrl = exactTrack.artworkUrl,
                matchedTracks = listOf(exactTrack),
                totalSeeds = 1,
            )
        }

        // 2. Spotify link
        val spotifyRef = parseOrResolveSpotifyLink(trimmed)
        if (spotifyRef != null) {
            onProgress("Fetching Spotify tracklist…", 0, 0)
            val extracted = withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                fetchFromSpotifyEmbed(spotifyRef) ?: fetchFromOEmbedFallback(spotifyRef)
            } ?: return@withContext null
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
        val extracted = withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
            fetchFromPublicOgPage(webUrl, platform)
        } ?: return@withContext null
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

    private fun extractYouTubeVideoId(input: String): String? {
        YT_WATCH_QUERY_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }
        YT_PATH_ID_REGEX.find(input)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private suspend fun resolveDirectYouTubeTrack(videoId: String): Track = coroutineScope {
        val radioExactDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(5_500L) {
                runCatching {
                    ytMusicClient.upNextRadio(videoId).firstOrNull { it.id == videoId }
                }.getOrNull()
            }
        }
        val oembedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(5_000L) {
                fetchYouTubeOEmbed(videoId)
            }
        }

        val radioExact = radioExactDeferred.await()
        if (radioExact != null) return@coroutineScope radioExact

        val oembed = oembedDeferred.await()
        Track(
            id = videoId,
            title = oembed?.title?.takeIf { it.isNotBlank() } ?: "YouTube Track ($videoId)",
            artists = listOf(ArtistRef(name = oembed?.author?.takeIf { it.isNotBlank() } ?: "YouTube Music")),
            artworkUrl = oembed?.thumbnailUrl ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            source = SourceOrigin.YTMUSIC,
        )
    }

    private data class YouTubeOEmbedMeta(
        val title: String,
        val author: String,
        val thumbnailUrl: String?,
    )

    private fun fetchYouTubeOEmbed(videoId: String): YouTubeOEmbedMeta? = runCatching {
        val watchUrl = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", "UTF-8")
        val req = Request.Builder()
            .url("https://www.youtube.com/oembed?url=$watchUrl&format=json")
            .header("User-Agent", BROWSER_UA)
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val obj = JSONObject(resp.body?.string().orEmpty())
            val title = OriginalTrackMatcher.stripNoiseTags(obj.optString("title"))
                .ifBlank { obj.optString("title").trim() }
            val author = OriginalTrackMatcher.extractPrimaryArtist(obj.optString("author_name"))
                .ifBlank { obj.optString("author_name").trim() }
            val thumb = obj.optString("thumbnail_url").takeIf { it.isNotBlank() }
            if (title.isBlank()) return null
            YouTubeOEmbedMeta(title = title, author = author, thumbnailUrl = thumb)
        }
    }.getOrNull()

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
                    async(Dispatchers.IO) {
                        withTimeoutOrNull(MATCH_TIMEOUT_MS) {
                            matchTrackAcrossSources(seed)
                        }
                    }
                }.awaitAll()
            }
            for (t in batch) {
                processed++
                if (t != null) matched.add(t)
                onProgress("Matching songs ($processed / $total)…", matched.size, total)
            }
        }

        val deduped = matched.distinctBy { it.id }
        if (deduped.isEmpty()) return null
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

        val cleanTitle = OriginalTrackMatcher.stripNoiseTags(title).ifBlank { title.trim() }
        if (cleanTitle.isBlank()) return null
        ExtractedLinkData(cleanTitle, artist, artwork, listOf(SpotifyTrackSeed(cleanTitle, artist)))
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
        val cleanTitle = OriginalTrackMatcher.stripNoiseTags(rawTitle).ifBlank { rawTitle }
        val desc = OG_DESC_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        val img = OG_IMAGE_REGEX.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank()) return null

        val artistHint = desc.substringAfter("by ", "")
            .substringBefore(".")
            .substringBefore(" on ")
            .trim()
        ExtractedLinkData(
            title = cleanTitle,
            subtitle = artistHint.ifBlank { platform },
            artworkUrl = img,
            seeds = listOf(SpotifyTrackSeed(title = cleanTitle, artist = artistHint)),
        )
    }.getOrNull()

    private suspend fun matchTrackAcrossSources(seed: SpotifyTrackSeed): Track? = coroutineScope {
        val cleanTitle = OriginalTrackMatcher.stripNoiseTags(seed.title).ifBlank { seed.title.trim() }
        val cleanArtist = OriginalTrackMatcher.extractPrimaryArtist(seed.artist)
            .ifBlank { OriginalTrackMatcher.stripNoiseTags(seed.artist) }
        val query = OriginalTrackMatcher.cleanSearchQuery(cleanTitle, cleanArtist)
        if (query.isBlank()) return@coroutineScope null
        val cleanedSeed = seed.copy(title = cleanTitle, artist = cleanArtist)

        val ytDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                runCatching {
                    val songsTracks = ytMusicClient.search(query, SearchFilter.SONGS)
                        .shelves
                        .flatMap { it.items }
                        .filterIsInstance<ShelfItem.SongItem>()
                        .map { it.track }
                    if (songsTracks.isNotEmpty()) {
                        songsTracks
                    } else {
                        ytMusicClient.search(query, SearchFilter.ALL)
                            .shelves
                            .flatMap { it.items }
                            .filterIsInstance<ShelfItem.SongItem>()
                            .map { it.track }
                    }
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }

        val saavnDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                runCatching {
                    saavnClient?.searchSongs(query, limit = 10).orEmpty()
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }

        val combined = (ytDeferred.await() + saavnDeferred.await()).distinctBy { it.id }
        pickBestCandidate(combined, cleanedSeed)
    }

    private fun pickBestCandidate(candidates: List<Track>, seed: SpotifyTrackSeed): Track? {
        if (candidates.isEmpty()) return null
        val cleanTitle = OriginalTrackMatcher.stripNoiseTags(seed.title).ifBlank { seed.title.trim() }
        val cleanArtist = OriginalTrackMatcher.extractPrimaryArtist(seed.artist)
            .ifBlank { OriginalTrackMatcher.stripNoiseTags(seed.artist) }

        val targetNormTitle = OriginalTrackMatcher.normalizeTitle(cleanTitle)
        val targetTitleWords = targetNormTitle.split(' ').filter { it.length >= 2 }.toSet()
        val targetArtistTokens = OriginalTrackMatcher.extractArtistTokens(cleanArtist)

        var bestTrack: Track? = null
        var bestScore = Int.MIN_VALUE

        for (candidate in candidates) {
            if (OriginalTrackMatcher.isUnwantedVariant(candidate.title, candidate.artistText, cleanTitle)) {
                continue
            }

            val baseScore = OriginalTrackMatcher.scoreCandidate(
                candidate = candidate,
                targetTitle = cleanTitle,
                targetArtist = cleanArtist,
                targetDurationMs = seed.durationMs,
                allowRelaxedArtist = cleanArtist.isBlank(),
            )
            if (baseScore == Int.MIN_VALUE) continue

            val candNormTitle = OriginalTrackMatcher.normalizeTitle(candidate.title)
            val candTitleWords = candNormTitle.split(' ').filter { it.length >= 2 }.toSet()
            val candArtistTokens = OriginalTrackMatcher.extractArtistTokens(candidate.artistText)

            val titleOverlapBonus = if (targetTitleWords.isNotEmpty() && candTitleWords.isNotEmpty()) {
                val overlap = targetTitleWords.intersect(candTitleWords).size.toFloat() / targetTitleWords.size
                (overlap * 20f).toInt()
            } else {
                0
            }
            val artistOverlapBonus = if (targetArtistTokens.isNotEmpty() && candArtistTokens.isNotEmpty()) {
                val overlap = targetArtistTokens.intersect(candArtistTokens).size.toFloat() / targetArtistTokens.size
                (overlap * 20f).toInt()
            } else {
                0
            }
            val durationBonus = if (seed.durationMs > 20_000L && candidate.durationMs > 20_000L) {
                val diffSec = kotlin.math.abs(seed.durationMs - candidate.durationMs) / 1000L
                when {
                    diffSec <= 5L -> 20
                    diffSec <= 15L -> 12
                    diffSec <= 30L -> 0
                    else -> -25
                }
            } else {
                0
            }

            val total = baseScore + titleOverlapBonus + artistOverlapBonus + durationBonus
            if (total > bestScore) {
                bestScore = total
                bestTrack = candidate
            }
        }

        return if (bestScore >= MIN_VERIFIED_MATCH_SCORE) bestTrack else null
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
        const val SOURCE_TIMEOUT_MS = 7_000L
        const val MATCH_TIMEOUT_MS = 7_500L
        const val MIN_VERIFIED_MATCH_SCORE = 68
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
        val YT_WATCH_QUERY_REGEX = Regex(
            """(?:music\.youtube\.com|youtube\.com)/watch\?(?:[^#\s]*&)?v=([A-Za-z0-9_-]{11})""",
            RegexOption.IGNORE_CASE,
        )
        val YT_PATH_ID_REGEX = Regex(
            """(?:youtu\.be/|youtube\.com/(?:shorts|embed|live)/)([A-Za-z0-9_-]{11})""",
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
