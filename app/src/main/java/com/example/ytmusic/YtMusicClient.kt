package com.example.ytmusic

import com.example.data.YtAccountStore
import com.example.model.AlbumPage
import com.example.model.AlbumSummary
import com.example.model.ArtistPage
import com.example.model.ArtistRef
import com.example.model.ArtistSummary
import com.example.model.BrowsePage
import com.example.model.ChartsPage
import com.example.model.CountryOption
import com.example.model.HomePage
import com.example.model.MoodChip
import com.example.model.MoodGenreTile
import com.example.model.MoodsSection
import com.example.model.PlaylistPage
import com.example.model.PlaylistSummary
import com.example.model.SearchFilter
import com.example.model.SearchResults
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.ShelfStyle
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.sources.OriginalTrackMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Fail-soft YouTube Music InnerTube (WEB_REMIX) catalogue client.
 * Returns real music catalogue data (Home, Explore, Charts, Moods, Search, Album, Artist,
 * Playlist, UpNext radio, and Lyrics), and automatically personalizes Home & enables
 * History / Liked Songs sync when a YouTube Music session is signed in.
 */
class YtMusicClient(
    private val http: OkHttpClient,
    private val accountStore: YtAccountStore? = null,
) {

    @Volatile
    private var visitorData: String? = null

    /**
     * Fetches tracks from an authenticated YouTube Music browse endpoint such as
     * `FEmusic_history` (Listening History) or `FEmusic_liked_videos` (Liked Songs).
     * Walks all nested `musicResponsiveListItemRenderer` nodes across both single-column
     * history shelves and two-column playlist shelves, plus up to 1 continuation page.
     */
    suspend fun fetchBrowseTracks(
        browseId: String,
        session: YtWebSession,
    ): List<Track> = withContext(Dispatchers.IO) {
        val collected = LinkedHashMap<String, Track>()
        val firstBody = JSONObject().apply {
            put("context", webRemixContext())
            put("browseId", browseId)
        }
        val firstRoot = post("browse", firstBody, sessionOverride = session)
            ?: return@withContext emptyList()
        collectResponsiveTracks(firstRoot, collected)

        // Follow first continuation token if present for richer history / likes coverage
        val continuation = findFirstContinuationToken(firstRoot)
        if (!continuation.isNullOrBlank() && collected.size < 120) {
            val nextBody = JSONObject().apply {
                put("context", webRemixContext())
                put("continuation", continuation)
            }
            val nextRoot = post("browse", nextBody, sessionOverride = session)
            if (nextRoot != null) {
                collectResponsiveTracks(nextRoot, collected)
            }
        }
        collected.values.toList()
    }

    private fun collectResponsiveTracks(node: Any?, out: LinkedHashMap<String, Track>) {
        when (node) {
            is JSONObject -> {
                val row = node.optJSONObject("musicResponsiveListItemRenderer")
                if (row != null) {
                    val parsed = parseResponsiveRowItem(row)
                    if (parsed is ShelfItem.SongItem && parsed.track.id.isNotBlank()) {
                        out.putIfAbsent(parsed.track.id, parsed.track)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    collectResponsiveTracks(node.opt(key), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectResponsiveTracks(node.opt(i), out)
                }
            }
        }
    }

    private fun findFirstContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                val nextCont = node.optJSONObject("nextContinuationData")
                    ?.optString("continuation")
                    ?.takeIf { it.isNotBlank() }
                if (nextCont != null) return nextCont
                val token = node.optJSONObject("continuationCommand")
                    ?.optString("token")
                    ?.takeIf { it.isNotBlank() }
                if (token != null) return token
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findFirstContinuationToken(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findFirstContinuationToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    suspend fun home(params: String? = null, continuation: String? = null): HomePage =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("context", webRemixContext())
                    if (continuation != null) {
                        put("continuation", continuation)
                    } else {
                        put("browseId", "FEmusic_home")
                        if (!params.isNullOrBlank()) put("params", params)
                    }
                }
                val root = post("browse", payload) ?: return@withContext HomePage()
                parseHome(root)
            }.getOrDefault(HomePage())
        }

    suspend fun explore(): List<Shelf> = withContext(Dispatchers.IO) {
        runCatching {
            val root = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", "FEmusic_explore")
                },
            ) ?: return@withContext emptyList()
            extractShelvesFromSectionList(findSectionList(root))
        }.getOrDefault(emptyList())
    }

    suspend fun charts(countryCode: String = Locale.getDefault().country.ifBlank { "US" }): ChartsPage =
        withContext(Dispatchers.IO) {
            val defaultCountries = listOf(
                CountryOption("ZZ", "Global"),
                CountryOption("US", "United States"),
                CountryOption("GB", "United Kingdom"),
                CountryOption("IN", "India"),
                CountryOption("BD", "Bangladesh"),
                CountryOption("JP", "Japan"),
                CountryOption("KR", "South Korea"),
                CountryOption("DE", "Germany"),
                CountryOption("FR", "France"),
                CountryOption("BR", "Brazil"),
                CountryOption("CA", "Canada"),
                CountryOption("AU", "Australia"),
            )
            val chosen = defaultCountries.firstOrNull { it.code.equals(countryCode, true) }
                ?: CountryOption(countryCode, countryCode)
            runCatching {
                val body = JSONObject().apply {
                    put("context", webRemixContext(country = countryCode))
                    put("browseId", "FEmusic_charts")
                    put(
                        "formData",
                        JSONObject().put(
                            "selectedValues",
                            JSONArray().put(countryCode),
                        ),
                    )
                }
                val root = post("browse", body) ?: return@withContext ChartsPage(chosen, defaultCountries)
                val shelves = extractShelvesFromSectionList(findSectionList(root))
                ChartsPage(
                    selectedCountry = chosen,
                    countries = defaultCountries,
                    shelves = shelves,
                )
            }.getOrDefault(ChartsPage(chosen, defaultCountries))
        }

    suspend fun moods(): List<MoodsSection> = withContext(Dispatchers.IO) {
        runCatching {
            val root = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", "FEmusic_moods_and_genres")
                },
            ) ?: return@withContext emptyList()
            val contents = findSectionList(root) ?: return@withContext emptyList()
            buildList {
                for (i in 0 until contents.length()) {
                    val grid = contents.optJSONObject(i)?.optJSONObject("gridRenderer") ?: continue
                    val title = grid.optJSONObject("header")
                        ?.optJSONObject("gridHeaderRenderer")
                        ?.optJSONObject("title")
                        ?.let(::runsText) ?: "Moods"
                    val items = grid.optJSONArray("items") ?: continue
                    val tiles = buildList {
                        for (j in 0 until items.length()) {
                            val btn = items.optJSONObject(j)
                                ?.optJSONObject("musicNavigationButtonRenderer") ?: continue
                            val label = runsText(btn.optJSONObject("buttonText"))
                            val nav = btn.optJSONObject("clickCommand")?.optJSONObject("browseEndpoint")
                            val browseId = nav?.optString("browseId").orEmpty()
                            val params = nav?.optString("params").orEmpty().ifBlank { null }
                            val stripe = btn.optJSONObject("solid")?.optLong("leftStripeColor", 0xFF333333L)
                                ?: 0xFF333333L
                            if (label.isNotBlank() && browseId.isNotBlank()) {
                                add(MoodGenreTile(label, browseId, params, stripe))
                            }
                        }
                    }
                    if (tiles.isNotEmpty()) add(MoodsSection(title, tiles))
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun browse(browseId: String, params: String? = null): BrowsePage =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = post(
                    "browse",
                    JSONObject().apply {
                        put("context", webRemixContext())
                        put("browseId", browseId)
                        if (!params.isNullOrBlank()) put("params", params)
                    },
                ) ?: return@withContext BrowsePage("")
                val title = root.optJSONObject("header")
                    ?.optJSONObject("musicHeaderRenderer")
                    ?.optJSONObject("title")
                    ?.let(::runsText)
                    .orEmpty()
                val shelves = extractShelvesFromSectionList(findSectionList(root))
                BrowsePage(title = title, shelves = shelves)
            }.getOrDefault(BrowsePage(""))
        }

    suspend fun searchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            val root = post(
                "music/get_search_suggestions",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("input", query)
                },
            ) ?: return@withContext emptyList()
            val sections = root.optJSONArray("contents") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until sections.length()) {
                    val items = sections.optJSONObject(i)
                        ?.optJSONObject("searchSuggestionsSectionRenderer")
                        ?.optJSONArray("contents") ?: continue
                    for (j in 0 until items.length()) {
                        val s = items.optJSONObject(j)
                            ?.optJSONObject("searchSuggestionRenderer")
                            ?.optJSONObject("suggestion")
                            ?.let(::runsText)
                        if (!s.isNullOrBlank()) add(s)
                    }
                }
            }.distinct().take(8)
        }.getOrDefault(emptyList())
    }

    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): SearchResults =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext SearchResults(query)
            runCatching {
                val root = post(
                    "search",
                    JSONObject().apply {
                        put("context", webRemixContext())
                        put("query", query)
                        if (filter.ytParams != null) put("params", filter.ytParams)
                    },
                ) ?: return@withContext SearchResults(query)

                val tabs = root.optJSONObject("contents")
                    ?.optJSONObject("tabbedSearchResultsRenderer")
                    ?.optJSONArray("tabs")
                val contents = tabs?.optJSONObject(0)
                    ?.optJSONObject("tabRenderer")
                    ?.optJSONObject("content")
                    ?.optJSONObject("sectionListRenderer")
                    ?.optJSONArray("contents")
                val shelves = extractShelvesFromSectionList(contents)
                SearchResults(query = query, shelves = shelves)
            }.getOrDefault(SearchResults(query))
        }

    /**
     * Full standard YouTube InnerTube search fallback (`www.youtube.com/youtubei/v1/search`).
     * Finds EVERY song on YouTube — including Bengali/Hindi indie, rare hip-hop, anime OSTs,
     * unreleased tracks, remixes, and live audio that YouTube Music's strict index omits.
     */
    suspend fun youtubeSearch(query: String, limit: Int = 18): List<Track> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return@withContext emptyList()
            runCatching {
                val payload = JSONObject().apply {
                    put(
                        "context",
                        JSONObject().put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "WEB")
                                put("clientVersion", "2.20260301.00.00")
                                put("hl", Locale.getDefault().language.ifBlank { "en" })
                                put("gl", Locale.getDefault().country.ifBlank { "IN" })
                            },
                        ),
                    )
                    put("query", trimmed)
                }
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                    .header("User-Agent", WEB_UA)
                    .header("Content-Type", "application/json")
                    .header("Origin", "https://www.youtube.com")
                    .header("Referer", "https://www.youtube.com/")
                    .header("X-YouTube-Client-Name", "1")
                    .header("X-YouTube-Client-Version", "2.20260301.00.00")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()

                val root = http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val raw = resp.body?.string().orEmpty()
                    if (raw.isBlank()) null else JSONObject(raw)
                } ?: return@withContext emptyList()

                val rawLimit = maxOf(limit * 2, 32)
                val scored = LinkedHashMap<String, Pair<Track, Int>>()
                collectYoutubeVideoRenderers(root, trimmed, scored, rawLimit)
                scored.values
                    .sortedByDescending { it.second }
                    .map { it.first }
                    .take(limit)
            }.getOrDefault(emptyList())
        }

    private fun collectYoutubeVideoRenderers(
        node: Any?,
        query: String,
        out: LinkedHashMap<String, Pair<Track, Int>>,
        limit: Int,
    ) {
        if (out.size >= limit) return
        when (node) {
            is JSONObject -> {
                val vr = node.optJSONObject("videoRenderer")
                if (vr != null) {
                    val videoId = vr.optString("videoId").trim()
                    val title = runsText(vr.optJSONObject("title"))
                    val lengthText = runsText(vr.optJSONObject("lengthText"))
                    val durationMs = parseDurationMs(lengthText)
                    // Skip Shorts (<45s) and long livestreams (>25 min) when searching music
                    if (videoId.length == 11 &&
                        title.isNotBlank() &&
                        durationMs in 45_000L..1_500_000L
                    ) {
                        val ownerObj = vr.optJSONObject("ownerText") ?: vr.optJSONObject("longBylineText")
                        val rawChannel = runsText(ownerObj)
                            .ifBlank { runsText(vr.optJSONObject("longBylineText")) }
                            .trim()
                        if (!OriginalTrackMatcher.isUnwantedVariant(title, rawChannel, query)) {
                            val ownerRun = ownerObj?.optJSONArray("runs")?.optJSONObject(0)
                            val ownerBrowseId = ownerRun?.optJSONObject("navigationEndpoint")
                                ?.optJSONObject("browseEndpoint")
                                ?.optString("browseId")
                                ?.takeIf { it.startsWith("UC") }
                            val badgesJson = vr.optJSONArray("ownerBadges")?.toString().orEmpty()
                            val isOfficialArtist = badgesJson.contains("VERIFIED_ARTIST", ignoreCase = true) ||
                                badgesJson.contains("Official Artist Channel", ignoreCase = true)
                            val isVerified = isOfficialArtist ||
                                badgesJson.contains("BADGE_STYLE_TYPE_VERIFIED", ignoreCase = true)

                            val cleanChannel = rawChannel
                                .replace(" - Topic", "", ignoreCase = true)
                                .trim()
                                .ifBlank { "YouTube" }
                            val thumb = bestThumbnail(vr.optJSONObject("thumbnail"))
                                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                            val track = Track(
                                id = videoId,
                                title = title,
                                artists = listOf(ArtistRef(ownerBrowseId, cleanChannel)),
                                artworkUrl = thumb,
                                durationMs = durationMs,
                                source = SourceOrigin.YTMUSIC,
                            )

                            var officialScore = OriginalTrackMatcher.officialVocalPriority(track, query)
                            if (rawChannel.endsWith(" - Topic", ignoreCase = true)) officialScore += 100
                            if (isOfficialArtist) officialScore += 90 else if (isVerified) officialScore += 45

                            out.putIfAbsent(videoId, track to officialScore)
                        }
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    collectYoutubeVideoRenderers(node.opt(keys.next()), query, out, limit)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= limit) break
                    collectYoutubeVideoRenderers(node.opt(i), query, out, limit)
                }
            }
        }
    }

    suspend fun album(browseId: String): AlbumPage? = withContext(Dispatchers.IO) {
        runCatching {
            val root = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", browseId)
                },
            ) ?: return@withContext null

            val twoCol = root.optJSONObject("contents")?.optJSONObject("twoColumnBrowseResultsRenderer")
            val headerObj = twoCol
                ?.optJSONArray("tabs")
                ?.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveHeaderRenderer")
                ?: root.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer")

            val title = runsText(headerObj?.optJSONObject("title")).ifBlank { "Album" }
            val subtitleRuns = headerObj?.optJSONObject("subtitle")?.optJSONArray("runs")
            val straplineRuns = headerObj?.optJSONObject("straplineTextOne")?.optJSONArray("runs")
            val artistRun = straplineRuns?.optJSONObject(0)
                ?: subtitleRuns?.let { findArtistRun(it) }
            val artistName = artistRun?.optString("text").orEmpty().ifBlank { "Various Artists" }
            val artistId = artistRun?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
            val year = subtitleRuns?.let { runs ->
                (0 until runs.length()).map { runs.optJSONObject(it)?.optString("text").orEmpty() }
                    .firstOrNull { it.matches(Regex("\\d{4}")) }
            }
            val artworkUrl = bestThumbnail(headerObj?.optJSONObject("thumbnail"))
            val description = runsText(
                headerObj?.optJSONObject("description")
                    ?.optJSONObject("musicDescriptionShelfRenderer")
                    ?.optJSONObject("description")
                    ?: headerObj?.optJSONObject("description"),
            ).ifBlank { null }

            val secondary = twoCol?.optJSONObject("secondaryContents")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?: findSectionList(root)

            val shelves = extractShelvesFromSectionList(secondary)
            val yearInt = year?.toIntOrNull()
            val tracks = shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { item ->
                    val updated = item.track.copy(
                        albumId = browseId,
                        albumTitle = title,
                        artworkUrl = item.track.artworkUrl ?: artworkUrl,
                        artists = if (item.track.artists.isEmpty() || item.track.artistText == "Unknown Artist") {
                            listOf(ArtistRef(artistId, artistName))
                        } else {
                            item.track.artists
                        },
                    )
                    if (yearInt != null) {
                        com.example.player.SmartRadioEngine.recordMetadata(
                            trackId = updated.id,
                            year = yearInt,
                            subtitle = year,
                        )
                    }
                    updated
                }
            val otherVersions = shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.AlbumItem>()
                .map { it.album }

            AlbumPage(
                id = browseId,
                title = title,
                artistName = artistName,
                artistId = artistId,
                year = year,
                description = description,
                artworkUrl = artworkUrl,
                tracks = tracks,
                otherVersions = otherVersions,
            )
        }.getOrNull()
    }

    suspend fun artist(browseId: String): ArtistPage? = withContext(Dispatchers.IO) {
        runCatching {
            val root = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", browseId)
                },
            ) ?: return@withContext null

            val header = root.optJSONObject("header")?.optJSONObject("musicImmersiveHeaderRenderer")
                ?: root.optJSONObject("header")?.optJSONObject("musicVisualHeaderRenderer")
                ?: root.optJSONObject("header")?.optJSONObject("musicHeaderRenderer")

            val name = runsText(header?.optJSONObject("title")).ifBlank { "Artist" }
            val description = runsText(header?.optJSONObject("description")).ifBlank { null }
            val subscribers = header?.optJSONObject("subscriptionButton")
                ?.optJSONObject("subscribeButtonRenderer")
                ?.optJSONObject("longSubscriberCountText")
                ?.let(::runsText)
                ?.ifBlank { null }
            val artworkUrl = bestThumbnail(header?.optJSONObject("thumbnail"))
                ?: bestThumbnail(header?.optJSONObject("foregroundThumbnail"))

            val shelves = extractShelvesFromSectionList(findSectionList(root))
            val topSongsShelf = shelves.firstOrNull { s ->
                s.items.any { it is ShelfItem.SongItem }
            }
            val topSongs = topSongsShelf?.items
                ?.filterIsInstance<ShelfItem.SongItem>()
                ?.map { it.track }
                .orEmpty()
            val remainingShelves = shelves.filterNot { it === topSongsShelf }

            ArtistPage(
                id = browseId,
                name = name,
                description = description,
                subscribers = subscribers,
                artworkUrl = artworkUrl,
                topSongs = topSongs,
                shelves = remainingShelves,
            )
        }.getOrNull()
    }

    suspend fun playlist(browseId: String): PlaylistPage? = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedId = if (browseId.startsWith("VL") || browseId.startsWith("MPRE") || browseId.startsWith("OLAK")) {
                browseId
            } else {
                "VL$browseId"
            }
            val root = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", normalizedId)
                },
            ) ?: return@withContext null

            val twoCol = root.optJSONObject("contents")?.optJSONObject("twoColumnBrowseResultsRenderer")
            val header = twoCol
                ?.optJSONArray("tabs")
                ?.optJSONObject(0)
                ?.optJSONObject("tabRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?.optJSONObject(0)
                ?.let {
                    it.optJSONObject("musicResponsiveHeaderRenderer")
                        ?: it.optJSONObject("musicEditablePlaylistDetailHeaderRenderer")
                            ?.optJSONObject("header")
                            ?.optJSONObject("musicResponsiveHeaderRenderer")
                }
                ?: root.optJSONObject("header")?.optJSONObject("musicDetailHeaderRenderer")

            val title = runsText(header?.optJSONObject("title")).ifBlank { "Playlist" }
            val subtitle = runsText(header?.optJSONObject("subtitle")).ifBlank { null }
            val author = runsText(header?.optJSONObject("straplineTextOne")).ifBlank { null }
            val artworkUrl = bestThumbnail(header?.optJSONObject("thumbnail"))

            val secondary = twoCol?.optJSONObject("secondaryContents")
                ?.optJSONObject("sectionListRenderer")
                ?.optJSONArray("contents")
                ?: findSectionList(root)
            val shelves = extractShelvesFromSectionList(secondary)
            val tracks = shelves.flatMap { it.items }
                .filterIsInstance<ShelfItem.SongItem>()
                .map { it.track }

            PlaylistPage(
                id = browseId,
                title = title,
                subtitle = subtitle,
                author = author,
                artworkUrl = artworkUrl ?: tracks.firstOrNull()?.artworkUrl,
                tracks = tracks,
                isLocal = false,
            )
        }.getOrNull()
    }

    suspend fun upNextRadio(videoId: String): List<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val primary = fetchNextPlaylist(videoId, "RDAMVM$videoId")
            val combined = if (primary.size >= 5) {
                primary
            } else {
                val fallback = fetchNextPlaylist(videoId, "RD$videoId")
                val seenIds = HashSet<String>()
                (primary + fallback).filter { seenIds.add(it.id) }
            }
            val seenTitles = HashSet<String>()
            combined.filter { t ->
                val durOk = t.durationMs == 0L || t.durationMs in 60_000L..780_000L
                val key = t.title.lowercase().trim()
                durOk && seenTitles.add(key)
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchNextPlaylist(videoId: String, playlistId: String): List<Track> {
        val root = post(
            "next",
            JSONObject().apply {
                put("context", webRemixContext())
                put("videoId", videoId)
                put("playlistId", playlistId)
                put("isAudioOnly", true)
                put("enablePersistentPlaylistPanel", true)
            },
        ) ?: return emptyList()

        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
            ?.optJSONObject("tabbedRenderer")
            ?.optJSONObject("watchNextTabbedResultsRenderer")
            ?.optJSONArray("tabs")
        val items = tabs?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicQueueRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("playlistPanelRenderer")
            ?.optJSONArray("contents")
            ?: return emptyList()

        return buildList {
            for (i in 0 until items.length()) {
                val entry = items.optJSONObject(i) ?: continue
                val r = entry.optJSONObject("playlistPanelVideoRenderer")
                    ?: entry.optJSONObject("playlistPanelVideoWrapperRenderer")
                        ?.optJSONObject("primaryRenderer")
                        ?.optJSONObject("playlistPanelVideoRenderer")
                    ?: continue
                val id = r.optString("videoId")
                if (id.isBlank() || id == videoId) continue
                val title = runsText(r.optJSONObject("title"))
                if (title.isBlank()) continue
                val byline = r.optJSONObject("longBylineText") ?: r.optJSONObject("shortBylineText")
                val artists = extractArtistsFromRuns(byline?.optJSONArray("runs"))
                val durationMs = parseDurationMs(runsText(r.optJSONObject("lengthText")))
                val thumb = bestThumbnail(r.optJSONObject("thumbnail"))
                val bylineText = runsText(byline)
                val yearMatch = Regex("""\b(19[5-9]\d|20[0-2]\d)\b""").find(bylineText)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (yearMatch != null || bylineText.isNotBlank()) {
                    com.example.player.SmartRadioEngine.recordMetadata(
                        trackId = id,
                        year = yearMatch,
                        subtitle = bylineText,
                    )
                }
                add(
                    Track(
                        id = id,
                        title = title,
                        artists = artists,
                        artworkUrl = thumb,
                        durationMs = durationMs,
                        source = SourceOrigin.YTMUSIC,
                    ),
                )
            }
        }
    }

    suspend fun ytPlainLyrics(videoId: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val nextRoot = post(
                "next",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("videoId", videoId)
                    put("isAudioOnly", true)
                },
            ) ?: return@withContext null
            val tabs = nextRoot.optJSONObject("contents")
                ?.optJSONObject("singleColumnMusicWatchNextResultsRenderer")
                ?.optJSONObject("tabbedRenderer")
                ?.optJSONObject("watchNextTabbedResultsRenderer")
                ?.optJSONArray("tabs") ?: return@withContext null

            var lyricsBrowseId: String? = null
            for (i in 0 until tabs.length()) {
                val tab = tabs.optJSONObject(i)?.optJSONObject("tabRenderer") ?: continue
                val browseId = tab.optJSONObject("endpoint")
                    ?.optJSONObject("browseEndpoint")
                    ?.optString("browseId")
                if (!browseId.isNullOrBlank() && browseId.startsWith("MPLYt")) {
                    lyricsBrowseId = browseId
                    break
                }
            }
            val id = lyricsBrowseId ?: return@withContext null
            val browseRoot = post(
                "browse",
                JSONObject().apply {
                    put("context", webRemixContext())
                    put("browseId", id)
                },
            ) ?: return@withContext null
            val sections = findSectionList(browseRoot) ?: return@withContext null
            for (i in 0 until sections.length()) {
                val desc = sections.optJSONObject(i)
                    ?.optJSONObject("musicDescriptionShelfRenderer")
                    ?.optJSONObject("description")
                val text = runsText(desc)
                if (text.isNotBlank()) return@withContext text
            }
            null
        }.getOrNull()
    }

    // -------------------------------------------------------------------------
    // Parsing helpers
    // -------------------------------------------------------------------------

    private fun parseHome(root: JSONObject): HomePage {
        val singleCol = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")

        val chips = buildList {
            val chipItems = singleCol?.optJSONObject("header")
                ?.optJSONObject("chipCloudRenderer")
                ?.optJSONArray("chips")
            if (chipItems != null) {
                for (i in 0 until chipItems.length()) {
                    val chip = chipItems.optJSONObject(i)?.optJSONObject("chipCloudChipRenderer") ?: continue
                    val label = runsText(chip.optJSONObject("text"))
                    val ep = chip.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                    val browseId = ep?.optString("browseId").orEmpty()
                    val params = ep?.optString("params").orEmpty()
                    if (label.isNotBlank() && browseId.isNotBlank()) {
                        add(MoodChip(label = label, browseId = browseId, params = params))
                    }
                }
            }
        }

        val continuationContents = root.optJSONObject("continuationContents")
            ?.optJSONObject("sectionListContinuation")
        val sectionListObj = singleCol ?: continuationContents
        val shelves = extractShelvesFromSectionList(sectionListObj?.optJSONArray("contents"))
        val nextToken = sectionListObj?.optJSONArray("continuations")
            ?.optJSONObject(0)
            ?.optJSONObject("nextContinuationData")
            ?.optString("continuation")
            ?.ifBlank { null }

        return HomePage(chips = chips, shelves = shelves, continuation = nextToken)
    }

    private fun findSectionList(root: JSONObject): JSONArray? {
        val singleCol = root.optJSONObject("contents")
            ?.optJSONObject("singleColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
        if (singleCol != null) return singleCol

        return root.optJSONObject("contents")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
    }

    private fun extractShelvesFromSectionList(contents: JSONArray?): List<Shelf> {
        if (contents == null) return emptyList()
        return buildList {
            for (i in 0 until contents.length()) {
                val obj = contents.optJSONObject(i) ?: continue
                obj.optJSONObject("musicCarouselShelfRenderer")?.let { carousel ->
                    parseCarouselShelf(carousel)?.let(::add)
                }
                obj.optJSONObject("musicShelfRenderer")?.let { shelf ->
                    parseListShelf(shelf)?.let(::add)
                }
                obj.optJSONObject("musicPlaylistShelfRenderer")?.let { shelf ->
                    parsePlaylistShelf(shelf)?.let(::add)
                }
                obj.optJSONObject("musicCardShelfRenderer")?.let { card ->
                    parseTopResultCard(card)?.let(::add)
                }
            }
        }
    }

    private fun parseTopResultCard(card: JSONObject): Shelf? {
        val header = runsText(
            card.optJSONObject("header")
                ?.optJSONObject("musicCardShelfHeaderBasicRenderer")
                ?.optJSONObject("title"),
        ).ifBlank { "Top result" }
        val title = runsText(card.optJSONObject("title"))
        val subtitle = runsText(card.optJSONObject("subtitle"))
        val thumb = bestThumbnail(card.optJSONObject("thumbnail"))
        val onTap = card.optJSONObject("onTap")
        val videoId = onTap?.optJSONObject("watchEndpoint")?.optString("videoId")
        val browseId = onTap?.optJSONObject("browseEndpoint")?.optString("browseId")
        val item: ShelfItem? = when {
            !videoId.isNullOrBlank() -> ShelfItem.SongItem(
                Track(
                    id = videoId,
                    title = title,
                    artists = extractArtistsFromRuns(card.optJSONObject("subtitle")?.optJSONArray("runs")),
                    artworkUrl = thumb,
                    source = SourceOrigin.YTMUSIC,
                ),
            )
            !browseId.isNullOrBlank() && browseId.startsWith("UC") -> ShelfItem.ArtistItem(
                ArtistSummary(id = browseId, name = title, subtitle = subtitle, artworkUrl = thumb),
            )
            !browseId.isNullOrBlank() && browseId.startsWith("MPRE") -> ShelfItem.AlbumItem(
                AlbumSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
            !browseId.isNullOrBlank() -> ShelfItem.PlaylistItem(
                PlaylistSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
            else -> null
        }
        return item?.let {
            Shelf(
                id = "top_${UUID.randomUUID()}",
                title = header,
                items = listOf(it),
                style = ShelfStyle.QUICK_PICKS,
            )
        }
    }

    private fun parseCarouselShelf(carousel: JSONObject): Shelf? {
        val header = carousel.optJSONObject("header")
            ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
        val title = runsText(header?.optJSONObject("title"))
        val strapline = runsText(header?.optJSONObject("strapline")).ifBlank { null }
        val moreEp = header?.optJSONObject("moreContentButton")
            ?.optJSONObject("buttonRenderer")
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
        val contents = carousel.optJSONArray("contents") ?: return null

        var hasResponsiveRows = false
        val items = buildList {
            for (i in 0 until contents.length()) {
                val entry = contents.optJSONObject(i) ?: continue
                entry.optJSONObject("musicTwoRowItemRenderer")?.let { twoRow ->
                    parseTwoRowItem(twoRow)?.let(::add)
                }
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { row ->
                    hasResponsiveRows = true
                    parseResponsiveRowItem(row)?.let(::add)
                }
                entry.optJSONObject("musicNavigationButtonRenderer")?.let { nav ->
                    val label = runsText(nav.optJSONObject("buttonText"))
                    val ep = nav.optJSONObject("clickCommand")?.optJSONObject("browseEndpoint")
                    val bid = ep?.optString("browseId").orEmpty()
                    if (label.isNotBlank() && bid.isNotBlank()) {
                        add(
                            ShelfItem.MoodItem(
                                MoodGenreTile(
                                    title = label,
                                    browseId = bid,
                                    params = ep?.optString("params")?.ifBlank { null },
                                ),
                            ),
                        )
                    }
                }
            }
        }
        if (items.isEmpty()) return null
        val style = when {
            items.all { it is ShelfItem.MoodItem } -> ShelfStyle.MOODS
            hasResponsiveRows -> ShelfStyle.QUICK_PICKS
            else -> ShelfStyle.CARDS
        }
        return Shelf(
            id = "carousel_${title}_${items.size}_${UUID.randomUUID().toString().take(4)}",
            title = title.ifBlank { "Featured" },
            strapline = strapline,
            items = items,
            style = style,
            moreBrowseId = moreEp?.optString("browseId")?.ifBlank { null },
            moreParams = moreEp?.optString("params")?.ifBlank { null },
        )
    }

    private fun parseListShelf(shelf: JSONObject): Shelf? {
        val title = runsText(shelf.optJSONObject("title")).ifBlank { "Tracks" }
        val contents = shelf.optJSONArray("contents") ?: return null
        val items = buildList {
            for (i in 0 until contents.length()) {
                val row = contents.optJSONObject(i)
                    ?.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                parseResponsiveRowItem(row)?.let(::add)
            }
        }
        if (items.isEmpty()) return null
        return Shelf(
            id = "shelf_${title}_${UUID.randomUUID().toString().take(4)}",
            title = title,
            items = items,
            style = ShelfStyle.QUICK_PICKS,
        )
    }

    private fun parsePlaylistShelf(shelf: JSONObject): Shelf? {
        val contents = shelf.optJSONArray("contents") ?: return null
        val items = buildList {
            for (i in 0 until contents.length()) {
                val row = contents.optJSONObject(i)
                    ?.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                parseResponsiveRowItem(row)?.let(::add)
            }
        }
        if (items.isEmpty()) return null
        return Shelf(
            id = "pl_shelf_${UUID.randomUUID().toString().take(4)}",
            title = "Songs",
            items = items,
            style = ShelfStyle.QUICK_PICKS,
        )
    }

    private fun parseTwoRowItem(item: JSONObject): ShelfItem? {
        val title = runsText(item.optJSONObject("title"))
        if (title.isBlank()) return null
        val subtitle = runsText(item.optJSONObject("subtitle"))
        val thumb = bestThumbnail(item.optJSONObject("thumbnailRenderer"))
        val nav = item.optJSONObject("navigationEndpoint")
        val watchVideoId = nav?.optJSONObject("watchEndpoint")?.optString("videoId")
        val browseEp = nav?.optJSONObject("browseEndpoint")
        val browseId = browseEp?.optString("browseId").orEmpty()
        val pageType = browseEp
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")
            .orEmpty()

        return when {
            !watchVideoId.isNullOrBlank() -> ShelfItem.SongItem(
                Track(
                    id = watchVideoId,
                    title = title,
                    artists = extractArtistsFromRuns(item.optJSONObject("subtitle")?.optJSONArray("runs")),
                    artworkUrl = thumb,
                    source = SourceOrigin.YTMUSIC,
                ),
            )
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId.startsWith("UC") -> ShelfItem.ArtistItem(
                ArtistSummary(id = browseId, name = title, subtitle = subtitle, artworkUrl = thumb),
            )
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPRE") -> ShelfItem.AlbumItem(
                AlbumSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
            browseId.isNotBlank() -> ShelfItem.PlaylistItem(
                PlaylistSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
            else -> null
        }
    }

    private fun parseResponsiveRowItem(row: JSONObject): ShelfItem? {
        val flex = row.optJSONArray("flexColumns") ?: return null
        val col0Runs = flex.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")
        val col1Runs = flex.optJSONObject(1)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs")

        val title = runsTextFromArray(col0Runs)
        if (title.isBlank()) return null
        val subtitle = runsTextFromArray(col1Runs)
        val thumb = bestThumbnail(row.optJSONObject("thumbnail"))

        val videoId = row.optJSONObject("playlistItemData")?.optString("videoId")?.ifBlank { null }
            ?: row.optJSONObject("navigationEndpoint")?.optJSONObject("watchEndpoint")?.optString("videoId")?.ifBlank { null }
            ?: findWatchVideoIdInRuns(col0Runs)
            ?: row.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.ifBlank { null }
            ?: findWatchVideoIdInMenu(row.optJSONObject("menu"))

        if (!videoId.isNullOrBlank()) {
            val fixedCols = row.optJSONArray("fixedColumns")
            val durationText = fixedCols?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                ?.optJSONObject("text")
                ?.let(::runsText)
                ?: subtitle.split(" • ").lastOrNull { it.contains(":") }.orEmpty()
            val durationMs = parseDurationMs(durationText)
            val artists = extractArtistsFromRuns(col1Runs)
            val albumRun = col1Runs?.let { findAlbumRun(it) }
            val explicit = row.optJSONArray("badges")?.toString()?.contains("EXPLICIT") == true
            val yearHint = Regex("""\b(19[5-9]\d|20[0-2]\d)\b""").find(subtitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (yearHint != null || subtitle.isNotBlank()) {
                com.example.player.SmartRadioEngine.recordMetadata(
                    trackId = videoId,
                    year = yearHint,
                    subtitle = subtitle,
                )
            }

            return ShelfItem.SongItem(
                Track(
                    id = videoId,
                    title = title,
                    artists = artists,
                    albumId = albumRun?.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId"),
                    albumTitle = albumRun?.optString("text"),
                    artworkUrl = thumb,
                    durationMs = durationMs,
                    source = SourceOrigin.YTMUSIC,
                    isExplicit = explicit,
                ),
            )
        }

        val browseEp = row.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
        val browseId = browseEp?.optString("browseId").orEmpty()
        if (browseId.isBlank()) return null
        val pageType = browseEp
            ?.optJSONObject("browseEndpointContextSupportedConfigs")
            ?.optJSONObject("browseEndpointContextMusicConfig")
            ?.optString("pageType")
            .orEmpty()

        return when {
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || browseId.startsWith("UC") -> ShelfItem.ArtistItem(
                ArtistSummary(id = browseId, name = title, subtitle = subtitle, artworkUrl = thumb),
            )
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPRE") -> ShelfItem.AlbumItem(
                AlbumSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
            else -> ShelfItem.PlaylistItem(
                PlaylistSummary(id = browseId, title = title, subtitle = subtitle, artworkUrl = thumb),
            )
        }
    }

    private fun extractArtistsFromRuns(runs: JSONArray?): List<ArtistRef> {
        if (runs == null) return listOf(ArtistRef(null, "Unknown Artist"))
        val explicitArtists = buildList {
            for (i in 0 until runs.length()) {
                val r = runs.optJSONObject(i) ?: continue
                val bid = r.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("browseEndpoint")
                    ?.optString("browseId")
                    .orEmpty()
                val text = r.optString("text").trim()
                if (bid.startsWith("UC") && text.isNotBlank()) {
                    add(ArtistRef(id = bid, name = text))
                }
            }
        }
        if (explicitArtists.isNotEmpty()) return explicitArtists

        val rawParts = runsTextFromArray(runs)
            .split(" • ")
            .map { it.trim() }
            .filter {
                it.isNotBlank() &&
                    !it.equals("Song", true) &&
                    !it.equals("Video", true) &&
                    !it.equals("Album", true) &&
                    !it.equals("Single", true) &&
                    !it.equals("EP", true) &&
                    !it.endsWith("plays", true) &&
                    !it.endsWith("views", true) &&
                    !it.matches(Regex("\\d+:\\d+")) &&
                    !it.matches(Regex("\\d{4}"))
            }
        val first = rawParts.firstOrNull() ?: "Unknown Artist"
        return listOf(ArtistRef(null, first))
    }

    private fun findArtistRun(runs: JSONArray): JSONObject? {
        for (i in 0 until runs.length()) {
            val r = runs.optJSONObject(i) ?: continue
            val bid = r.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                .orEmpty()
            if (bid.startsWith("UC")) return r
        }
        return null
    }

    private fun findAlbumRun(runs: JSONArray): JSONObject? {
        for (i in 0 until runs.length()) {
            val r = runs.optJSONObject(i) ?: continue
            val bid = r.optJSONObject("navigationEndpoint")
                ?.optJSONObject("browseEndpoint")
                ?.optString("browseId")
                .orEmpty()
            if (bid.startsWith("MPRE")) return r
        }
        return null
    }

    private fun bestThumbnail(container: JSONObject?): String? {
        if (container == null) return null
        val arr = container.optJSONArray("thumbnails")
            ?: container.optJSONObject("musicThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
            ?: container.optJSONObject("croppedSquareThumbnailRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
            ?: return null
        var bestUrl: String? = null
        var bestW = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val w = t.optInt("width", 0)
            val url = t.optString("url")
            if (url.isNotBlank() && w >= bestW) {
                bestW = w
                bestUrl = url
            }
        }
        return bestUrl?.let(::upgradeArtworkUrl)
    }

    private fun upgradeArtworkUrl(url: String): String {
        val cleaned = if (url.startsWith("//")) "https:$url" else url
        return cleaned.replace(Regex("=w\\d+-h\\d+[^&\\s]*"), "=w544-h544-l90-rj")
    }

    private fun runsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        return runsTextFromArray(obj.optJSONArray("runs"))
    }

    private fun runsTextFromArray(arr: JSONArray?): String {
        if (arr == null) return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            sb.append(arr.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun parseDurationMs(text: String): Long {
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun findWatchVideoIdInRuns(runs: JSONArray?): String? {
        if (runs == null) return null
        for (i in 0 until runs.length()) {
            val vid = runs.optJSONObject(i)
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.ifBlank { null }
            if (vid != null) return vid
        }
        return null
    }

    private fun findWatchVideoIdInMenu(menu: JSONObject?): String? {
        val items = menu?.optJSONObject("menuRenderer")?.optJSONArray("items") ?: return null
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val navVid = item.optJSONObject("menuNavigationItemRenderer")
                ?.optJSONObject("navigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.ifBlank { null }
            if (navVid != null) return navVid
            val svcVid = item.optJSONObject("menuServiceItemRenderer")
                ?.optJSONObject("serviceEndpoint")
                ?.optJSONObject("queueAddEndpoint")
                ?.optJSONObject("queueTarget")
                ?.optString("videoId")
                ?.ifBlank { null }
            if (svcVid != null) return svcVid
        }
        return null
    }

    private fun webRemixContext(country: String = Locale.getDefault().country.ifBlank { "IN" }): JSONObject =
        JSONObject().apply {
            put(
                "client",
                JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", WEB_REMIX_VERSION)
                    put("hl", Locale.getDefault().language.ifBlank { "en" })
                    put("gl", country)
                    visitorData?.let { put("visitorData", it) }
                },
            )
        }

    private fun post(
        endpoint: String,
        body: JSONObject,
        sessionOverride: YtWebSession? = null,
    ): JSONObject? {
        val session = sessionOverride ?: YtWebSession.parse(accountStore?.cookies?.value)
        val first = executePost(endpoint, body, session)
        if (first != null) return first
        // If a signed-in Google cookie is expired or rejected on search/browse, immediately
        // fall back to an anonymous guest call so search & music discovery NEVER go blank!
        if (session != null && sessionOverride == null) {
            return executePost(endpoint, body, session = null)
        }
        return null
    }

    private fun executePost(
        endpoint: String,
        body: JSONObject,
        session: YtWebSession?,
    ): JSONObject? = runCatching {
        val reqBuilder = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .header("User-Agent", WEB_UA)
            .header("Origin", YtWebSession.ORIGIN)
            .header("X-Origin", YtWebSession.ORIGIN)
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
            .post(body.toString().toRequestBody(JSON_MEDIA))

        if (session != null) {
            reqBuilder
                .header("Cookie", session.cookieHeader)
                .header("X-Goog-AuthUser", "0")
            session.authorization()?.let { reqBuilder.header("Authorization", it) }
        } else {
            visitorData?.let { reqBuilder.header("X-Goog-Visitor-Id", it) }
        }

        http.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string() ?: return@use null
            val json = JSONObject(raw)
            if (session == null) {
                val newVisitor = json.optJSONObject("responseContext")?.optString("visitorData")
                if (!newVisitor.isNullOrBlank()) visitorData = newVisitor
            }
            json
        }
    }.getOrNull()

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        const val WEB_REMIX_VERSION = "1.20260301.01.00"
        const val WEB_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"
    }
}
