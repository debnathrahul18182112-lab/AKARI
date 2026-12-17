package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.example.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.PlaybackState
import com.example.model.PlaylistPage
import com.example.remote.DynamicLabsScreen
import com.example.ui.account.GoogleAccountSyncHelper
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassCircleButton
import com.example.ui.screens.AddToPlaylistOverlay
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.BrowseDetailScreen
import com.example.ui.screens.ChartsDetailScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EqualiserScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.GenreDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LyricsOverlay
import com.example.ui.screens.MemberCardOverlay
import com.example.ui.screens.MoodsDetailScreen
import com.example.ui.screens.MusicFoldersScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QueueOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpotifyBridgeOverlay
import com.example.ui.screens.ThemeScreen
import com.example.ui.screens.TrackMenuOverlay
import com.example.ui.screens.UpdateAvailableOverlay
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.liquidGlass
import com.example.update.InAppUpdater
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AurisShell(vm: AurisViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by vm.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    val sleepTimerEndOfTrack by vm.sleepTimerEndOfTrack.collectAsStateWithLifecycle()
    val selectedRoom by vm.selectedRoom.collectAsStateWithLifecycle()
    val detailStack by vm.detailStack.collectAsStateWithLifecycle()
    val nowPlayingOpen by vm.nowPlayingOpen.collectAsStateWithLifecycle()
    val lyricsOpen by vm.lyricsOpen.collectAsStateWithLifecycle()
    val queueOpen by vm.queueOpen.collectAsStateWithLifecycle()
    val menuTrack by vm.menuTrack.collectAsStateWithLifecycle()
    val addToPlaylistTrack by vm.addToPlaylistTrack.collectAsStateWithLifecycle()
    val memberCardOpen by vm.memberCardOpen.collectAsStateWithLifecycle()
    val shareTrackCard by vm.shareTrackCard.collectAsStateWithLifecycle()
    val spotifyBridgeState by vm.spotifyBridgeState.collectAsStateWithLifecycle()
    var showLabs by remember { mutableStateOf(false) }

    val hasAudioPermission by vm.hasAudioPermission.collectAsStateWithLifecycle()
    val localTracks by vm.localTracks.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val likedTracks by vm.likedTracks.collectAsStateWithLifecycle()
    val likedIds by vm.likedIds.collectAsStateWithLifecycle()
    val recentTracks by vm.recentTracks.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val savedAlbums by vm.savedAlbums.collectAsStateWithLifecycle()
    val savedArtists by vm.savedArtists.collectAsStateWithLifecycle()
    val savedKeys by vm.savedKeys.collectAsStateWithLifecycle()
    val recentSearches by vm.recentSearches.collectAsStateWithLifecycle()
    val listeningStats by vm.listeningStats.collectAsStateWithLifecycle()

    val homeState by vm.homeState.collectAsStateWithLifecycle()
    val activeMoodChip by vm.activeMoodChip.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by vm.searchFilter.collectAsStateWithLifecycle()
    val searchSuggestions by vm.searchSuggestions.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val exploreShelves by vm.exploreShelves.collectAsStateWithLifecycle()

    val albumState by vm.albumState.collectAsStateWithLifecycle()
    val artistState by vm.artistState.collectAsStateWithLifecycle()
    val playlistState by vm.playlistState.collectAsStateWithLifecycle()
    val chartsState by vm.chartsState.collectAsStateWithLifecycle()
    val moodsState by vm.moodsState.collectAsStateWithLifecycle()
    val browseState by vm.browseState.collectAsStateWithLifecycle()

    val lyricsDoc by vm.lyricsDoc.collectAsStateWithLifecycle()
    val lyricsLoading by vm.lyricsLoading.collectAsStateWithLifecycle()

    val eqEnabled by vm.eqEnabled.collectAsStateWithLifecycle()
    val eqSelectedId by vm.eqSelectedId.collectAsStateWithLifecycle()
    val eqActiveProfile by vm.eqActiveProfile.collectAsStateWithLifecycle()
    val eqHeadphones by vm.eqHeadphones.collectAsStateWithLifecycle()
    val eqImported by vm.eqImported.collectAsStateWithLifecycle()

    val remoteConfig by vm.remoteConfig.collectAsStateWithLifecycle()
    val inAppUpdateState by InAppUpdater.state.collectAsStateWithLifecycle()
    val remoteFeaturedShelf by vm.remoteFeaturedShelf.collectAsStateWithLifecycle()

    val ytAccountCookies by vm.ytAccountCookies.collectAsStateWithLifecycle()
    val ytAccountEmail by vm.ytAccountEmail.collectAsStateWithLifecycle()
    val ytSyncing by vm.ytSyncing.collectAsStateWithLifecycle()
    val ytSyncStatus by vm.ytSyncStatus.collectAsStateWithLifecycle()
    val ytSyncToast by vm.ytSyncToast.collectAsStateWithLifecycle()
    val ytSignedIn = !ytAccountCookies.isNullOrBlank()
    val audioCacheSizeBytes by vm.audioCacheSizeBytes.collectAsStateWithLifecycle()
    val downloadedTracks by vm.downloadedTracks.collectAsStateWithLifecycle()
    val downloadedIds by vm.downloadedIds.collectAsStateWithLifecycle()
    val downloadProgress by vm.downloadProgress.collectAsStateWithLifecycle()
    val downloadedTotalBytes by vm.downloadedTotalBytes.collectAsStateWithLifecycle()
    val offlineDownloadsEnabled = remember(remoteConfig) { vm.isOfflineDownloadsEnabled() }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.refreshLocalAudio()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* MediaSession foreground notification displays once granted */ }

    val context = LocalContext.current
    LaunchedEffect(ytSyncToast) {
        val message = ytSyncToast
        if (!message.isNullOrBlank()) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            vm.consumeYtSyncToast()
        }
    }

    var awaitingYtBrowserReturn by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.googleEmail) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingYtBrowserReturn) {
                awaitingYtBrowserReturn = false
                vm.onReturnedFromYtBrowser(settings.googleEmail.takeIf { it.isNotBlank() })
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launchYtSignIn = {
        val existingCookies = GoogleAccountSyncHelper.readExistingYtCookies()
        if (!existingCookies.isNullOrBlank()) {
            vm.connectYouTubeMusicSession(
                cookies = existingCookies,
                email = settings.googleEmail.takeIf { it.isNotBlank() },
            )
        } else {
            awaitingYtBrowserReturn = true
            val opened = GoogleAccountSyncHelper.openYouTubeMusicCustomTab(context)
            if (!opened) {
                awaitingYtBrowserReturn = false
                Toast.makeText(context, "Unable to open browser for YouTube Music", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(settings.welcomeDone) {
        if (settings.welcomeDone && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val requestAudioPerm = {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermLauncher.launch(perm)
    }

    AurisColors.hasCustomWallpaper = false

    if (!settings.welcomeDone) {
        OnboardingScreen(
            onEnter = { vm.updateSettings { it.copy(welcomeDone = true) } },
        )
        return
    }

    val activeDetail = detailStack.lastOrNull()
    val currentTrackId = playback.currentTrack?.id
    val hasMiniPlayer = playback.currentTrack != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.AlyaCanvasGradient),
    ) {
        // Primary Content Canvas (Room or Detail Route)
        if (activeDetail != null) {
            when (activeDetail) {
                is DetailRoute.Album -> AlbumDetailScreen(
                    state = albumState,
                    isSaved = "album:${activeDetail.id}" in savedKeys,
                    currentTrackId = currentTrackId,
                    onBack = { vm.popDetail() },
                    onToggleSave = vm::toggleSaveAlbum,
                    onPlayTrack = vm::playTrack,
                    onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                    onTrackMore = vm::openTrackMenu,
                    onOpenArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
                    onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                )
                is DetailRoute.Artist -> ArtistDetailScreen(
                    state = artistState,
                    isSaved = "artist:${activeDetail.id}" in savedKeys,
                    currentTrackId = currentTrackId,
                    onBack = { vm.popDetail() },
                    onToggleSave = vm::toggleSaveArtist,
                    onPlayTrack = vm::playTrack,
                    onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                    onTrackMore = vm::openTrackMenu,
                    onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                    onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                    onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                    onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                    onOpenBrowse = { bid, p, t -> vm.openDetail(DetailRoute.Browse(bid, p, t)) },
                )
                is DetailRoute.Playlist -> PlaylistDetailScreen(
                    state = playlistState,
                    currentTrackId = currentTrackId,
                    onBack = { vm.popDetail() },
                    onDeleteLocal = vm::deletePlaylist,
                    onPlayTrack = vm::playTrack,
                    onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                    onTrackMore = vm::openTrackMenu,
                )
                is DetailRoute.SmartPlaylist -> {
                    val smartTracks = when (activeDetail.kind) {
                        SmartPlaylistKind.FAVOURITES -> likedTracks
                        SmartPlaylistKind.DOWNLOADS -> downloadedTracks
                        SmartPlaylistKind.RECENTLY_ADDED -> (localTracks + likedTracks)
                            .distinctBy { it.id }
                            .sortedByDescending { it.addedAtMs }
                        SmartPlaylistKind.RECENTLY_PLAYED -> recentTracks
                        SmartPlaylistKind.TOP_TRACKS -> listeningStats.topTracks.map { it.track }
                    }
                    PlaylistDetailScreen(
                        state = DetailLoadState(
                            loading = false,
                            data = PlaylistPage(
                                id = activeDetail.kind.id,
                                title = activeDetail.kind.title,
                                subtitle = "${activeDetail.kind.subtitle} · ${smartTracks.size} ${if (smartTracks.size == 1) "song" else "songs"}",
                                artworkUrl = smartTracks.firstNotNullOfOrNull { it.artworkUrl },
                                tracks = smartTracks,
                                isLocal = false,
                            ),
                        ),
                        currentTrackId = currentTrackId,
                        onBack = { vm.popDetail() },
                        onDeleteLocal = {},
                        onPlayTrack = vm::playTrack,
                        onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                        onTrackMore = vm::openTrackMenu,
                    )
                }
                is DetailRoute.Folder -> {
                    val folderTracks = remember(localTracks, activeDetail.folderPath) {
                        localTracks.filter {
                            (it.localFolder?.takeIf { f -> f.isNotBlank() } ?: "Music") == activeDetail.folderPath
                        }
                    }
                    FolderDetailScreen(
                        folderPath = activeDetail.folderPath,
                        displayName = activeDetail.displayName,
                        tracks = folderTracks,
                        currentTrackId = currentTrackId,
                        onBack = { vm.popDetail() },
                        onPlayTrack = vm::playTrack,
                        onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                        onTrackMore = vm::openTrackMenu,
                    )
                }
                is DetailRoute.Genre -> {
                    val genreTracks = remember(localTracks, likedTracks, activeDetail.genreName) {
                        (localTracks + likedTracks)
                            .distinctBy { it.id }
                            .filter {
                                (it.genre?.trim()?.takeIf { g -> g.isNotBlank() } ?: "Unknown Genre") == activeDetail.genreName
                            }
                    }
                    GenreDetailScreen(
                        genreName = activeDetail.genreName,
                        tracks = genreTracks,
                        currentTrackId = currentTrackId,
                        onBack = { vm.popDetail() },
                        onPlayTrack = vm::playTrack,
                        onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                        onTrackMore = vm::openTrackMenu,
                    )
                }
                DetailRoute.Charts -> ChartsDetailScreen(
                    state = chartsState,
                    currentTrackId = currentTrackId,
                    onBack = { vm.popDetail() },
                    onSelectCountry = { code -> vm.loadCharts(code) },
                    onPlayTrack = vm::playTrack,
                    onTrackMore = vm::openTrackMenu,
                    onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                    onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                    onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                    onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                    onOpenBrowse = { bid, p, t -> vm.openDetail(DetailRoute.Browse(bid, p, t)) },
                )
                DetailRoute.Moods -> MoodsDetailScreen(
                    state = moodsState,
                    onBack = { vm.popDetail() },
                    onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                )
                is DetailRoute.Browse -> BrowseDetailScreen(
                    state = browseState,
                    currentTrackId = currentTrackId,
                    onBack = { vm.popDetail() },
                    onPlayTrack = vm::playTrack,
                    onTrackMore = vm::openTrackMenu,
                    onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                    onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                    onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                    onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                    onOpenBrowse = { bid, p, t -> vm.openDetail(DetailRoute.Browse(bid, p, t)) },
                )
                DetailRoute.Settings -> SettingsScreen(
                    settings = settings,
                    eqEnabled = eqEnabled,
                    eqActiveProfile = eqActiveProfile,
                    listeningStats = listeningStats,
                    inAppUpdateState = inAppUpdateState,
                    ytSignedIn = ytSignedIn,
                    ytAccountEmail = ytAccountEmail,
                    ytSyncing = ytSyncing,
                    ytSyncStatus = ytSyncStatus,
                    onSignInYouTubeMusic = launchYtSignIn,
                    onSyncYouTubeMusic = vm::syncYouTubeMusicHistory,
                    onSignOutYouTubeMusic = vm::signOutYouTubeMusic,
                    onRenameListener = { name -> vm.updateSettings { it.copy(listenerName = name) } },
                    onOpenMemberCard = { vm.setMemberCardOpen(true) },
                    onBack = { vm.popDetail() },
                    onOpenTheme = { vm.openDetail(DetailRoute.Theme) },
                    onOpenEqualiser = { vm.openDetail(DetailRoute.Equaliser) },
                    onOpenMusicFolders = { vm.openDetail(DetailRoute.MusicFolders) },
                    onOpenSpotifyBridge = vm::openSpotifyBridge,
                    onOpenLabs = { showLabs = true },
                    onPickWallpaper = {},
                    onClearWallpaper = vm::clearCustomWallpaper,
                    onToggleAutoMatchWallpaperTheme = vm::setAutoMatchWallpaperTheme,
                    onCheckUpdates = {
                        vm.refreshRemoteConfig(manual = true)
                        InAppUpdater.checkForUpdates(context, force = true, manual = true)
                    },
                    onOpenUpdateSheet = { InAppUpdater.openUpdateSheet() },
                    onReplaySplash = vm::replaySplashAnimation,
                    onUpdateSettings = vm::updateSettings,
                    onClearHistory = vm::clearHistory,
                    onClearSearches = vm::clearRecentSearches,
                    audioCacheSizeBytes = audioCacheSizeBytes,
                    onClearAudioCache = vm::clearAudioCache,
                    onRefreshAudioCacheSize = vm::refreshAudioCacheSize,
                    onResetListeningStats = vm::resetListeningStats,
                    downloadedTracksCount = downloadedTracks.size,
                    downloadedTotalBytes = downloadedTotalBytes,
                    onClearOfflineDownloads = vm::clearAllDownloads,
                    onExportBackup = vm::exportBackup,
                    onRestoreBackup = vm::restoreBackup,
                )
                DetailRoute.Theme -> ThemeScreen(
                    settings = settings,
                    onBack = { vm.popDetail() },
                    onSelectTheme = { themeId -> vm.updateSettings { it.copy(themeId = themeId) } },
                    onSelectWallpaperPreset = vm::selectWallpaperPreset,
                    onPickCustomWallpaper = {},
                    onClearCustomWallpaper = vm::clearCustomWallpaper,
                    onToggleAutoMatchWallpaperTheme = vm::setAutoMatchWallpaperTheme,
                    onChangeWallpaperDim = { dim -> vm.updateSettings { it.copy(wallpaperDim = dim) } },
                )
                DetailRoute.Equaliser -> EqualiserScreen(
                    enabled = eqEnabled,
                    selectedId = eqSelectedId,
                    activeProfile = eqActiveProfile,
                    tunings = vm.eqTunings,
                    headphones = eqHeadphones,
                    imported = eqImported,
                    onBack = { vm.popDetail() },
                    onToggleEnabled = vm::setEqEnabled,
                    onSelectProfile = vm::selectEqProfile,
                    onImportText = vm::importEqText,
                    onDeleteImported = vm::deleteImportedEq,
                )
                DetailRoute.MusicFolders -> MusicFoldersScreen(
                    folders = folders,
                    hasPermission = hasAudioPermission,
                    onRequestPermission = requestAudioPerm,
                    onToggleFolder = vm::toggleFolderIncluded,
                    onBack = { vm.popDetail() },
                )
            }
        } else {
            AnimatedContent(
                targetState = selectedRoom,
                transitionSpec = {
                    (fadeIn(animationSpec = AurisMotion.alyaSpring()) +
                        scaleIn(initialScale = 0.985f, animationSpec = AurisMotion.alyaSpring()))
                        .togetherWith(fadeOut(animationSpec = tween(140)))
                },
                label = "room_tab_transition",
            ) { room ->
                when (room) {
                    RoomTab.LISTEN -> HomeScreen(
                        homeState = homeState,
                        activeMoodChip = activeMoodChip,
                        localTracks = localTracks,
                        recentTracks = recentTracks,
                        playlists = playlists,
                        currentTrackId = currentTrackId,
                        remoteConfig = remoteConfig,
                        remoteFeaturedShelf = remoteFeaturedShelf,
                        onSelectChip = vm::loadHome,
                        onRefresh = { vm.loadHome(activeMoodChip) },
                        onLoadMore = vm::loadMoreHome,
                        onPlayTrack = vm::playTrack,
                        onTrackMore = vm::openTrackMenu,
                        onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                        onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                        onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                        onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                        onOpenBrowse = { bid, p, t -> vm.openDetail(DetailRoute.Browse(bid, p, t)) },
                        onOpenCharts = { vm.openDetail(DetailRoute.Charts) },
                        onOpenMoods = { vm.openDetail(DetailRoute.Moods) },
                        onOpenTheme = { vm.openDetail(DetailRoute.Theme) },
                        onOpenSearch = { vm.selectRoom(RoomTab.DISCOVER) },
                        onOpenSettings = { vm.openDetail(DetailRoute.Settings) },
                        googleEmail = settings.googleEmail,
                        googleDisplayName = settings.googleDisplayName,
                        googlePhotoUrl = settings.googlePhotoUrl,
                        likedIds = likedIds,
                        hasMiniPlayer = hasMiniPlayer,
                        onToggleLike = vm::toggleLike,
                        onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                        onOpenProfile = { vm.selectRoom(RoomTab.PROFILE) },
                    )
                    RoomTab.DISCOVER -> DiscoverScreen(
                        query = searchQuery,
                        filter = searchFilter,
                        suggestions = searchSuggestions,
                        recentSearches = recentSearches,
                        searchState = searchState,
                        exploreShelves = exploreShelves,
                        currentTrackId = currentTrackId,
                        onQueryChange = vm::onSearchQueryChanged,
                        onSubmitSearch = { q -> vm.submitSearch(q) },
                        onSelectFilter = vm::setSearchFilter,
                        onRemoveRecent = vm::removeRecentSearch,
                        onClearRecent = vm::clearRecentSearches,
                        onOpenCharts = { vm.openDetail(DetailRoute.Charts) },
                        onOpenMoods = { vm.openDetail(DetailRoute.Moods) },
                        onPlayTrack = vm::playTrack,
                        onTrackMore = vm::openTrackMenu,
                        onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                        onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                        onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                        onOpenMood = { m -> vm.openDetail(DetailRoute.Browse(m.browseId, m.params, m.title)) },
                        onOpenBrowse = { bid, p, t -> vm.openDetail(DetailRoute.Browse(bid, p, t)) },
                        onOpenTheme = { vm.openDetail(DetailRoute.Theme) },
                        onOpenSettings = { vm.openDetail(DetailRoute.Settings) },
                        hasMiniPlayer = hasMiniPlayer,
                    )
                    RoomTab.LIBRARY -> LibraryScreen(
                        playlists = playlists,
                        likedTracks = likedTracks,
                        localTracks = localTracks,
                        savedAlbums = savedAlbums,
                        savedArtists = savedArtists,
                        recentTracks = recentTracks,
                        topTracks = listeningStats.topTracks.map { it.track },
                        downloadedTracks = downloadedTracks,
                        downloadedTracksCount = downloadedTracks.size,
                        hasAudioPermission = hasAudioPermission,
                        currentTrackId = currentTrackId,
                        sortOrderId = settings.librarySortOrder,
                        isGridView = settings.libraryGridView,
                        isAlbumsGridView = settings.albumsGridView,
                        onChangeSortOrder = { order -> vm.updateSettings { it.copy(librarySortOrder = order) } },
                        onToggleGridView = { grid -> vm.updateSettings { it.copy(libraryGridView = grid) } },
                        onToggleAlbumsGridView = { grid -> vm.updateSettings { it.copy(albumsGridView = grid) } },
                        onRequestAudioPermission = requestAudioPerm,
                        onCreatePlaylist = { title, note -> vm.createPlaylist(title, note) },
                        onDeletePlaylist = vm::deletePlaylist,
                        onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                        onOpenSmartPlaylist = { kind -> vm.openDetail(DetailRoute.SmartPlaylist(kind)) },
                        onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                        onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                        onOpenFolder = { path, name -> vm.openDetail(DetailRoute.Folder(path, name)) },
                        onOpenGenre = { genre -> vm.openDetail(DetailRoute.Genre(genre)) },
                        onOpenMusicFolders = { vm.openDetail(DetailRoute.MusicFolders) },
                        onOpenSpotifyBridge = vm::openSpotifyBridge,
                        onOpenTheme = { vm.openDetail(DetailRoute.Theme) },
                        onOpenSearch = { vm.selectRoom(RoomTab.DISCOVER) },
                        onOpenSettings = { vm.openDetail(DetailRoute.Settings) },
                        onPlayTrack = vm::playTrack,
                        onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                        onTrackMore = vm::openTrackMenu,
                        hasMiniPlayer = hasMiniPlayer,
                    )
                    RoomTab.PROFILE -> ProfileScreen(
                        settings = settings,
                        stats = listeningStats,
                        currentTrackId = currentTrackId,
                        onUpdateSettings = vm::updateSettings,
                        onOpenArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
                        onPlayTrack = vm::playTrack,
                        onTrackMore = vm::openTrackMenu,
                        onOpenTheme = { vm.openDetail(DetailRoute.Theme) },
                        onOpenSettings = { vm.openDetail(DetailRoute.Settings) },
                        hasMiniPlayer = hasMiniPlayer,
                    )
                }
            }
        }

        // Top Floating Editorial Chrome (hidden on Settings, Theme, and main tabs which provide their own headers)
        if (activeDetail != DetailRoute.Settings && activeDetail != DetailRoute.Theme) {
            if (activeDetail != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (activeDetail != null) {
                        GlassCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = { vm.popDetail() },
                            size = 44.dp,
                            testTag = "top_back_button",
                        )
                    } else {
                        Spacer(Modifier.size(1.dp))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassCircleButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            onClick = { vm.openDetail(DetailRoute.Settings) },
                            size = 44.dp,
                            testTag = "top_settings_button",
                        )
                    }
                }
            }

            // Non-touchable Bottom Fade Scrim preventing list items from peeking below nav pill or gesture bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xEB11162B),
                                Color(0xFF11162B),
                            ),
                        ),
                    ),
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(156.dp),
                )
            }

            // Floating Bottom Obsidian Dock (MiniPlayer + Floating Pill Nav Bar)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (hasMiniPlayer) {
                    MiniPlayerBar(
                        playback = playback,
                        onClick = { vm.setNowPlayingOpen(true) },
                        onTogglePlayPause = vm::togglePlayPause,
                        onOpenQueue = { vm.setQueueOpen(true) },
                    )
                }

                FloatingGlassDock(
                    selectedRoom = selectedRoom,
                    onSelectRoom = vm::selectRoom,
                )
            }
        }

        // Full-Screen Now Playing Sheet
        AnimatedVisibility(
            visible = nowPlayingOpen && playback.currentTrack != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val current = playback.currentTrack
            NowPlayingSheet(
                playback = playback,
                visualizerLevelsFlow = vm.visualizerLevels,
                isLiked = current?.id in likedIds,
                treatment = settings.artworkTreatment,
                lyricsAvailable = lyricsDoc != null && !lyricsDoc!!.isEmpty,
                lyricsDoc = lyricsDoc,
                wallpaperPresetId = settings.wallpaperPresetId,
                wallpaperPath = settings.wallpaperPath,
                wallpaperDim = settings.wallpaperDim,
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                downloadedIds = downloadedIds,
                downloadProgress = downloadProgress,
                offlineDownloadsEnabled = offlineDownloadsEnabled,
                onClose = { vm.setNowPlayingOpen(false) },
                onCycleTreatment = vm::cycleArtworkTreatment,
                onTogglePlayPause = vm::togglePlayPause,
                onSeek = vm::seekTo,
                onPrevious = vm::skipPrevious,
                onNext = vm::skipNext,
                onToggleShuffle = vm::toggleShuffle,
                onCycleRepeat = vm::cycleRepeat,
                onToggleLike = { current?.let(vm::toggleLike) },
                onAddToPlaylist = { current?.let(vm::openAddToPlaylist) },
                onOpenLyrics = { vm.setLyricsOpen(true) },
                onOpenQueue = { vm.setQueueOpen(true) },
                onOpenEqualiser = {
                    vm.setNowPlayingOpen(false)
                    vm.openDetail(DetailRoute.Equaliser)
                },
                onSetSleepTimerMinutes = vm::setSleepTimerMinutes,
                onSetSleepTimerEndOfTrack = vm::setSleepTimerEndOfTrack,
                onCancelSleepTimer = vm::cancelSleepTimer,
                onToggleDownload = vm::toggleDownload,
                onSelectPlaybackSpeed = vm::setPlaybackSpeed,
                onOpenMore = vm::openTrackMenu,
                onOpenArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
            )
        }

        // Timed Lyrics Stage
        AnimatedVisibility(
            visible = lyricsOpen && playback.currentTrack != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            LyricsOverlay(
                playback = playback,
                lyricsDoc = lyricsDoc,
                isLoading = lyricsLoading,
                style = settings.lyricsStyle,
                romanise = settings.romaniseLyrics,
                onSelectStyle = vm::setLyricsStyle,
                onToggleRomanise = vm::toggleRomaniseLyrics,
                onTogglePlayPause = vm::togglePlayPause,
                onSeek = vm::seekTo,
                onClose = { vm.setLyricsOpen(false) },
            )
        }

        // Queue Sheet
        AnimatedVisibility(
            visible = queueOpen,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) {
            QueueOverlay(
                playback = playback,
                onClose = { vm.setQueueOpen(false) },
                onSelectIndex = vm::selectQueueIndex,
                onMove = vm::moveQueueItem,
                onRemove = vm::removeFromQueue,
                onClear = vm::clearQueue,
            )
        }

        // Member Charge Card / Song Card Overlay
        val cardTrack = shareTrackCard
        if (memberCardOpen || cardTrack != null) {
            MemberCardOverlay(
                listenerName = settings.listenerName,
                stats = listeningStats,
                silverFinish = settings.cardMetallicSilver,
                featuredTrack = cardTrack,
                onToggleFinish = { silver -> vm.updateSettings { it.copy(cardMetallicSilver = silver) } },
                onClose = {
                    vm.setMemberCardOpen(false)
                    vm.closeShareTrackCard()
                },
            )
        }

        // Track Menu Overlay
        menuTrack?.let { t ->
            TrackMenuOverlay(
                track = t,
                isLiked = t.id in likedIds,
                isDownloaded = t.id in downloadedIds,
                downloadProgress = downloadProgress[t.id],
                offlineDownloadsEnabled = offlineDownloadsEnabled,
                onDismiss = vm::closeTrackMenu,
                onPlayNext = { vm.playNext(t) },
                onAddToQueue = { vm.addToQueue(t) },
                onToggleLike = { vm.toggleLike(t) },
                onAddToPlaylist = { vm.openAddToPlaylist(t) },
                onToggleDownload = { vm.toggleDownload(t) },
                onStartRadio = { vm.startRadio(t) },
                onShareCard = { vm.openShareTrackCard(t) },
                onGoToAlbum = { id, title -> vm.openDetail(DetailRoute.Album(id, title)) },
                onGoToArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
            )
        }

        // Add to Playlist Overlay
        addToPlaylistTrack?.let { t ->
            AddToPlaylistOverlay(
                track = t,
                playlists = playlists,
                onDismiss = vm::closeAddToPlaylist,
                onPickPlaylist = { pid -> vm.addTrackToPlaylist(pid, t) },
                onCreateNew = { name -> vm.createPlaylist(name, initialTrack = t) },
            )
        }

        // Spotify Link Bridge Overlay (Brave / Free Spotify links)
        if (spotifyBridgeState.isOpen) {
            SpotifyBridgeOverlay(
                state = spotifyBridgeState,
                linkedEntries = settings.spotifyLinks,
                onDismiss = vm::closeSpotifyBridge,
                onImportLink = { url -> vm.importSpotifyLink(url) },
                onOpenLinkedPlaylist = { entry ->
                    vm.closeSpotifyBridge()
                    vm.selectRoom(RoomTab.LIBRARY)
                    vm.openDetail(DetailRoute.Playlist(entry.playlistId, isLocal = true, previewTitle = entry.title))
                },
                onRemoveLinked = vm::removeLinkedSpotify,
            )
        }

        // Silent In-App APK Downloader & Updater Bottom Sheet (Root Composable)
        if (inAppUpdateState.dialogVisible && inAppUpdateState.availableUpdate != null) {
            UpdateAvailableOverlay(
                state = inAppUpdateState,
                onUpdateNow = { InAppUpdater.startDownloadAndInstall(context) },
                onDismiss = { InAppUpdater.dismissDialog() },
            )
        }

        // Eclipse Core Dynamic Labs Full-Screen Module Host
        if (showLabs) {
            DynamicLabsScreen(onBack = { showLabs = false })
        }
    }
}

@Composable
private fun MiniPlayerBar(
    playback: PlaybackState,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val track = playback.currentTrack ?: return
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val arcBg = Color.White.copy(alpha = 0.14f)
    val arcAccent = AurisColors.AlyaAccentSolid
    val shape = CircleShape
    var verticalDrag by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = shape, highOpacityDock = true)
            .testTag("mini_player_bar")
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDrag = 0f },
                    onDragCancel = { verticalDrag = 0f },
                    onDragEnd = {
                        if (verticalDrag < -36f) {
                            onClick()
                        }
                        verticalDrag = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        verticalDrag += dragAmount
                    },
                )
            }
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Circular 44.dp album artwork inside thin active progress ring
        Box(
            modifier = Modifier.size(50.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                drawArc(
                    color = arcBg,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                if (progress > 0.005f) {
                    drawArc(
                        color = arcAccent,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            AurisArtwork(
                url = track.artworkUrl,
                contentDescription = track.title,
                fallbackRes = R.mipmap.ic_launcher,
                seed = track.id,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AurisType.TrackTitle.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AurisColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = track.artistText,
                style = AurisType.TrackSubtitle.copy(
                    fontSize = 12.sp,
                    color = AurisColors.TextSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(4.dp))

        val miniPlayInteraction = remember { MutableInteractionSource() }
        val miniPlayPressed by miniPlayInteraction.collectIsPressedAsState()
        val miniPlayScale by animateFloatAsState(
            targetValue = if (miniPlayPressed) 0.88f else 1f,
            animationSpec = AurisMotion.alyaSpring(),
            label = "mini_play_scale",
        )
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = miniPlayScale
                    scaleY = miniPlayScale
                }
                .clip(CircleShape)
                .testTag("mini_play_pause_button")
                .clickable(
                    interactionSource = miniPlayInteraction,
                    indication = null,
                    onClick = onTogglePlayPause,
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle Alya Frost-Sakura ambient halo behind the Play/Pause button
            Canvas(modifier = Modifier.size(46.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x5CE9B8FF),
                            Color(0x2EF9A8D4),
                            Color.Transparent,
                        ),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AurisColors.AlyaAccentGradient, CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = AurisColors.OnAlyaAccent,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .testTag("mini_queue_button")
                .clickable(onClick = onOpenQueue),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Open queue",
                tint = AurisColors.TextSecondary,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun FloatingGlassDock(
    selectedRoom: RoomTab,
    onSelectRoom: (RoomTab) -> Unit,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val tabs = remember {
        listOf(
            RoomTab.LISTEN to Icons.Rounded.Headphones,
            RoomTab.DISCOVER to Icons.Rounded.AutoAwesome,
            RoomTab.LIBRARY to Icons.Rounded.LibraryMusic,
            RoomTab.PROFILE to Icons.Rounded.Person,
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .liquidGlass(shape = CircleShape, highOpacityDock = true)
            .padding(5.dp),
    ) {
        val tabW = maxWidth / tabs.size
        val pillOffset by animateDpAsState(
            targetValue = tabW * selectedRoom.ordinal,
            animationSpec = AurisMotion.alyaSpring(),
            label = "dock_pill",
        )

        // Frost-Sakura gradient active pill
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(tabW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(AurisColors.AlyaAccentGradient, CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { (tab, icon) ->
                val active = tab == selectedRoom
                DockTabItem(
                    tab = tab,
                    icon = icon,
                    active = active,
                    activeContentTint = AurisColors.OnAlyaAccent,
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSelectRoom(tab)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: RoomTab,
    icon: ImageVector,
    active: Boolean,
    activeContentTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconColor by animateColorAsState(
        targetValue = if (active) activeContentTint else AurisColors.TextSecondary,
        animationSpec = AurisMotion.alyaSpring(),
        label = "dock_icon_tint",
    )
    val labelColor by animateColorAsState(
        targetValue = if (active) activeContentTint else AurisColors.InkTertiary,
        animationSpec = AurisMotion.alyaSpring(),
        label = "dock_label_tint",
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1.0f,
        animationSpec = AurisMotion.alyaSpring(),
        label = "dock_item_scale",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("dock_tab_${tab.name.lowercase()}")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = iconColor,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label.uppercase(),
            style = AurisType.MicroCaps.copy(
                fontSize = 8.sp,
                letterSpacing = 0.8.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = labelColor,
            ),
            maxLines = 1,
        )
    }
}
