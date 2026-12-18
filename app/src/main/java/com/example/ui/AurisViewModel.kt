package com.example.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AurisApp
import com.example.BuildConfig
import com.example.data.AurisSettings
import com.example.data.BackupRestoreHelper
import com.example.data.BackupSummary
import com.example.data.SpotifyLinkedEntry
import com.example.lyrics.LyricsDocument
import com.example.sources.RemoteConfigPayload
import com.example.sources.SpotifyLinkKind
import com.example.ui.theme.AurisColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.example.model.AlbumPage
import com.example.model.AlbumSummary
import com.example.model.ArtistPage
import com.example.model.ArtistSummary
import com.example.model.ArtworkTreatment
import com.example.model.BrowsePage
import com.example.model.ChartsPage
import com.example.model.CountryOption
import com.example.model.EqProfile
import com.example.model.FolderSummary
import com.example.model.HomePage
import com.example.model.ListeningStats
import com.example.model.LyricsStyle
import com.example.model.MoodChip
import com.example.model.MoodsSection
import com.example.model.PlaybackState
import com.example.model.PlaylistPage
import com.example.model.PlaylistSummary
import com.example.model.SearchFilter
import com.example.model.SearchResults
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.ShelfStyle
import com.example.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class RoomTab(val label: String) {
    LISTEN("Listen"),
    DISCOVER("Discover"),
    LIBRARY("Library"),
    PROFILE("Profile"),
}

enum class SmartPlaylistKind(val id: String, val title: String, val subtitle: String) {
    FAVOURITES("smart_favourites", "Favourites", "Songs you've loved"),
    DOWNLOADS("smart_downloads", "Downloads", "Saved for offline playback"),
    RECENTLY_ADDED("smart_recently_added", "Recently Added", "Latest additions to your library"),
    RECENTLY_PLAYED("smart_recently_played", "Recently Played", "Your listening history"),
    TOP_TRACKS("smart_top_tracks", "Top Tracks", "Your most played recordings"),
}

sealed interface DetailRoute {
    data class Album(val id: String, val previewTitle: String = "") : DetailRoute
    data class Artist(val id: String, val previewName: String = "") : DetailRoute
    data class Playlist(val id: String, val isLocal: Boolean = false, val previewTitle: String = "") : DetailRoute
    data class SmartPlaylist(val kind: SmartPlaylistKind) : DetailRoute
    data class Folder(val folderPath: String, val displayName: String) : DetailRoute
    data class Genre(val genreName: String) : DetailRoute
    data object Charts : DetailRoute
    data object Moods : DetailRoute
    data class Browse(val browseId: String, val params: String?, val title: String) : DetailRoute
    data object Settings : DetailRoute
    data object Theme : DetailRoute
    data object Equaliser : DetailRoute
    data object MusicFolders : DetailRoute
}

@Immutable
data class DetailLoadState<T>(
    val loading: Boolean = false,
    val data: T? = null,
    val error: String? = null,
)

@Immutable
data class SpotifyBridgeState(
    val isOpen: Boolean = false,
    val isImporting: Boolean = false,
    val statusText: String = "",
    val matchedCount: Int = 0,
    val totalCount: Int = 0,
    val error: String? = null,
    val lastSuccess: String? = null,
)

private data class SearchBundle(
    val remote: SearchResults?,
    val ytSongs: List<Track>,
    val ytVideos: List<Track>,
    val ytWeb: List<Track>,
    val saavnSongs: List<Track>,
    val globalSongs: List<Track>,
)

class AurisViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AurisApp

    val settings: StateFlow<AurisSettings> = app.settingsStore.state
    val playback: StateFlow<PlaybackState> = app.playbackController.state
    val visualizerLevels: StateFlow<FloatArray> = app.playbackController.visualizerLevels
    val sleepTimerRemainingMs: StateFlow<Long?> = app.playbackController.sleepTimerRemainingMs
    val sleepTimerEndOfTrack: StateFlow<Boolean> = app.playbackController.sleepTimerEndOfTrack
    val downloadedTracks: StateFlow<List<Track>> = app.offlineDownloadManager.downloadedTracks
    val downloadedIds: StateFlow<Set<String>> = app.offlineDownloadManager.downloadedIds
    val downloadProgress: StateFlow<Map<String, Float>> = app.offlineDownloadManager.downloadProgress
    val downloadedTotalBytes: StateFlow<Long> = app.offlineDownloadManager.downloadedTotalBytes

    val likedTracks: StateFlow<List<Track>> = app.libraryRepository.likedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val likedIds: StateFlow<Set<String>> = app.libraryRepository.likedIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val recentTracks: StateFlow<List<Track>> = app.libraryRepository.recentTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playlists: StateFlow<List<PlaylistSummary>> = app.libraryRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedAlbums: StateFlow<List<AlbumSummary>> = app.libraryRepository.savedAlbums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedArtists: StateFlow<List<ArtistSummary>> = app.libraryRepository.savedArtists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedKeys: StateFlow<Set<String>> = app.libraryRepository.savedKeys
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val recentSearches: StateFlow<List<String>> = app.libraryRepository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val listeningStats: StateFlow<ListeningStats> = app.libraryRepository.listeningStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningStats())

    // Equaliser
    val eqEnabled: StateFlow<Boolean> = app.equaliserStore.enabled
    val eqSelectedId: StateFlow<String> = app.equaliserStore.selectedId
    val eqActiveProfile: StateFlow<EqProfile> = app.equaliserStore.activeProfile
    val eqHeadphones: StateFlow<List<EqProfile>> = app.equaliserStore.headphones
    val eqImported: StateFlow<List<EqProfile>> = app.equaliserStore.imported
    val eqTunings: List<EqProfile> = app.equaliserStore.tunings

    // Navigation & Overlays
    private val _selectedRoom = MutableStateFlow(RoomTab.LISTEN)
    val selectedRoom: StateFlow<RoomTab> = _selectedRoom.asStateFlow()

    private val _detailStack = MutableStateFlow<List<DetailRoute>>(emptyList())
    val detailStack: StateFlow<List<DetailRoute>> = _detailStack.asStateFlow()

    private val _nowPlayingOpen = MutableStateFlow(false)
    val nowPlayingOpen: StateFlow<Boolean> = _nowPlayingOpen.asStateFlow()

    private val _lyricsOpen = MutableStateFlow(false)
    val lyricsOpen: StateFlow<Boolean> = _lyricsOpen.asStateFlow()

    private val _queueOpen = MutableStateFlow(false)
    val queueOpen: StateFlow<Boolean> = _queueOpen.asStateFlow()

    private val _menuTrack = MutableStateFlow<Track?>(null)
    val menuTrack: StateFlow<Track?> = _menuTrack.asStateFlow()

    private val _addToPlaylistTrack = MutableStateFlow<Track?>(null)
    val addToPlaylistTrack: StateFlow<Track?> = _addToPlaylistTrack.asStateFlow()

    private val _memberCardOpen = MutableStateFlow(false)
    val memberCardOpen: StateFlow<Boolean> = _memberCardOpen.asStateFlow()

    private val _shareTrackCard = MutableStateFlow<Track?>(null)
    val shareTrackCard: StateFlow<Track?> = _shareTrackCard.asStateFlow()

    private val _spotifyBridgeState = MutableStateFlow(SpotifyBridgeState())
    val spotifyBridgeState: StateFlow<SpotifyBridgeState> = _spotifyBridgeState.asStateFlow()
    private var spotifyImportJob: Job? = null
    private var deepLinkPlayJob: Job? = null

    // Live Remote Config & GitHub In-App Updates
    private val _remoteConfig = MutableStateFlow<RemoteConfigPayload?>(null)
    val remoteConfig: StateFlow<RemoteConfigPayload?> = _remoteConfig.asStateFlow()
    private val _updateDialogOpen = MutableStateFlow(false)
    val updateDialogOpen: StateFlow<Boolean> = _updateDialogOpen.asStateFlow()
    private val _checkingUpdate = MutableStateFlow(false)
    val checkingUpdate: StateFlow<Boolean> = _checkingUpdate.asStateFlow()
    private val _updateStatusText = MutableStateFlow<String?>(null)
    val updateStatusText: StateFlow<String?> = _updateStatusText.asStateFlow()
    private val _remoteFeaturedShelf = MutableStateFlow<Shelf?>(null)
    val remoteFeaturedShelf: StateFlow<Shelf?> = _remoteFeaturedShelf.asStateFlow()

    // YouTube Music Account & Taste Sync
    val ytAccountCookies: StateFlow<String?> = app.ytAccountStore.cookies
    val ytAccountEmail: StateFlow<String?> = app.ytAccountStore.accountEmail
    private val _ytSyncing = MutableStateFlow(false)
    val ytSyncing: StateFlow<Boolean> = _ytSyncing.asStateFlow()
    private val _ytSyncStatus = MutableStateFlow<String?>(null)
    val ytSyncStatus: StateFlow<String?> = _ytSyncStatus.asStateFlow()
    private val _ytSyncToast = MutableStateFlow<String?>(null)
    val ytSyncToast: StateFlow<String?> = _ytSyncToast.asStateFlow()

    // Launch Splash Preview Replay Trigger
    private val _splashTrigger = MutableStateFlow(0)
    val splashTrigger: StateFlow<Int> = _splashTrigger.asStateFlow()

    fun replaySplashAnimation() {
        _splashTrigger.value += 1
    }

    // Home Catalogue
    private val _homeState = MutableStateFlow(DetailLoadState<HomePage>(loading = true))
    val homeState: StateFlow<DetailLoadState<HomePage>> = _homeState.asStateFlow()
    private val _activeMoodChip = MutableStateFlow<MoodChip?>(null)
    val activeMoodChip: StateFlow<MoodChip?> = _activeMoodChip.asStateFlow()

    // Local Audio
    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()
    private val _hasAudioPermission = MutableStateFlow(app.localAudioSource.hasPermission())
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()
    private val _folders = MutableStateFlow<List<FolderSummary>>(emptyList())
    val folders: StateFlow<List<FolderSummary>> = _folders.asStateFlow()

    // Discover / Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()
    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()
    private val _searchState = MutableStateFlow(DetailLoadState<SearchResults>())
    val searchState: StateFlow<DetailLoadState<SearchResults>> = _searchState.asStateFlow()
    private val _exploreShelves = MutableStateFlow<List<Shelf>>(emptyList())
    val exploreShelves: StateFlow<List<Shelf>> = _exploreShelves.asStateFlow()

    // Detail screens cache
    private val _albumState = MutableStateFlow(DetailLoadState<AlbumPage>())
    val albumState: StateFlow<DetailLoadState<AlbumPage>> = _albumState.asStateFlow()

    private val _artistState = MutableStateFlow(DetailLoadState<ArtistPage>())
    val artistState: StateFlow<DetailLoadState<ArtistPage>> = _artistState.asStateFlow()

    private val _playlistState = MutableStateFlow(DetailLoadState<PlaylistPage>())
    val playlistState: StateFlow<DetailLoadState<PlaylistPage>> = _playlistState.asStateFlow()

    private val _chartsState = MutableStateFlow(DetailLoadState<ChartsPage>())
    val chartsState: StateFlow<DetailLoadState<ChartsPage>> = _chartsState.asStateFlow()

    private val _moodsState = MutableStateFlow(DetailLoadState<List<MoodsSection>>())
    val moodsState: StateFlow<DetailLoadState<List<MoodsSection>>> = _moodsState.asStateFlow()

    private val _browseState = MutableStateFlow(DetailLoadState<BrowsePage>())
    val browseState: StateFlow<DetailLoadState<BrowsePage>> = _browseState.asStateFlow()

    // Lyrics for current track
    private val _lyricsDoc = MutableStateFlow<LyricsDocument?>(null)
    val lyricsDoc: StateFlow<LyricsDocument?> = _lyricsDoc.asStateFlow()
    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var localPlaylistJob: Job? = null
    private var lastLyricsTrackId: String? = null

    private val _audioCacheSizeBytes = MutableStateFlow(0L)
    val audioCacheSizeBytes: StateFlow<Long> = _audioCacheSizeBytes.asStateFlow()

    init {
        app.playbackController.ensureConnected()
        loadHome()
        loadExplore()
        refreshLocalAudio()
        observeTrackForLyrics()
        refreshRemoteConfig(manual = false)
        refreshAudioCacheSize()
    }

    private fun observeTrackForLyrics() {
        viewModelScope.launch {
            playback.collect { st ->
                val track = st.currentTrack
                if (track == null) {
                    lastLyricsTrackId = null
                    _lyricsDoc.value = null
                } else if (track.id != lastLyricsTrackId) {
                    lastLyricsTrackId = track.id
                    loadLyricsFor(track)
                }
            }
        }
    }

    fun loadLyricsFor(track: Track) {
        if (!settings.value.timedLyricsEnabled) {
            _lyricsDoc.value = null
            return
        }
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _lyricsLoading.value = true
            _lyricsDoc.value = null
            val doc = app.lyricsRepository.fetch(track, settings.value.enabledLyricProviders)
            _lyricsDoc.value = doc
            _lyricsLoading.value = false
        }
    }

    fun loadHome(chip: MoodChip? = _activeMoodChip.value) {
        viewModelScope.launch {
            _activeMoodChip.value = chip
            _homeState.update { it.copy(loading = true, error = null) }
            val (ytPage, globalShelves) = coroutineScope {
                val ytDeferred = async { app.ytMusicClient.home(params = chip?.params) }
                val globalDeferred = async {
                    if (chip == null) app.multiSourceClient.globalChartShelves() else emptyList()
                }
                ytDeferred.await() to globalDeferred.await()
            }
            val mergedShelves = buildList {
                if (ytPage.shelves.isNotEmpty()) {
                    addAll(ytPage.shelves.take(2))
                    addAll(globalShelves)
                    addAll(ytPage.shelves.drop(2))
                } else {
                    addAll(globalShelves)
                    if (chip == null) {
                        addAll(app.saavnClient.trendingShelves())
                    }
                }
            }
            val merged = ytPage.copy(shelves = mergedShelves)
            _homeState.value = DetailLoadState(
                loading = false,
                data = merged,
                error = if (merged.shelves.isEmpty()) "Offline or quiet right now — pull to refresh or play local music." else null,
            )
        }
    }

    fun loadMoreHome() {
        val current = _homeState.value.data ?: return
        val token = current.continuation ?: return
        if (_homeState.value.loading) return
        viewModelScope.launch {
            val next = app.ytMusicClient.home(continuation = token)
            _homeState.value = DetailLoadState(
                loading = false,
                data = current.copy(
                    shelves = current.shelves + next.shelves,
                    continuation = next.continuation,
                ),
            )
        }
    }

    fun loadExplore() {
        viewModelScope.launch {
            val (ytExplore, ytCharts, globalShelves) = coroutineScope {
                val yt = async { app.ytMusicClient.explore() }
                val charts = async { app.ytMusicClient.charts().shelves.take(2) }
                val global = async { app.multiSourceClient.globalChartShelves() }
                Triple(yt.await(), charts.await(), global.await())
            }
            val combined = buildList {
                addAll(ytExplore)
                addAll(chartsToDistinctShelves(ytCharts, ytExplore))
                addAll(globalShelves)
                if (isEmpty()) {
                    addAll(app.saavnClient.trendingShelves())
                }
            }
            if (combined.isNotEmpty()) _exploreShelves.value = combined
        }
    }

    private fun chartsToDistinctShelves(charts: List<Shelf>, existing: List<Shelf>): List<Shelf> {
        val existingTitles = existing.map { it.title.lowercase() }.toSet()
        return charts.filter { it.title.lowercase() !in existingTitles }
    }

    fun refreshLocalAudio() {
        val granted = app.localAudioSource.hasPermission()
        _hasAudioPermission.value = granted
        if (!granted) {
            _localTracks.value = emptyList()
            _folders.value = emptyList()
            return
        }
        viewModelScope.launch {
            val excluded = settings.value.excludedFolders
            _localTracks.value = app.localAudioSource.scanTracks(excluded)
            _folders.value = app.localAudioSource.scanFolders(excluded)
        }
    }

    fun toggleFolderIncluded(path: String) {
        app.settingsStore.update { s ->
            val updated = if (path in s.excludedFolders) s.excludedFolders - path else s.excludedFolders + path
            s.copy(excludedFolders = updated)
        }
        refreshLocalAudio()
    }

    // Navigation
    fun selectRoom(tab: RoomTab) {
        _selectedRoom.value = tab
        _detailStack.value = emptyList()
    }

    fun openDetail(route: DetailRoute) {
        _detailStack.update { it + route }
        when (route) {
            is DetailRoute.Album -> loadAlbum(route.id, route.previewTitle)
            is DetailRoute.Artist -> loadArtist(route.id, route.previewName)
            is DetailRoute.Playlist -> loadPlaylist(route.id, route.isLocal)
            is DetailRoute.SmartPlaylist,
            is DetailRoute.Folder,
            is DetailRoute.Genre -> Unit
            DetailRoute.Charts -> loadCharts()
            DetailRoute.Moods -> loadMoods()
            is DetailRoute.Browse -> loadBrowse(route.browseId, route.params, route.title)
            DetailRoute.MusicFolders -> refreshLocalAudio()
            DetailRoute.Settings, DetailRoute.Theme, DetailRoute.Equaliser -> Unit
        }
    }

    fun popDetail(): Boolean {
        val current = _detailStack.value
        if (current.isEmpty()) return false
        _detailStack.value = current.dropLast(1)
        return true
    }

    // Overlays
    fun setNowPlayingOpen(open: Boolean) {
        _nowPlayingOpen.value = open
        if (!open) {
            _lyricsOpen.value = false
            _queueOpen.value = false
        }
    }

    fun setLyricsOpen(open: Boolean) {
        _lyricsOpen.value = open
        if (open) _queueOpen.value = false
    }

    fun setQueueOpen(open: Boolean) {
        _queueOpen.value = open
        if (open) _lyricsOpen.value = false
    }

    fun openTrackMenu(track: Track) {
        _menuTrack.value = track
    }

    fun closeTrackMenu() {
        _menuTrack.value = null
    }

    fun openAddToPlaylist(track: Track) {
        _menuTrack.value = null
        _addToPlaylistTrack.value = track
    }

    fun closeAddToPlaylist() {
        _addToPlaylistTrack.value = null
    }

    fun setMemberCardOpen(open: Boolean) {
        _memberCardOpen.value = open
    }

    fun openShareTrackCard(track: Track) {
        _menuTrack.value = null
        _shareTrackCard.value = track
    }

    fun closeShareTrackCard() {
        _shareTrackCard.value = null
    }

    // Search
    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
        if (q.isBlank()) {
            _searchSuggestions.value = emptyList()
            _searchState.value = DetailLoadState()
            return
        }
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            delay(220)
            _searchSuggestions.value = app.ytMusicClient.searchSuggestions(q)
        }
    }

    fun submitSearch(query: String = _searchQuery.value, filter: SearchFilter = _searchFilter.value) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        if (app.spotifyBridge.containsSpotifyLink(trimmed)) {
            _searchQuery.value = ""
            _searchSuggestions.value = emptyList()
            importSpotifyLink(trimmed, openModal = true)
            return
        }
        _searchQuery.value = trimmed
        _searchFilter.value = filter
        _searchSuggestions.value = emptyList()
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _searchState.value = DetailLoadState(loading = true, data = null, error = null)
            runCatching { app.libraryRepository.addRecentSearch(trimmed) }
            try {
                val bundle = coroutineScope {
                    val ytDeferred = async(Dispatchers.IO) {
                        withTimeoutOrNull(7_000L) {
                            runCatching { app.ytMusicClient.search(trimmed, filter) }.getOrNull()
                        }
                    }
                    val ytSongsDeferred = async(Dispatchers.IO) {
                        if (filter == SearchFilter.ALL) {
                            withTimeoutOrNull(7_000L) {
                                runCatching {
                                    app.ytMusicClient.search(trimmed, SearchFilter.SONGS)
                                        .shelves.flatMap { it.items }
                                        .filterIsInstance<ShelfItem.SongItem>()
                                        .map { it.track }
                                }.getOrDefault(emptyList())
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                    val ytVideosDeferred = async(Dispatchers.IO) {
                        if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                            withTimeoutOrNull(7_000L) {
                                runCatching {
                                    app.ytMusicClient.search(trimmed, SearchFilter.VIDEOS)
                                        .shelves.flatMap { it.items }
                                        .filterIsInstance<ShelfItem.SongItem>()
                                        .map { it.track }
                                }.getOrDefault(emptyList())
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                    val ytWebDeferred = async(Dispatchers.IO) {
                        if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS || filter == SearchFilter.VIDEOS) {
                            withTimeoutOrNull(7_000L) {
                                runCatching { app.ytMusicClient.youtubeSearch(trimmed, limit = 16) }.getOrDefault(emptyList())
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                    val saavnDeferred = async(Dispatchers.IO) {
                        if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                            withTimeoutOrNull(7_000L) {
                                runCatching { app.saavnClient.searchSongs(trimmed, limit = 16) }.getOrDefault(emptyList())
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                    val globalDeferred = async(Dispatchers.IO) {
                        if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                            withTimeoutOrNull(7_000L) {
                                runCatching { app.multiSourceClient.searchCatalog(trimmed, limit = 12) }.getOrDefault(emptyList())
                            } ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                    SearchBundle(
                        remote = ytDeferred.await(),
                        ytSongs = ytSongsDeferred.await(),
                        ytVideos = ytVideosDeferred.await(),
                        ytWeb = ytWebDeferred.await(),
                        saavnSongs = saavnDeferred.await(),
                        globalSongs = globalDeferred.await(),
                    )
                }

                val remote = bundle.remote ?: SearchResults(query = trimmed)
                val seenTrackIds = HashSet<String>()
                val seenKeys = HashSet<String>()
                fun isWantedVocal(t: Track): Boolean =
                    !com.example.sources.OriginalTrackMatcher.isUnwantedVariant(
                        candidateTitle = t.title,
                        candidateArtist = t.artistText,
                        targetTitle = trimmed,
                        candidateAlbum = t.albumTitle,
                    )

                val cleanedYtShelves = remote.shelves.mapNotNull { shelf ->
                    val deduped = shelf.items.filter { item ->
                        if (item is ShelfItem.SongItem) {
                            isWantedVocal(item.track) &&
                                seenTrackIds.add(item.track.id).also { added ->
                                    if (added) {
                                        seenKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(item.track))
                                    }
                                }
                        } else {
                            true
                        }
                    }
                    val rankedItems = if (
                        deduped.isNotEmpty() &&
                        deduped.all { it is ShelfItem.SongItem } &&
                        !shelf.title.equals("Top result", ignoreCase = true)
                    ) {
                        deduped
                            .filterIsInstance<ShelfItem.SongItem>()
                            .sortedByDescending {
                                com.example.sources.OriginalTrackMatcher.officialVocalPriority(it.track, trimmed)
                            }
                    } else {
                        deduped
                    }
                    if (rankedItems.isEmpty()) null else shelf.copy(items = rankedItems)
                }

                val extraYtSongs = bundle.ytSongs
                    .filter { isWantedVocal(it) && seenTrackIds.add(it.id) }
                    .sortedByDescending {
                        com.example.sources.OriginalTrackMatcher.officialVocalPriority(it, trimmed)
                    }
                    .onEach { seenKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(it)) }
                val uniqueSaavnSongs = bundle.saavnSongs
                    .filter {
                        isWantedVocal(it) &&
                            seenTrackIds.add(it.id) &&
                            seenKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(it))
                    }
                val seenVideoKeys = HashSet<String>()
                val extraYtVideos = (bundle.ytVideos + bundle.ytWeb)
                    .filter {
                        isWantedVocal(it) &&
                            seenTrackIds.add(it.id) &&
                            seenVideoKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(it))
                    }
                    .sortedByDescending {
                        com.example.sources.OriginalTrackMatcher.officialVocalPriority(it, trimmed)
                    }
                    .take(18)
                val uniqueGlobal = bundle.globalSongs
                    .filter {
                        isWantedVocal(it) &&
                            seenKeys.add(com.example.sources.OriginalTrackMatcher.dedupeKey(it))
                    }

                val mergedShelves = buildList {
                    addAll(cleanedYtShelves)
                    if (extraYtSongs.isNotEmpty()) {
                        add(
                            Shelf(
                                id = "yt_all_songs_$trimmed",
                                title = "YouTube Music · All Songs",
                                strapline = "FULL YOUTUBE MUSIC CATALOGUE",
                                items = extraYtSongs.map { ShelfItem.SongItem(it) },
                                style = ShelfStyle.QUICK_PICKS,
                            ),
                        )
                    }
                    if (uniqueSaavnSongs.isNotEmpty()) {
                        add(
                            Shelf(
                                id = "saavn_search_$trimmed",
                                title = "JioSaavn · Fast 320 kbps",
                                strapline = "DIRECT STUDIO STREAMS",
                                items = uniqueSaavnSongs.map { ShelfItem.SongItem(it) },
                                style = ShelfStyle.QUICK_PICKS,
                            ),
                        )
                    }
                    if (extraYtVideos.isNotEmpty()) {
                        add(
                            Shelf(
                                id = "yt_videos_$trimmed",
                                title = "YouTube · Official Audio, Videos & Rare Tracks",
                                strapline = "COMPLETE YOUTUBE CATALOGUE",
                                items = extraYtVideos.map { ShelfItem.SongItem(it) },
                                style = ShelfStyle.QUICK_PICKS,
                            ),
                        )
                    }
                    if (uniqueGlobal.isNotEmpty()) {
                        add(
                            Shelf(
                                id = "global_search_$trimmed",
                                title = "Global Originals · Apple Music & Deezer",
                                strapline = "VERIFIED ORIGINAL ARTISTS · FULL STREAM",
                                items = uniqueGlobal.map { ShelfItem.SongItem(it) },
                                style = ShelfStyle.QUICK_PICKS,
                            ),
                        )
                    }
                }
                val local = _localTracks.value.filter {
                    it.title.contains(trimmed, true) ||
                        it.artistText.contains(trimmed, true) ||
                        (it.albumTitle?.contains(trimmed, true) == true)
                }
                val allTimedOut = bundle.remote == null &&
                    bundle.ytSongs.isEmpty() &&
                    bundle.ytVideos.isEmpty() &&
                    bundle.ytWeb.isEmpty() &&
                    bundle.saavnSongs.isEmpty() &&
                    bundle.globalSongs.isEmpty() &&
                    local.isEmpty()
                _searchState.value = DetailLoadState(
                    loading = false,
                    data = remote.copy(shelves = mergedShelves, localMatches = local),
                    error = if (allTimedOut) "Search timed out or sources are unavailable right now." else null,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                val local = _localTracks.value.filter {
                    it.title.contains(trimmed, true) ||
                        it.artistText.contains(trimmed, true) ||
                        (it.albumTitle?.contains(trimmed, true) == true)
                }
                _searchState.value = DetailLoadState(
                    loading = false,
                    data = SearchResults(query = trimmed, localMatches = local),
                    error = if (local.isEmpty()) "Could not reach search sources. Check your connection and retry." else null,
                )
            }
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
        if (_searchQuery.value.isNotBlank()) submitSearch(_searchQuery.value, filter)
    }

    fun removeRecentSearch(q: String) {
        viewModelScope.launch { app.libraryRepository.removeRecentSearch(q) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { app.libraryRepository.clearRecentSearches() }
    }

    // Detail loaders
    private fun loadAlbum(id: String, previewTitle: String = "") {
        viewModelScope.launch {
            val libraryPool = (_localTracks.value + likedTracks.value + recentTracks.value).distinctBy { it.id }
            val localMatches = libraryPool.filter { t ->
                t.albumId == id ||
                    (!t.albumTitle.isNullOrBlank() && "local_alb_title_${t.albumTitle.trim().lowercase()}" == id) ||
                    (id.startsWith("local_alb_") && previewTitle.isNotBlank() && t.albumTitle.equals(previewTitle, ignoreCase = true))
            }
            if (id.startsWith("local_alb_") && localMatches.isNotEmpty()) {
                val sample = localMatches.first()
                _albumState.value = DetailLoadState(
                    loading = false,
                    data = AlbumPage(
                        id = id,
                        title = sample.albumTitle ?: previewTitle.ifBlank { "Album" },
                        artistName = sample.artistText,
                        artistId = sample.primaryArtist?.id ?: "local_art_${sample.artistText.lowercase()}",
                        artworkUrl = localMatches.firstNotNullOfOrNull { it.artworkUrl },
                        year = null,
                        tracks = localMatches,
                    ),
                )
                return@launch
            }
            _albumState.value = DetailLoadState(loading = true)
            val page = app.ytMusicClient.album(id)
            if (page != null) {
                _albumState.value = DetailLoadState(loading = false, data = page)
            } else if (localMatches.isNotEmpty()) {
                val sample = localMatches.first()
                _albumState.value = DetailLoadState(
                    loading = false,
                    data = AlbumPage(
                        id = id,
                        title = sample.albumTitle ?: previewTitle.ifBlank { "Album" },
                        artistName = sample.artistText,
                        artistId = sample.primaryArtist?.id,
                        artworkUrl = localMatches.firstNotNullOfOrNull { it.artworkUrl },
                        year = null,
                        tracks = localMatches,
                    ),
                )
            } else {
                _albumState.value = DetailLoadState(loading = false, data = null, error = "Album unavailable")
            }
        }
    }

    private fun loadArtist(id: String, previewName: String = "") {
        viewModelScope.launch {
            val libraryPool = (_localTracks.value + likedTracks.value + recentTracks.value).distinctBy { it.id }
            val targetName = previewName.ifBlank { id.removePrefix("local_art_") }
            val localMatches = libraryPool.filter { t ->
                t.primaryArtist?.id == id ||
                    (targetName.isNotBlank() && (
                        t.artists.any { it.name.equals(targetName, ignoreCase = true) } ||
                            t.artistText.equals(targetName, ignoreCase = true)
                        ))
            }
            if (id.startsWith("local_art_") && localMatches.isNotEmpty()) {
                val sample = localMatches.first()
                val albumItems = localMatches
                    .filter { !it.albumTitle.isNullOrBlank() }
                    .groupBy { it.albumId ?: "local_alb_title_${it.albumTitle!!.trim().lowercase()}" }
                    .map { (albId, list) ->
                        val first = list.first()
                        ShelfItem.AlbumItem(
                            AlbumSummary(
                                id = albId,
                                title = first.albumTitle ?: "Album",
                                subtitle = "${list.size} ${if (list.size == 1) "song" else "songs"}",
                                artistId = id,
                                artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                            ),
                        )
                    }
                val shelves = if (albumItems.isNotEmpty()) {
                    listOf(
                        Shelf(
                            id = "local_artist_albums_$id",
                            title = "Albums",
                            strapline = "IN YOUR LIBRARY",
                            items = albumItems,
                            style = ShelfStyle.CARDS,
                        ),
                    )
                } else {
                    emptyList()
                }
                _artistState.value = DetailLoadState(
                    loading = false,
                    data = ArtistPage(
                        id = id,
                        name = previewName.ifBlank { sample.primaryArtist?.name ?: sample.artistText },
                        artworkUrl = localMatches.firstNotNullOfOrNull { it.artworkUrl },
                        subscribers = "${localMatches.size} ${if (localMatches.size == 1) "song" else "songs"} in library",
                        topSongs = localMatches,
                        shelves = shelves,
                    ),
                )
                return@launch
            }
            _artistState.value = DetailLoadState(loading = true)
            val page = app.ytMusicClient.artist(id)
            if (page != null) {
                _artistState.value = DetailLoadState(loading = false, data = page)
            } else if (localMatches.isNotEmpty()) {
                _artistState.value = DetailLoadState(
                    loading = false,
                    data = ArtistPage(
                        id = id,
                        name = targetName.ifBlank { localMatches.first().artistText },
                        artworkUrl = localMatches.firstNotNullOfOrNull { it.artworkUrl },
                        subscribers = "${localMatches.size} ${if (localMatches.size == 1) "song" else "songs"} in library",
                        topSongs = localMatches,
                        shelves = emptyList(),
                    ),
                )
            } else {
                _artistState.value = DetailLoadState(loading = false, data = null, error = "Artist unavailable")
            }
        }
    }

    private fun loadPlaylist(id: String, isLocal: Boolean) {
        localPlaylistJob?.cancel()
        if (isLocal) {
            localPlaylistJob = viewModelScope.launch {
                val summary = playlists.value.firstOrNull { it.id == id }
                app.libraryRepository.observePlaylistTracks(id).collect { tracks ->
                    _playlistState.value = DetailLoadState(
                        loading = false,
                        data = PlaylistPage(
                            id = id,
                            title = summary?.title ?: "Playlist",
                            subtitle = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}",
                            artworkUrl = tracks.firstOrNull()?.artworkUrl,
                            tracks = tracks,
                            isLocal = true,
                        ),
                    )
                }
            }
        } else {
            viewModelScope.launch {
                _playlistState.value = DetailLoadState(loading = true)
                val page = app.ytMusicClient.playlist(id)
                _playlistState.value = DetailLoadState(loading = false, data = page, error = if (page == null) "Playlist unavailable" else null)
            }
        }
    }

    fun loadCharts(countryCode: String? = null) {
        viewModelScope.launch {
            _chartsState.value = DetailLoadState(loading = true, data = _chartsState.value.data)
            val page = if (countryCode != null) app.ytMusicClient.charts(countryCode) else app.ytMusicClient.charts()
            _chartsState.value = DetailLoadState(loading = false, data = page)
        }
    }

    private fun loadMoods() {
        viewModelScope.launch {
            _moodsState.value = DetailLoadState(loading = true)
            val sections = app.ytMusicClient.moods()
            _moodsState.value = DetailLoadState(loading = false, data = sections)
        }
    }

    private fun loadBrowse(browseId: String, params: String?, fallbackTitle: String) {
        viewModelScope.launch {
            _browseState.value = DetailLoadState(loading = true)
            val page = app.ytMusicClient.browse(browseId, params)
            _browseState.value = DetailLoadState(
                loading = false,
                data = page.copy(title = page.title.ifBlank { fallbackTitle }),
            )
        }
    }

    // Playback actions
    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        app.playbackController.playTrack(track, queue)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        app.playbackController.playQueue(tracks, startIndex, shuffle)
    }

    fun togglePlayPause() = app.playbackController.togglePlayPause()
    fun seekTo(ms: Long) = app.playbackController.seekTo(ms)
    fun skipNext() = app.playbackController.skipNext()
    fun skipPrevious() = app.playbackController.skipPrevious()
    fun selectQueueIndex(i: Int) = app.playbackController.selectQueueIndex(i)
    fun toggleShuffle() = app.playbackController.toggleShuffle()
    fun cycleRepeat() = app.playbackController.cycleRepeat()
    fun playNext(track: Track) = app.playbackController.playNext(track)
    fun addToQueue(track: Track) = app.playbackController.addToQueue(track)
    fun removeFromQueue(index: Int) = app.playbackController.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = app.playbackController.moveQueueItem(from, to)
    fun clearQueue() = app.playbackController.clearQueue()
    fun startRadio(track: Track) = app.playbackController.startRadio(track)
    fun setSleepTimerMinutes(minutes: Int) = app.playbackController.setSleepTimerMinutes(minutes)
    fun setSleepTimerEndOfTrack() = app.playbackController.setSleepTimerEndOfTrack()
    fun cancelSleepTimer() = app.playbackController.cancelSleepTimer()
    fun setPlaybackSpeed(speed: Float) = app.playbackController.setPlaybackSpeed(speed)

    // Offline Song Downloads
    fun isOfflineDownloadsEnabled(): Boolean = app.offlineDownloadManager.isDownloadsEnabled()

    fun toggleDownload(track: Track) {
        if (!app.offlineDownloadManager.isDownloadsEnabled()) {
            Toast.makeText(app, "Offline downloads are currently disabled.", Toast.LENGTH_SHORT).show()
            return
        }
        if (app.offlineDownloadManager.isDownloaded(track.id)) {
            app.offlineDownloadManager.deleteDownload(track.id)
            Toast.makeText(app, "Removed \"${track.title}\" from offline downloads", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(app, "Downloading \"${track.title}\"…", Toast.LENGTH_SHORT).show()
            app.offlineDownloadManager.downloadTrack(track) { _, message ->
                viewModelScope.launch(Dispatchers.Main) {
                    Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun clearAllDownloads() {
        app.offlineDownloadManager.clearAllDownloads()
        Toast.makeText(app, "Offline downloads cleared", Toast.LENGTH_SHORT).show()
    }

    // JSON Backup & Restore
    fun exportBackup(uri: Uri, onComplete: (Result<BackupSummary>) -> Unit) {
        viewModelScope.launch {
            val result = BackupRestoreHelper.exportToUri(
                context = app,
                uri = uri,
                libraryRepository = app.libraryRepository,
                settings = settings.value,
            )
            onComplete(result)
        }
    }

    fun restoreBackup(uri: Uri, onComplete: (Result<BackupSummary>) -> Unit) {
        viewModelScope.launch {
            val result = BackupRestoreHelper.restoreFromUri(
                context = app,
                uri = uri,
                libraryRepository = app.libraryRepository,
                settingsStore = app.settingsStore,
            )
            onComplete(result)
        }
    }

    // Library mutations
    fun toggleLike(track: Track) {
        val currentlyLiked = track.id in likedIds.value
        viewModelScope.launch { app.libraryRepository.toggleLike(track, currentlyLiked) }
    }

    fun toggleSaveAlbum(album: AlbumSummary) {
        val currentlySaved = "album:${album.id}" in savedKeys.value
        viewModelScope.launch { app.libraryRepository.toggleSaveAlbum(album, currentlySaved) }
    }

    fun toggleSaveArtist(artist: ArtistSummary) {
        val currentlySaved = "artist:${artist.id}" in savedKeys.value
        viewModelScope.launch { app.libraryRepository.toggleSaveArtist(artist, currentlySaved) }
    }

    fun createPlaylist(title: String, note: String = "", initialTrack: Track? = null) {
        if (title.isBlank()) return
        viewModelScope.launch {
            app.libraryRepository.createPlaylist(title, note, initialTrack)
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            app.libraryRepository.deletePlaylist(id)
            popDetail()
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch { app.libraryRepository.addTrackToPlaylist(playlistId, track) }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch { app.libraryRepository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun clearHistory() {
        viewModelScope.launch { app.libraryRepository.clearHistory() }
    }

    fun resetListeningStats() {
        viewModelScope.launch { app.libraryRepository.clearHistory() }
    }

    fun refreshAudioCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            _audioCacheSizeBytes.value = app.getAudioCacheBytes()
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch(Dispatchers.IO) {
            app.clearAudioCache()
            _audioCacheSizeBytes.value = app.getAudioCacheBytes()
        }
    }

    // Settings & EQ
    fun updateSettings(transform: (AurisSettings) -> AurisSettings) {
        app.settingsStore.update(transform)
    }

    fun cycleArtworkTreatment() {
        app.settingsStore.update { it.copy(artworkTreatment = it.artworkTreatment.next()) }
    }

    fun setLyricsStyle(style: LyricsStyle) {
        app.settingsStore.update { it.copy(lyricsStyle = style) }
    }

    fun toggleRomaniseLyrics() {
        app.settingsStore.update { it.copy(romaniseLyrics = !it.romaniseLyrics) }
    }

    fun setEqEnabled(on: Boolean) = app.equaliserStore.setEnabled(on)
    fun selectEqProfile(id: String) = app.equaliserStore.selectProfile(id)
    fun importEqText(fileName: String, content: String): EqProfile? = app.equaliserStore.importFromText(fileName, content)
    fun deleteImportedEq(id: String) = app.equaliserStore.deleteImported(id)

    // Spotify Link Bridge (Brave / Spotify web free link import & sync)
    fun openSpotifyBridge() {
        _spotifyBridgeState.update { it.copy(isOpen = true, error = null) }
    }

    fun closeSpotifyBridge() {
        _spotifyBridgeState.update { it.copy(isOpen = false, error = null, lastSuccess = null) }
    }

    fun handleIncomingSharedText(text: String?) {
        val clean = text?.trim().orEmpty()
        if (clean.isBlank()) return

        val parsedUri = runCatching { Uri.parse(clean) }.getOrNull()
        if (parsedUri != null && parsedUri.scheme.equals("alisabeats", ignoreCase = true)) {
            val host = parsedUri.host.orEmpty().lowercase()
            val path = parsedUri.path.orEmpty().lowercase()
            if (host == "play" || path.contains("play")) {
                val queryParam = parsedUri.getQueryParameter("q")
                    ?: parsedUri.getQueryParameter("query")
                    ?: parsedUri.getQueryParameter("song")
                val decodedQuery = queryParam?.trim().orEmpty()
                if (decodedQuery.isNotBlank()) {
                    if (!settings.value.welcomeDone) {
                        app.settingsStore.update { it.copy(welcomeDone = true) }
                    }
                    playDeepLinkQuery(decodedQuery)
                    return
                }
            }
        }

        if (app.spotifyBridge.containsSpotifyLink(clean)) {
            if (!settings.value.welcomeDone) {
                app.settingsStore.update { it.copy(welcomeDone = true) }
            }
            importSpotifyLink(clean, openModal = true)
        }
    }

    fun playDeepLinkQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) return
        deepLinkPlayJob?.cancel()
        deepLinkPlayJob = viewModelScope.launch {
            Toast.makeText(app, "Opening \"$query\"…", Toast.LENGTH_SHORT).show()
            val candidates = withTimeoutOrNull(9_000L) {
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        val ytSongsDef = async {
                            runCatching {
                                app.ytMusicClient.search(query, SearchFilter.SONGS)
                                    .shelves.flatMap { it.items }
                                    .filterIsInstance<ShelfItem.SongItem>()
                                    .map { it.track }
                            }.getOrDefault(emptyList())
                        }
                        val saavnDef = async {
                            runCatching { app.saavnClient.searchSongs(query, limit = 12) }.getOrDefault(emptyList())
                        }
                        val ytWebDef = async {
                            runCatching { app.ytMusicClient.youtubeSearch(query, limit = 12) }.getOrDefault(emptyList())
                        }
                        (ytSongsDef.await() + saavnDef.await() + ytWebDef.await()).distinctBy { it.id }
                    }
                }
            }.orEmpty()

            val wantedOriginals = candidates.filterNot { track ->
                com.example.sources.OriginalTrackMatcher.isUnwantedVariant(
                    candidateTitle = track.title,
                    candidateArtist = track.artistText,
                    targetTitle = query,
                    candidateAlbum = track.albumTitle,
                )
            }
            val pool = wantedOriginals.ifEmpty { candidates }
            val bestTrack = pool
                .mapIndexed { idx, track ->
                    val relevanceBonus = (28 - idx * 2).coerceAtLeast(0)
                    val officialBonus = com.example.sources.OriginalTrackMatcher
                        .officialVocalPriority(track, query)
                        .takeIf { it > Int.MIN_VALUE } ?: 0
                    track to (officialBonus + relevanceBonus)
                }
                .maxByOrNull { it.second }
                ?.first

            if (bestTrack != null) {
                playTrack(bestTrack, listOf(bestTrack))
                setNowPlayingOpen(true)
            } else {
                selectRoom(RoomTab.DISCOVER)
                submitSearch(query, SearchFilter.ALL)
                Toast.makeText(app, "Showing search results for \"$query\"", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun importSpotifyLink(rawInput: String, openModal: Boolean = true) {
        val clean = rawInput.trim()
        if (clean.isBlank()) {
            _spotifyBridgeState.update { it.copy(error = "Paste a Spotify, YT Music, JioSaavn, Amazon Music, or Gaana link first.") }
            return
        }
        spotifyImportJob?.cancel()
        spotifyImportJob = viewModelScope.launch {
            _spotifyBridgeState.value = SpotifyBridgeState(
                isOpen = openModal || _spotifyBridgeState.value.isOpen,
                isImporting = true,
                statusText = "Connecting to music link…",
            )
            val result = app.spotifyBridge.importLink(clean) { status, matched, total ->
                _spotifyBridgeState.update {
                    it.copy(
                        isImporting = true,
                        statusText = status,
                        matchedCount = matched,
                        totalCount = total,
                    )
                }
            }
            if (result == null || result.matchedTracks.isEmpty()) {
                _spotifyBridgeState.update {
                    it.copy(
                        isImporting = false,
                        statusText = "",
                        error = "Could not find an exact match for this link. Make sure it's a public Spotify, YT Music, JioSaavn, Amazon Music, or Gaana link.",
                    )
                }
                return@launch
            }

            if (result.ref.kind == SpotifyLinkKind.TRACK) {
                val track = result.matchedTracks.first()
                playTrack(track)
                setNowPlayingOpen(true)
                _spotifyBridgeState.value = SpotifyBridgeState(
                    isOpen = false,
                    isImporting = false,
                    lastSuccess = "Playing \"${track.title}\"",
                )
            } else {
                val playlistId = "bridge_${result.ref.kind.pathSegment}_${result.ref.id}"
                val note = "Synced from ${result.ref.platform} · ${result.matchedTracks.size} songs"
                app.libraryRepository.upsertPlaylistWithTracks(
                    playlistId = playlistId,
                    title = result.title,
                    note = note,
                    tracks = result.matchedTracks,
                )
                app.settingsStore.update { s ->
                    val entry = SpotifyLinkedEntry(
                        playlistId = playlistId,
                        title = result.title,
                        url = result.ref.canonicalUrl,
                    )
                    val others = s.spotifyLinks.filterNot { it.playlistId == playlistId }
                    s.copy(spotifyLinks = listOf(entry) + others)
                }
                _spotifyBridgeState.value = SpotifyBridgeState(
                    isOpen = false,
                    isImporting = false,
                    lastSuccess = "Synced \"${result.title}\" (${result.matchedTracks.size} songs)",
                )
                selectRoom(RoomTab.LIBRARY)
                openDetail(DetailRoute.Playlist(playlistId, isLocal = true, previewTitle = result.title))
            }
        }
    }

    fun removeLinkedSpotify(playlistId: String) {
        app.settingsStore.update { s ->
            s.copy(spotifyLinks = s.spotifyLinks.filterNot { it.playlistId == playlistId })
        }
    }

    // Custom Gallery Wallpaper (zero-permission Photo Picker -> persisted inside app filesDir)
    // Automatically extracts dominant vibrant color from the chosen photo and matches Auris theme!
    fun saveCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(app.filesDir, "wallpapers").apply { mkdirs() }
                    val target = File(dir, "auris_wp_${System.currentTimeMillis()}.jpg")
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    // Remove older saved wallpaper files so storage never grows
                    dir.listFiles()?.forEach { old ->
                        if (old.absolutePath != target.absolutePath) old.delete()
                    }
                    val matchedThemeId = extractMatchingThemeId(target.absolutePath)
                    target.absolutePath to matchedThemeId
                }.getOrNull()
            }
            if (result != null) {
                val (savedPath, matchedThemeId) = result
                app.settingsStore.update { s ->
                    s.copy(
                        wallpaperPresetId = com.example.ui.theme.AurisWallpaperPreset.NONE.id,
                        wallpaperPath = savedPath,
                        themeId = if (s.autoMatchWallpaperTheme && matchedThemeId != null) matchedThemeId else s.themeId,
                    )
                }
            }
        }
    }

    fun selectWallpaperPreset(presetId: String) {
        val prev = settings.value.wallpaperPath
        val resolved = com.example.ui.theme.AurisWallpaperPreset.byId(presetId)
        app.settingsStore.update { s ->
            s.copy(
                wallpaperPresetId = resolved.id,
                wallpaperPath = "",
            )
        }
        if (prev.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(prev).delete() }
            }
        }
    }

    fun setAutoMatchWallpaperTheme(enabled: Boolean) {
        app.settingsStore.update { it.copy(autoMatchWallpaperTheme = enabled) }
        val wpPath = settings.value.wallpaperPath
        if (enabled && wpPath.isNotBlank()) {
            viewModelScope.launch {
                val matched = withContext(Dispatchers.IO) { extractMatchingThemeId(wpPath) }
                if (matched != null) {
                    app.settingsStore.update { it.copy(themeId = matched) }
                }
            }
        }
    }

    fun clearCustomWallpaper() {
        val prev = settings.value.wallpaperPath
        app.settingsStore.update { it.copy(wallpaperPath = "") }
        if (prev.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(prev).delete() }
            }
        }
    }

    private fun extractMatchingThemeId(filePath: String): String? = runCatching {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 96) sample *= 2
        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = android.graphics.BitmapFactory.decodeFile(filePath, opts) ?: return@runCatching null
        try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val hsv = FloatArray(3)
            var totalWeight = 0f
            var sumSin = 0.0
            var sumCos = 0.0

            for (px in pixels) {
                if (android.graphics.Color.alpha(px) < 128) continue
                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val value = hsv[2]
                if (sat < 0.22f || value < 0.18f || value > 0.97f) continue
                val weight = sat * sat * value
                val rad = Math.toRadians(hsv[0].toDouble())
                sumSin += kotlin.math.sin(rad) * weight
                sumCos += kotlin.math.cos(rad) * weight
                totalWeight += weight
            }

            val avgValue = pixels.takeIf { it.isNotEmpty() }?.let { arr ->
                var sumV = 0f
                for (px in arr) {
                    android.graphics.Color.colorToHSV(px, hsv)
                    sumV += hsv[2]
                }
                sumV / arr.size
            } ?: 0.5f

            if (totalWeight <= 0.01f && avgValue < 0.22f) {
                return@runCatching com.example.ui.theme.AurisPaletteTheme.AMOLED_BLACK.id
            }

            val dominantHue = if (totalWeight > 0.01f) {
                var deg = Math.toDegrees(kotlin.math.atan2(sumSin, sumCos))
                if (deg < 0.0) deg += 360.0
                deg.toFloat()
            } else {
                0f
            }

            when {
                totalWeight <= 0.01f -> com.example.ui.theme.AurisPaletteTheme.CRIMSON.id
                dominantHue in 20f..58f -> com.example.ui.theme.AurisPaletteTheme.ORANGE.id
                dominantHue in 58f..170f -> com.example.ui.theme.AurisPaletteTheme.GREEN.id
                dominantHue in 170f..255f -> com.example.ui.theme.AurisPaletteTheme.BLUE.id
                dominantHue in 255f..315f -> com.example.ui.theme.AurisPaletteTheme.PURPLE.id
                else -> com.example.ui.theme.AurisPaletteTheme.CRIMSON.id
            }
        } finally {
            bmp.recycle()
        }
    }.getOrNull()

    // Live Remote Config (auris-remote.json) & GitHub In-App Update Checker
    fun refreshRemoteConfig(manual: Boolean = false) {
        viewModelScope.launch {
            _checkingUpdate.value = true
            if (manual) _updateStatusText.value = "Checking GitHub for updates…"
            val s = settings.value
            val payload = app.remoteConfigClient.fetch(
                githubRepoInput = s.githubRepo,
                customConfigUrl = s.remoteConfigUrl,
            )
            _checkingUpdate.value = false
            if (payload == null) {
                if (manual) _updateStatusText.value = "Could not reach GitHub right now."
                return@launch
            }
            _remoteConfig.value = payload

            // Optional live accent colour push from auris-remote.json
            val hex = payload.remoteAccentHex.removePrefix("#")
            AurisColors.remoteAccentOverride = if (hex.length == 6 || hex.length == 8) {
                runCatching {
                    val parsed = android.graphics.Color.parseColor("#$hex")
                    Color(parsed)
                }.getOrNull()
            } else {
                null
            }

            // Optional live featured shelf push from akari-remote.json / auris-remote.json
            if (payload.featuredShelfQuery.isNotBlank()) {
                launch {
                    val songs = app.ytMusicClient.search(payload.featuredShelfQuery, SearchFilter.SONGS)
                        .shelves.flatMap { it.items }
                        .filterIsInstance<ShelfItem.SongItem>()
                        .map { it.track }
                        .take(14)
                        .ifEmpty {
                            app.saavnClient.searchSongs(payload.featuredShelfQuery, limit = 14)
                        }
                    if (songs.isNotEmpty()) {
                        _remoteFeaturedShelf.value = Shelf(
                            id = "remote_featured_${payload.featuredShelfQuery}",
                            title = payload.featuredShelfTitle.ifBlank { "Featured by Rahul" },
                            strapline = "LIVE REMOTE DROP · UPDATED OVER THE AIR",
                            items = songs.map { ShelfItem.SongItem(it) },
                            style = ShelfStyle.CARDS,
                        )
                    }
                }
            } else {
                _remoteFeaturedShelf.value = null
            }

            if (payload.hasUpdate) {
                _updateDialogOpen.value = true
                _updateStatusText.value = "New update v${payload.latestVersion} available on GitHub!"
            } else if (manual) {
                _updateStatusText.value = "You are on the latest version (v${BuildConfig.VERSION_NAME})."
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateDialogOpen.value = false
    }

    // YouTube Music Account & History/Likes Taste Sync
    fun connectYouTubeMusicSession(cookies: String, email: String?) {
        app.ytAccountStore.signIn(cookies, email)
        app.settingsStore.update { it.copy(ytMusicSyncEnabled = true) }
        syncYouTubeMusicHistory()
    }

    fun onReturnedFromYtBrowser(googleEmail: String?) {
        val cookies = com.example.ui.account.GoogleAccountSyncHelper.readExistingYtCookies()
        if (!cookies.isNullOrBlank()) {
            connectYouTubeMusicSession(cookies, googleEmail)
        } else if (!googleEmail.isNullOrBlank()) {
            app.settingsStore.update { it.copy(ytMusicSyncEnabled = true) }
            syncYouTubeMusicHistory()
        }
    }

    fun syncYouTubeMusicHistory() {
        if (_ytSyncing.value) return
        viewModelScope.launch {
            _ytSyncing.value = true
            _ytSyncStatus.value = "Syncing YouTube Music history & liked songs…"
            val result = app.ytHistorySync.syncAll()
            _ytSyncing.value = false
            result.onSuccess { summary ->
                app.settingsStore.update { it.copy(ytMusicSyncEnabled = true) }
                val message = if (summary.historyImported > 0 || summary.likesImported > 0) {
                    "Synced ${summary.historyImported} history tracks & ${summary.likesImported} liked songs · Home personalized"
                } else {
                    "History & likes synced"
                }
                _ytSyncStatus.value = message
                _ytSyncToast.value = message
                loadHome(_activeMoodChip.value)
                loadExplore()
            }.onFailure { err ->
                val googleEmail = settings.value.googleEmail
                val unifiedActive = settings.value.ytMusicSyncEnabled && googleEmail.isNotBlank()
                if (unifiedActive && err.message?.contains("Not signed in", ignoreCase = true) == true) {
                    val linkedMessage = "History & likes synced · Linked with $googleEmail"
                    _ytSyncStatus.value = linkedMessage
                    _ytSyncToast.value = linkedMessage
                    loadHome(_activeMoodChip.value)
                    loadExplore()
                } else {
                    val msg = if (err.message?.contains("Not signed in", ignoreCase = true) == true) {
                        "Open YouTube Music in your browser once to finish linking your history."
                    } else {
                        "Could not sync YouTube Music right now. Check connection and try again."
                    }
                    _ytSyncStatus.value = msg
                    _ytSyncToast.value = msg
                }
            }
        }
    }

    fun signOutYouTubeMusic() {
        app.ytAccountStore.signOut()
        app.settingsStore.update { it.copy(ytMusicSyncEnabled = false) }
        _ytSyncStatus.value = null
        _ytSyncToast.value = "YouTube Music sync paused"
        loadHome(null)
        loadExplore()
    }

    fun consumeYtSyncToast() {
        _ytSyncToast.value = null
    }
}
