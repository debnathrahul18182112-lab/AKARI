package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AurisApp
import com.example.data.AurisSettings
import com.example.data.SpotifyLinkedEntry
import com.example.lyrics.LyricsDocument
import com.example.sources.SpotifyLinkKind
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

enum class RoomTab(val label: String) {
    LISTEN("Listen"),
    DISCOVER("Discover"),
    LIBRARY("Library"),
    PROFILE("Profile"),
}

sealed interface DetailRoute {
    data class Album(val id: String, val previewTitle: String = "") : DetailRoute
    data class Artist(val id: String, val previewName: String = "") : DetailRoute
    data class Playlist(val id: String, val isLocal: Boolean = false, val previewTitle: String = "") : DetailRoute
    data object Charts : DetailRoute
    data object Moods : DetailRoute
    data class Browse(val browseId: String, val params: String?, val title: String) : DetailRoute
    data object Settings : DetailRoute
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

class AurisViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AurisApp

    val settings: StateFlow<AurisSettings> = app.settingsStore.state
    val playback: StateFlow<PlaybackState> = app.playbackController.state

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
    private var lyricsJob: Job? = null
    private var localPlaylistJob: Job? = null
    private var lastLyricsTrackId: String? = null

    init {
        app.playbackController.ensureConnected()
        loadHome()
        loadExplore()
        refreshLocalAudio()
        observeTrackForLyrics()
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
            val (ytPage, saavnShelves) = coroutineScope {
                val ytDeferred = async { app.ytMusicClient.home(params = chip?.params) }
                val saavnDeferred = async {
                    if (chip == null) app.saavnClient.trendingShelves() else emptyList()
                }
                ytDeferred.await() to saavnDeferred.await()
            }
            val mergedShelves = buildList {
                if (ytPage.shelves.isNotEmpty()) {
                    add(ytPage.shelves.first())
                    addAll(saavnShelves)
                    addAll(ytPage.shelves.drop(1))
                } else {
                    addAll(saavnShelves)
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
            val (ytExplore, saavnShelves) = coroutineScope {
                val yt = async { app.ytMusicClient.explore() }
                val saavn = async { app.saavnClient.trendingShelves() }
                yt.await() to saavn.await()
            }
            val combined = ytExplore + saavnShelves
            if (combined.isNotEmpty()) _exploreShelves.value = combined
        }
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
            is DetailRoute.Album -> loadAlbum(route.id)
            is DetailRoute.Artist -> loadArtist(route.id)
            is DetailRoute.Playlist -> loadPlaylist(route.id, route.isLocal)
            DetailRoute.Charts -> loadCharts()
            DetailRoute.Moods -> loadMoods()
            is DetailRoute.Browse -> loadBrowse(route.browseId, route.params, route.title)
            DetailRoute.MusicFolders -> refreshLocalAudio()
            DetailRoute.Settings, DetailRoute.Equaliser -> Unit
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
        viewModelScope.launch {
            app.libraryRepository.addRecentSearch(trimmed)
            _searchState.value = DetailLoadState(loading = true)
            val (remote, saavnSongs) = coroutineScope {
                val ytDeferred = async { app.ytMusicClient.search(trimmed, filter) }
                val saavnDeferred = async {
                    if (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) {
                        app.saavnClient.searchSongs(trimmed, limit = 20)
                    } else {
                        emptyList()
                    }
                }
                ytDeferred.await() to saavnDeferred.await()
            }
            val mergedShelves = buildList {
                addAll(remote.shelves)
                if (saavnSongs.isNotEmpty()) {
                    add(
                        Shelf(
                            id = "saavn_search_$trimmed",
                            title = "JioSaavn · 320 kbps",
                            strapline = "DIRECT HIGH-BITRATE CATALOGUE",
                            items = saavnSongs.map { ShelfItem.SongItem(it) },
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
            _searchState.value = DetailLoadState(
                loading = false,
                data = remote.copy(shelves = mergedShelves, localMatches = local),
            )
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
    private fun loadAlbum(id: String) {
        viewModelScope.launch {
            _albumState.value = DetailLoadState(loading = true)
            val page = app.ytMusicClient.album(id)
            _albumState.value = DetailLoadState(loading = false, data = page, error = if (page == null) "Album unavailable" else null)
        }
    }

    private fun loadArtist(id: String) {
        viewModelScope.launch {
            _artistState.value = DetailLoadState(loading = true)
            val page = app.ytMusicClient.artist(id)
            _artistState.value = DetailLoadState(loading = false, data = page, error = if (page == null) "Artist unavailable" else null)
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
        if (app.spotifyBridge.containsSpotifyLink(clean)) {
            if (!settings.value.welcomeDone) {
                app.settingsStore.update { it.copy(welcomeDone = true) }
            }
            importSpotifyLink(clean, openModal = true)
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
                        error = "Could not read songs from that link. Make sure it's a public Spotify, YT Music, JioSaavn, Amazon Music, or Gaana link.",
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
}
