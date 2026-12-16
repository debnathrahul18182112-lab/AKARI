package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.PlaybackState
import com.example.remote.DynamicLabsScreen
import com.example.ui.account.YtSignInActivity
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.NeonWaveformProgress
import com.example.ui.design.aurisGlass
import com.example.ui.screens.AddToPlaylistOverlay
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.BrowseDetailScreen
import com.example.ui.screens.ChartsDetailScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EqualiserScreen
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
import com.example.ui.screens.TrackMenuOverlay
import com.example.ui.screens.UpdateAvailableOverlay
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import com.example.update.InAppUpdater
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AurisShell(vm: AurisViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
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

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.refreshLocalAudio()
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) vm.saveCustomWallpaper(uri)
    }

    val ytSignInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.syncYouTubeMusicHistory()
        }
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

    val launchYtSignIn = {
        ytSignInLauncher.launch(YtSignInActivity.intent(context))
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

    val pickWallpaper = {
        wallpaperPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val wallpaperFile = remember(settings.wallpaperPath) {
        if (settings.wallpaperPath.isNotBlank()) File(settings.wallpaperPath).takeIf { it.exists() } else null
    }
    AurisColors.hasCustomWallpaper = wallpaperFile != null

    if (!settings.welcomeDone) {
        OnboardingScreen(
            timedLyricsEnabled = settings.timedLyricsEnabled,
            hasAudioPermission = hasAudioPermission,
            onToggleTimedLyrics = { on -> vm.updateSettings { it.copy(timedLyricsEnabled = on) } },
            onRequestAudioPermission = requestAudioPerm,
            onEnter = { vm.updateSettings { it.copy(welcomeDone = true) } },
        )
        return
    }

    val activeDetail = detailStack.lastOrNull()
    val currentTrackId = playback.currentTrack?.id

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(AurisColors.Void, AurisColors.VoidBottom),
                ),
            ),
    ) {
        // Custom Gallery Wallpaper backdrop with smooth theme-tinted scrim,
        // or ambient luminous dual-orb halo when a Glowy Theme is active
        if (wallpaperFile != null) {
            AsyncImage(
                model = wallpaperFile,
                contentDescription = "Custom wallpaper backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AurisColors.Void.copy(alpha = settings.wallpaperDim)),
            )
        } else if (AurisColors.IsGlowy) {
            val glowPrimary = AurisColors.Accent
            val glowSecondary = AurisColors.GlowSecondary
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowPrimary.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowSecondary.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.68f),
                        radius = size.maxDimension * 0.65f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glowPrimary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.50f, size.height * 0.96f),
                        radius = size.maxDimension * 0.45f,
                    ),
                )
            }
        }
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
                    inAppUpdateState = inAppUpdateState,
                    ytSignedIn = ytSignedIn,
                    ytAccountEmail = ytAccountEmail,
                    ytSyncing = ytSyncing,
                    ytSyncStatus = ytSyncStatus,
                    onSignInYouTubeMusic = launchYtSignIn,
                    onSyncYouTubeMusic = vm::syncYouTubeMusicHistory,
                    onSignOutYouTubeMusic = vm::signOutYouTubeMusic,
                    onBack = { vm.popDetail() },
                    onOpenEqualiser = { vm.openDetail(DetailRoute.Equaliser) },
                    onOpenMusicFolders = { vm.openDetail(DetailRoute.MusicFolders) },
                    onOpenSpotifyBridge = vm::openSpotifyBridge,
                    onOpenLabs = { showLabs = true },
                    onPickWallpaper = pickWallpaper,
                    onClearWallpaper = vm::clearCustomWallpaper,
                    onToggleAutoMatchWallpaperTheme = vm::setAutoMatchWallpaperTheme,
                    onCheckUpdates = {
                        vm.refreshRemoteConfig(manual = true)
                        InAppUpdater.checkForUpdates(context, force = true, manual = true)
                    },
                    onOpenUpdateSheet = { InAppUpdater.openUpdateSheet() },
                    onUpdateSettings = vm::updateSettings,
                    onClearHistory = vm::clearHistory,
                    onClearSearches = vm::clearRecentSearches,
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
            when (selectedRoom) {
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
                )
                RoomTab.LIBRARY -> LibraryScreen(
                    playlists = playlists,
                    likedTracks = likedTracks,
                    localTracks = localTracks,
                    savedAlbums = savedAlbums,
                    savedArtists = savedArtists,
                    recentTracks = recentTracks,
                    hasAudioPermission = hasAudioPermission,
                    currentTrackId = currentTrackId,
                    onRequestAudioPermission = requestAudioPerm,
                    onCreatePlaylist = { title, note -> vm.createPlaylist(title, note) },
                    onOpenPlaylist = { pl -> vm.openDetail(DetailRoute.Playlist(pl.id, pl.isLocal, pl.title)) },
                    onOpenAlbum = { alb -> vm.openDetail(DetailRoute.Album(alb.id, alb.title)) },
                    onOpenArtist = { art -> vm.openDetail(DetailRoute.Artist(art.id, art.name)) },
                    onOpenMusicFolders = { vm.openDetail(DetailRoute.MusicFolders) },
                    onOpenSpotifyBridge = vm::openSpotifyBridge,
                    onPlayTrack = vm::playTrack,
                    onPlayQueue = { list, shuf -> vm.playQueue(list, 0, shuf) },
                    onTrackMore = vm::openTrackMenu,
                )
                RoomTab.PROFILE -> ProfileScreen(
                    listenerName = settings.listenerName,
                    stats = listeningStats,
                    currentTrackId = currentTrackId,
                    ytSignedIn = ytSignedIn,
                    ytSyncing = ytSyncing,
                    ytSyncStatus = ytSyncStatus,
                    onSignInYouTubeMusic = launchYtSignIn,
                    onSyncYouTubeMusic = vm::syncYouTubeMusicHistory,
                    onRenameListener = { name -> vm.updateSettings { it.copy(listenerName = name) } },
                    onOpenMemberCard = { vm.setMemberCardOpen(true) },
                    onOpenArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
                    onPlayTrack = vm::playTrack,
                    onTrackMore = vm::openTrackMenu,
                )
            }
        }

        // Top Floating Editorial Chrome (Day Capsule / Back Button + Settings Circle)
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

            if (activeDetail != DetailRoute.Settings) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeDetail == null) {
                        GlassCircleButton(
                            icon = Icons.Rounded.Wallpaper,
                            contentDescription = "Customise app wallpaper",
                            onClick = pickWallpaper,
                            size = 44.dp,
                            testTag = "top_wallpaper_button",
                        )
                    }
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

        // Floating Bottom Liquid Glass Dock (MiniPlayer + 4-Room Glass Tab Bar)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (playback.currentTrack != null) {
                MiniPlayerBar(
                    playback = playback,
                    onClick = { vm.setNowPlayingOpen(true) },
                    onTogglePlayPause = vm::togglePlayPause,
                    onSkipNext = vm::skipNext,
                )
            }

            FloatingGlassDock(
                selectedRoom = selectedRoom,
                onSelectRoom = vm::selectRoom,
            )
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
                onClose = { vm.setNowPlayingOpen(false) },
                onCycleTreatment = vm::cycleArtworkTreatment,
                onTogglePlayPause = vm::togglePlayPause,
                onSeek = vm::seekTo,
                onPrevious = vm::skipPrevious,
                onNext = vm::skipNext,
                onToggleShuffle = vm::toggleShuffle,
                onCycleRepeat = vm::cycleRepeat,
                onToggleLike = { current?.let(vm::toggleLike) },
                onOpenLyrics = { vm.setLyricsOpen(true) },
                onOpenQueue = { vm.setQueueOpen(true) },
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
                onDismiss = vm::closeTrackMenu,
                onPlayNext = { vm.playNext(t) },
                onAddToQueue = { vm.addToQueue(t) },
                onToggleLike = { vm.toggleLike(t) },
                onAddToPlaylist = { vm.openAddToPlaylist(t) },
                onStartRadio = { vm.startRadio(t) },
                onShareCard = { vm.openShareTrackCard(t) },
                onGoToAlbum = { id, title -> vm.openDetail(DetailRoute.Album(id, title)) },
                onGoToArtist = { id, name -> vm.openDetail(DetailRoute.Artist(id, name)) },
            )
        }

        // Add to Folio Overlay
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
    onSkipNext: () -> Unit,
) {
    val track = playback.currentTrack ?: return
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aurisGlass(RoundedCornerShape(22.dp), neonBorder = AurisColors.IsGlowy)
            .testTag("mini_player_bar")
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AurisArtwork(
                url = track.artworkUrl,
                contentDescription = track.title,
                seed = track.id,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = AurisType.TrackTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artistText,
                    style = AurisType.TrackSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("mini_play_pause_button"),
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = AurisColors.Ink,
                )
            }
            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.testTag("mini_next_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = AurisColors.InkSecondary,
                )
            }
        }
        // Glowing cyan-to-hot-pink reactive waveform progress along bottom edge
        if (AurisColors.IsGlowy) {
            NeonWaveformProgress(
                progress = progress,
                isPlaying = playback.isPlaying,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(AurisColors.Hairline),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(AurisColors.Accent),
                )
            }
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

    val targetPillAccent = if (
        AurisColors.IsGlowy && (selectedRoom == RoomTab.LIBRARY || selectedRoom == RoomTab.PROFILE)
    ) {
        AurisColors.GlowSecondary
    } else {
        AurisColors.Accent
    }
    val activePillColor by animateColorAsState(
        targetValue = targetPillAccent,
        label = "dock_pill_color",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .aurisGlass(CircleShape, neonBorder = AurisColors.IsGlowy)
            .padding(5.dp),
    ) {
        val tabW = maxWidth / tabs.size
        val pillOffset by animateDpAsState(
            targetValue = tabW * selectedRoom.ordinal,
            animationSpec = AurisMotion.snappy(),
            label = "dock_pill",
        )

        // Sliding luminous glass indicator pill (cyan on Listen/Discover, hot-pink on Library/Profile)
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(tabW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            activePillColor.copy(alpha = 0.36f),
                            activePillColor.copy(alpha = 0.16f),
                        ),
                    ),
                )
                .border(1.1.dp, activePillColor.copy(alpha = 0.85f), CircleShape),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { (tab, icon) ->
                val active = tab == selectedRoom
                DockTabItem(
                    tab = tab,
                    icon = icon,
                    active = active,
                    activeTint = activePillColor,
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
    activeTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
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
            tint = if (active) activeTint else AurisColors.InkSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label.uppercase(),
            style = AurisType.MicroCaps.copy(
                fontSize = 8.sp,
                letterSpacing = 1.0.sp,
                color = if (active) AurisColors.Ink else AurisColors.InkTertiary,
            ),
            maxLines = 1,
        )
    }
}
