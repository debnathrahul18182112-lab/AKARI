package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.ui.SmartPlaylistKind
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType

private enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
}

private enum class LibrarySortMode(val id: String, val label: String) {
    TITLE_ASC("title", "Title A–Z"),
    TITLE_DESC("title_desc", "Title Z–A"),
    ARTIST("artist", "Artist"),
    RECENT("recent", "Recently Added"),
    DURATION("duration", "Duration"),
    ;

    companion object {
        fun byId(id: String): LibrarySortMode = entries.firstOrNull { it.id == id } ?: TITLE_ASC
    }
}

private data class LibraryAlbumEntry(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val tracks: List<Track>,
    val addedAtMs: Long,
    val durationMs: Long,
    val isSaved: Boolean,
)

private data class LibraryFolderEntry(
    val path: String,
    val displayName: String,
    val tracks: List<Track>,
    val artworkUrl: String?,
    val addedAtMs: Long,
    val durationMs: Long,
)

private data class LibraryArtistEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val artworkUrl: String?,
    val tracks: List<Track>,
    val addedAtMs: Long,
    val durationMs: Long,
)

private data class LibraryGenreEntry(
    val name: String,
    val tracks: List<Track>,
    val artworkUrl: String?,
    val addedAtMs: Long,
    val durationMs: Long,
)

@Composable
fun LibraryScreen(
    playlists: List<PlaylistSummary>,
    likedTracks: List<Track>,
    localTracks: List<Track>,
    savedAlbums: List<AlbumSummary>,
    savedArtists: List<ArtistSummary>,
    recentTracks: List<Track>,
    topTracks: List<Track>,
    downloadedTracksCount: Int = 0,
    hasAudioPermission: Boolean,
    currentTrackId: String?,
    sortOrderId: String,
    isGridView: Boolean,
    isAlbumsGridView: Boolean,
    onChangeSortOrder: (String) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onToggleAlbumsGridView: (Boolean) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistKind) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenFolder: (String, String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenMusicFolders: () -> Unit,
    onOpenSpotifyBridge: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayQueue: (List<Track>, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val selectedTab = LibraryTab.entries[selectedTabIndex.coerceIn(0, LibraryTab.entries.lastIndex)]
    val sortMode = LibrarySortMode.byId(sortOrderId)

    val allLibraryTracks = remember(localTracks, likedTracks) {
        (localTracks + likedTracks).distinctBy { it.id }
    }

    val sortedSongs = remember(allLibraryTracks, sortMode) {
        when (sortMode) {
            LibrarySortMode.TITLE_ASC -> allLibraryTracks.sortedBy { it.title.lowercase() }
            LibrarySortMode.TITLE_DESC -> allLibraryTracks.sortedByDescending { it.title.lowercase() }
            LibrarySortMode.ARTIST -> allLibraryTracks.sortedWith(
                compareBy<Track> { it.artistText.lowercase() }.thenBy { it.title.lowercase() },
            )
            LibrarySortMode.RECENT -> allLibraryTracks.sortedByDescending { it.addedAtMs }
            LibrarySortMode.DURATION -> allLibraryTracks.sortedByDescending { it.durationMs }
        }
    }

    val albumEntries = remember(allLibraryTracks, savedAlbums, sortMode) {
        val grouped = allLibraryTracks
            .filter { !it.albumTitle.isNullOrBlank() }
            .groupBy { it.albumTitle!!.trim().lowercase() }
            .map { (_, list) ->
                val sample = list.first()
                val title = sample.albumTitle!!.trim()
                val resolvedId = sample.albumId ?: "local_alb_title_${title.lowercase()}"
                LibraryAlbumEntry(
                    id = resolvedId,
                    title = title,
                    artist = sample.artistText,
                    artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                    tracks = list,
                    addedAtMs = list.maxOfOrNull { it.addedAtMs } ?: 0L,
                    durationMs = list.sumOf { it.durationMs },
                    isSaved = savedAlbums.any { it.title.equals(title, ignoreCase = true) || it.id == resolvedId },
                )
            }
        val existingKeys = grouped.map { it.title.lowercase() }.toSet()
        val extraSaved = savedAlbums
            .filter { it.title.trim().lowercase() !in existingKeys }
            .map { alb ->
                LibraryAlbumEntry(
                    id = alb.id,
                    title = alb.title,
                    artist = alb.subtitle.ifBlank { "Saved Album" },
                    artworkUrl = alb.artworkUrl,
                    tracks = emptyList(),
                    addedAtMs = 0L,
                    durationMs = 0L,
                    isSaved = true,
                )
            }
        val combined = grouped + extraSaved
        when (sortMode) {
            LibrarySortMode.TITLE_ASC -> combined.sortedBy { it.title.lowercase() }
            LibrarySortMode.TITLE_DESC -> combined.sortedByDescending { it.title.lowercase() }
            LibrarySortMode.ARTIST -> combined.sortedWith(
                compareBy<LibraryAlbumEntry> { it.artist.lowercase() }.thenBy { it.title.lowercase() },
            )
            LibrarySortMode.RECENT -> combined.sortedByDescending { it.addedAtMs }
            LibrarySortMode.DURATION -> combined.sortedByDescending { it.durationMs }
        }
    }

    val folderEntries = remember(localTracks, sortMode) {
        val grouped = localTracks
            .groupBy { it.localFolder?.takeIf { f -> f.isNotBlank() } ?: "Music" }
            .map { (path, list) ->
                val display = path.trimEnd('/').substringAfterLast('/').ifBlank { "Music" }
                LibraryFolderEntry(
                    path = path,
                    displayName = display,
                    tracks = list,
                    artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                    addedAtMs = list.maxOfOrNull { it.addedAtMs } ?: 0L,
                    durationMs = list.sumOf { it.durationMs },
                )
            }
        when (sortMode) {
            LibrarySortMode.TITLE_ASC -> grouped.sortedBy { it.displayName.lowercase() }
            LibrarySortMode.TITLE_DESC -> grouped.sortedByDescending { it.displayName.lowercase() }
            LibrarySortMode.ARTIST -> grouped.sortedWith(
                compareBy<LibraryFolderEntry> {
                    it.tracks.firstOrNull()?.artistText?.lowercase() ?: it.displayName.lowercase()
                }.thenBy { it.displayName.lowercase() },
            )
            LibrarySortMode.RECENT -> grouped.sortedByDescending { it.addedAtMs }
            LibrarySortMode.DURATION -> grouped.sortedByDescending { it.durationMs }
        }
    }

    val artistEntries = remember(allLibraryTracks, savedArtists, sortMode) {
        val grouped = allLibraryTracks
            .groupBy { (it.primaryArtist?.name ?: it.artistText).trim().lowercase() }
            .map { (_, list) ->
                val sample = list.first()
                val name = sample.primaryArtist?.name?.takeIf { it.isNotBlank() } ?: sample.artistText
                val id = sample.primaryArtist?.id ?: "local_art_${name.trim().lowercase()}"
                LibraryArtistEntry(
                    id = id,
                    name = name,
                    subtitle = "${list.size} ${if (list.size == 1) "song" else "songs"}",
                    artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                    tracks = list,
                    addedAtMs = list.maxOfOrNull { it.addedAtMs } ?: 0L,
                    durationMs = list.sumOf { it.durationMs },
                )
            }
        val existingNames = grouped.map { it.name.trim().lowercase() }.toSet()
        val extraSaved = savedArtists
            .filter { it.name.trim().lowercase() !in existingNames }
            .map { art ->
                LibraryArtistEntry(
                    id = art.id,
                    name = art.name,
                    subtitle = art.subtitle.ifBlank { "Followed Artist" },
                    artworkUrl = art.artworkUrl,
                    tracks = emptyList(),
                    addedAtMs = 0L,
                    durationMs = 0L,
                )
            }
        val combined = grouped + extraSaved
        when (sortMode) {
            LibrarySortMode.TITLE_ASC, LibrarySortMode.ARTIST -> combined.sortedBy { it.name.lowercase() }
            LibrarySortMode.TITLE_DESC -> combined.sortedByDescending { it.name.lowercase() }
            LibrarySortMode.RECENT -> combined.sortedByDescending { it.addedAtMs }
            LibrarySortMode.DURATION -> combined.sortedByDescending { it.durationMs }
        }
    }

    val genreEntries = remember(allLibraryTracks, sortMode) {
        val grouped = allLibraryTracks
            .groupBy { it.genre?.trim()?.takeIf { g -> g.isNotBlank() } ?: "Unknown Genre" }
            .map { (genreName, list) ->
                LibraryGenreEntry(
                    name = genreName,
                    tracks = list,
                    artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                    addedAtMs = list.maxOfOrNull { it.addedAtMs } ?: 0L,
                    durationMs = list.sumOf { it.durationMs },
                )
            }
        when (sortMode) {
            LibrarySortMode.TITLE_ASC -> grouped.sortedWith(
                compareBy<LibraryGenreEntry> { it.name == "Unknown Genre" }.thenBy { it.name.lowercase() },
            )
            LibrarySortMode.TITLE_DESC -> grouped.sortedWith(
                compareBy<LibraryGenreEntry> { it.name == "Unknown Genre" }.thenByDescending { it.name.lowercase() },
            )
            LibrarySortMode.ARTIST -> grouped.sortedWith(
                compareBy<LibraryGenreEntry> { it.name == "Unknown Genre" }
                    .thenBy { it.tracks.firstOrNull()?.artistText?.lowercase() ?: it.name.lowercase() }
                    .thenBy { it.name.lowercase() },
            )
            LibrarySortMode.RECENT -> grouped.sortedByDescending { it.addedAtMs }
            LibrarySortMode.DURATION -> grouped.sortedByDescending { it.durationMs }
        }
    }

    val activeGridFlag = if (selectedTab == LibraryTab.ALBUMS) isAlbumsGridView else isGridView
    val toggleActiveGrid = {
        if (selectedTab == LibraryTab.ALBUMS) {
            onToggleAlbumsGridView(!isAlbumsGridView)
        } else {
            onToggleGridView(!isGridView)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
    ) {
        // Clean Top Bar (Theme icon shortcut, Search icon, Settings icon >= 48.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Library",
                style = AurisType.WordmarkScript.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AurisColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onOpenTheme,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("top_wallpaper_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Theme and wallpapers",
                        tint = AurisColors.Ink,
                    )
                }
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("library_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = AurisColors.Ink,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("top_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = AurisColors.Ink,
                    )
                }
            }
        }

        // Scrollable 6-Tab Bar with active white underline indicator
        LibraryTabBar(
            tabs = LibraryTab.entries,
            selectedIndex = selectedTabIndex,
            onSelectTab = { selectedTabIndex = it },
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("library_list"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedTab != LibraryTab.PLAYLISTS) {
                val countLabel = when (selectedTab) {
                    LibraryTab.SONGS -> formatCount(sortedSongs.size, "Song", "Songs")
                    LibraryTab.FOLDERS -> formatCount(folderEntries.size, "Folder", "Folders")
                    LibraryTab.ALBUMS -> formatCount(albumEntries.size, "Album", "Albums")
                    LibraryTab.ARTISTS -> formatCount(artistEntries.size, "Artist", "Artists")
                    LibraryTab.GENRES -> formatCount(genreEntries.size, "Genre", "Genres")
                    LibraryTab.PLAYLISTS -> ""
                }
                item(key = "controls_row_${selectedTab.name}") {
                    LibraryHeaderControlsRow(
                        countText = countLabel,
                        isGridView = activeGridFlag,
                        sortMode = sortMode,
                        sortMenuExpanded = showSortMenu,
                        onOpenSortMenu = { showSortMenu = true },
                        onDismissSortMenu = { showSortMenu = false },
                        onSelectSort = { mode ->
                            onChangeSortOrder(mode.id)
                            showSortMenu = false
                        },
                        onToggleView = toggleActiveGrid,
                    )
                }
            }

            when (selectedTab) {
                // 1. SONGS TAB
                LibraryTab.SONGS -> {
                    if (sortedSongs.isNotEmpty()) {
                        item(key = "songs_play_shuffle") {
                            LibraryPlayShuffleRow(
                                onPlayAll = { onPlayQueue(sortedSongs, false) },
                                onShuffle = { onPlayQueue(sortedSongs, true) },
                            )
                        }
                    }

                    if (!hasAudioPermission) {
                        item(key = "songs_local_perm") {
                            LocalPermissionBanner(onRequestAudioPermission = onRequestAudioPermission)
                        }
                    }

                    if (sortedSongs.isEmpty() && hasAudioPermission) {
                        item(key = "songs_empty") {
                            EmptyLibraryCard(
                                title = "No songs yet",
                                body = "Local audio files in your Music folders and liked songs will appear here.",
                            )
                        }
                    } else if (activeGridFlag) {
                        val rows = sortedSongs.chunked(2)
                        items(rows.size, key = { idx -> "song_grid_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TrackGridCard(
                                    track = pair[0],
                                    isPlaying = pair[0].id == currentTrackId,
                                    onClick = { onPlayTrack(pair[0], sortedSongs) },
                                    onMoreClick = { onTrackMore(pair[0]) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (pair.size > 1) {
                                    TrackGridCard(
                                        track = pair[1],
                                        isPlaying = pair[1].id == currentTrackId,
                                        onClick = { onPlayTrack(pair[1], sortedSongs) },
                                        onMoreClick = { onTrackMore(pair[1]) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(sortedSongs, key = { "song_${it.id}" }) { track ->
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentTrackId,
                                onClick = { onPlayTrack(track, sortedSongs) },
                                onMoreClick = { onTrackMore(track) },
                            )
                        }
                    }
                }

                // 2. PLAYLISTS TAB
                LibraryTab.PLAYLISTS -> {
                    item(key = "playlists_header_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatCount(5 + playlists.size, "Playlist", "Playlists"),
                                style = AurisType.SectionHeader.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AurisColors.InkSecondary,
                                ),
                            )
                            IconButton(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("library_create_playlist_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New playlist",
                                    tint = AurisColors.Ink,
                                )
                            }
                        }
                    }

                    // 5 Pinned Smart Playlists
                    item(key = "smart_playlists") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmartPlaylistRow(
                                title = SmartPlaylistKind.FAVOURITES.title,
                                countText = formatCount(likedTracks.size, "song", "songs"),
                                icon = Icons.Rounded.Favorite,
                                onClick = { onOpenSmartPlaylist(SmartPlaylistKind.FAVOURITES) },
                            )
                            SmartPlaylistRow(
                                title = SmartPlaylistKind.DOWNLOADS.title,
                                countText = formatCount(downloadedTracksCount, "song", "songs"),
                                icon = Icons.Rounded.DownloadDone,
                                onClick = { onOpenSmartPlaylist(SmartPlaylistKind.DOWNLOADS) },
                            )
                            SmartPlaylistRow(
                                title = SmartPlaylistKind.RECENTLY_ADDED.title,
                                countText = formatCount(allLibraryTracks.size, "song", "songs"),
                                icon = Icons.Rounded.Schedule,
                                onClick = { onOpenSmartPlaylist(SmartPlaylistKind.RECENTLY_ADDED) },
                            )
                            SmartPlaylistRow(
                                title = SmartPlaylistKind.RECENTLY_PLAYED.title,
                                countText = formatCount(recentTracks.size, "song", "songs"),
                                icon = Icons.Rounded.History,
                                onClick = { onOpenSmartPlaylist(SmartPlaylistKind.RECENTLY_PLAYED) },
                            )
                            SmartPlaylistRow(
                                title = SmartPlaylistKind.TOP_TRACKS.title,
                                countText = formatCount(topTracks.size, "song", "songs"),
                                icon = Icons.Rounded.TrendingUp,
                                onClick = { onOpenSmartPlaylist(SmartPlaylistKind.TOP_TRACKS) },
                            )
                        }
                    }

                    item(key = "playlists_bridge_row") {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                            GlassPillButton(
                                text = "Import from Spotify · YT · Saavn · Gaana",
                                leadingIcon = Icons.Rounded.Link,
                                onClick = onOpenSpotifyBridge,
                                testTag = "library_spotify_bridge_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    item(key = "user_playlists_label") {
                        Text(
                            text = "Your Playlists",
                            style = AurisType.SectionHeader.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AurisColors.Ink,
                            ),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }

                    if (playlists.isEmpty()) {
                        item(key = "empty_playlists") {
                            EmptyLibraryCard(
                                title = "No playlists yet",
                                body = "Tap + above to create a playlist for your YouTube Music, JioSaavn, and local songs.",
                            )
                        }
                    } else {
                        items(playlists, key = { "pl_${it.id}" }) { pl ->
                            UserPlaylistRow(
                                playlist = pl,
                                onClick = { onOpenPlaylist(pl) },
                                onDelete = { onDeletePlaylist(pl.id) },
                            )
                        }
                    }
                }

                // 3. FOLDERS TAB
                LibraryTab.FOLDERS -> {
                    item(key = "folders_manage_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            GlassPillButton(
                                text = "Manage Scan Folders",
                                leadingIcon = Icons.Rounded.FolderOpen,
                                onClick = onOpenMusicFolders,
                                testTag = "library_folders_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (!hasAudioPermission) {
                        item(key = "folders_perm") {
                            LocalPermissionBanner(onRequestAudioPermission = onRequestAudioPermission)
                        }
                    } else if (folderEntries.isEmpty()) {
                        item(key = "folders_empty") {
                            EmptyLibraryCard(
                                title = "No audio folders found",
                                body = "Local audio folders on your device will appear here once music is detected.",
                            )
                        }
                    } else if (activeGridFlag) {
                        val rows = folderEntries.chunked(2)
                        items(rows.size, key = { idx -> "folder_grid_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CollectionGridCard(
                                    title = pair[0].displayName,
                                    subtitle = formatCount(pair[0].tracks.size, "song", "songs"),
                                    artworkUrl = pair[0].artworkUrl,
                                    seed = pair[0].path,
                                    fallbackIcon = Icons.Rounded.Folder,
                                    onClick = { onOpenFolder(pair[0].path, pair[0].displayName) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (pair.size > 1) {
                                    CollectionGridCard(
                                        title = pair[1].displayName,
                                        subtitle = formatCount(pair[1].tracks.size, "song", "songs"),
                                        artworkUrl = pair[1].artworkUrl,
                                        seed = pair[1].path,
                                        fallbackIcon = Icons.Rounded.Folder,
                                        onClick = { onOpenFolder(pair[1].path, pair[1].displayName) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(folderEntries, key = { "folder_${it.path}" }) { folder ->
                            CollectionListRow(
                                title = folder.displayName,
                                subtitle = "${folder.path} · ${formatCount(folder.tracks.size, "song", "songs")}",
                                icon = Icons.Rounded.Folder,
                                artworkUrl = folder.artworkUrl,
                                seed = folder.path,
                                onClick = { onOpenFolder(folder.path, folder.displayName) },
                            )
                        }
                    }
                }

                // 4. ALBUMS TAB
                LibraryTab.ALBUMS -> {
                    if (albumEntries.isEmpty()) {
                        item(key = "albums_empty") {
                            EmptyLibraryCard(
                                title = "No albums yet",
                                body = "Albums from your local library and saved albums will appear here.",
                            )
                        }
                    } else if (activeGridFlag) {
                        val rows = albumEntries.chunked(2)
                        items(rows.size, key = { idx -> "album_grid_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AlbumCoverGridCard(
                                    album = pair[0],
                                    onOpen = {
                                        onOpenAlbum(
                                            AlbumSummary(
                                                id = pair[0].id,
                                                title = pair[0].title,
                                                subtitle = pair[0].artist,
                                                artworkUrl = pair[0].artworkUrl,
                                            ),
                                        )
                                    },
                                    onPlay = {
                                        if (pair[0].tracks.isNotEmpty()) {
                                            onPlayQueue(pair[0].tracks, false)
                                        } else {
                                            onOpenAlbum(
                                                AlbumSummary(
                                                    id = pair[0].id,
                                                    title = pair[0].title,
                                                    subtitle = pair[0].artist,
                                                    artworkUrl = pair[0].artworkUrl,
                                                ),
                                            )
                                        }
                                    },
                                    onShuffle = {
                                        if (pair[0].tracks.isNotEmpty()) {
                                            onPlayQueue(pair[0].tracks, true)
                                        } else {
                                            onOpenAlbum(
                                                AlbumSummary(
                                                    id = pair[0].id,
                                                    title = pair[0].title,
                                                    subtitle = pair[0].artist,
                                                    artworkUrl = pair[0].artworkUrl,
                                                ),
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (pair.size > 1) {
                                    AlbumCoverGridCard(
                                        album = pair[1],
                                        onOpen = {
                                            onOpenAlbum(
                                                AlbumSummary(
                                                    id = pair[1].id,
                                                    title = pair[1].title,
                                                    subtitle = pair[1].artist,
                                                    artworkUrl = pair[1].artworkUrl,
                                                ),
                                            )
                                        },
                                        onPlay = {
                                            if (pair[1].tracks.isNotEmpty()) {
                                                onPlayQueue(pair[1].tracks, false)
                                            } else {
                                                onOpenAlbum(
                                                    AlbumSummary(
                                                        id = pair[1].id,
                                                        title = pair[1].title,
                                                        subtitle = pair[1].artist,
                                                        artworkUrl = pair[1].artworkUrl,
                                                    ),
                                                )
                                            }
                                        },
                                        onShuffle = {
                                            if (pair[1].tracks.isNotEmpty()) {
                                                onPlayQueue(pair[1].tracks, true)
                                            } else {
                                                onOpenAlbum(
                                                    AlbumSummary(
                                                        id = pair[1].id,
                                                        title = pair[1].title,
                                                        subtitle = pair[1].artist,
                                                        artworkUrl = pair[1].artworkUrl,
                                                    ),
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(albumEntries, key = { "alb_${it.id}_${it.title}" }) { alb ->
                            AlbumListRow(
                                album = alb,
                                onOpen = {
                                    onOpenAlbum(
                                        AlbumSummary(
                                            id = alb.id,
                                            title = alb.title,
                                            subtitle = alb.artist,
                                            artworkUrl = alb.artworkUrl,
                                        ),
                                    )
                                },
                                onPlay = {
                                    if (alb.tracks.isNotEmpty()) onPlayQueue(alb.tracks, false)
                                    else onOpenAlbum(AlbumSummary(alb.id, alb.title, alb.artist, artworkUrl = alb.artworkUrl))
                                },
                                onShuffle = {
                                    if (alb.tracks.isNotEmpty()) onPlayQueue(alb.tracks, true)
                                    else onOpenAlbum(AlbumSummary(alb.id, alb.title, alb.artist, artworkUrl = alb.artworkUrl))
                                },
                            )
                        }
                    }
                }

                // 5. ARTISTS TAB
                LibraryTab.ARTISTS -> {
                    if (artistEntries.isEmpty()) {
                        item(key = "artists_empty") {
                            EmptyLibraryCard(
                                title = "No artists yet",
                                body = "Artists from your local songs, liked tracks, and followed artists will appear here.",
                            )
                        }
                    } else if (activeGridFlag) {
                        val rows = artistEntries.chunked(2)
                        items(rows.size, key = { idx -> "artist_grid_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CollectionGridCard(
                                    title = pair[0].name,
                                    subtitle = pair[0].subtitle,
                                    artworkUrl = pair[0].artworkUrl,
                                    seed = pair[0].id,
                                    fallbackIcon = Icons.Rounded.Person,
                                    isCircleArt = true,
                                    onClick = {
                                        onOpenArtist(
                                            ArtistSummary(
                                                id = pair[0].id,
                                                name = pair[0].name,
                                                subtitle = pair[0].subtitle,
                                                artworkUrl = pair[0].artworkUrl,
                                            ),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                if (pair.size > 1) {
                                    CollectionGridCard(
                                        title = pair[1].name,
                                        subtitle = pair[1].subtitle,
                                        artworkUrl = pair[1].artworkUrl,
                                        seed = pair[1].id,
                                        fallbackIcon = Icons.Rounded.Person,
                                        isCircleArt = true,
                                        onClick = {
                                            onOpenArtist(
                                                ArtistSummary(
                                                    id = pair[1].id,
                                                    name = pair[1].name,
                                                    subtitle = pair[1].subtitle,
                                                    artworkUrl = pair[1].artworkUrl,
                                                ),
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(artistEntries, key = { "art_${it.id}_${it.name}" }) { artist ->
                            CollectionListRow(
                                title = artist.name,
                                subtitle = artist.subtitle,
                                icon = Icons.Rounded.Person,
                                artworkUrl = artist.artworkUrl,
                                seed = artist.id,
                                isCircleArt = true,
                                onClick = {
                                    onOpenArtist(
                                        ArtistSummary(
                                            id = artist.id,
                                            name = artist.name,
                                            subtitle = artist.subtitle,
                                            artworkUrl = artist.artworkUrl,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }

                // 6. GENRES TAB
                LibraryTab.GENRES -> {
                    if (genreEntries.isEmpty()) {
                        item(key = "genres_empty") {
                            EmptyLibraryCard(
                                title = "No genres yet",
                                body = "Add songs or grant local music access to browse tracks grouped by genre.",
                            )
                        }
                    } else if (activeGridFlag) {
                        val rows = genreEntries.chunked(2)
                        items(rows.size, key = { idx -> "genre_grid_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CollectionGridCard(
                                    title = pair[0].name,
                                    subtitle = formatCount(pair[0].tracks.size, "song", "songs"),
                                    artworkUrl = pair[0].artworkUrl,
                                    seed = pair[0].name,
                                    fallbackIcon = Icons.Rounded.MusicNote,
                                    onClick = { onOpenGenre(pair[0].name) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (pair.size > 1) {
                                    CollectionGridCard(
                                        title = pair[1].name,
                                        subtitle = formatCount(pair[1].tracks.size, "song", "songs"),
                                        artworkUrl = pair[1].artworkUrl,
                                        seed = pair[1].name,
                                        fallbackIcon = Icons.Rounded.MusicNote,
                                        onClick = { onOpenGenre(pair[1].name) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(genreEntries, key = { "genre_${it.name}" }) { genre ->
                            CollectionListRow(
                                title = genre.name,
                                subtitle = formatCount(genre.tracks.size, "song", "songs"),
                                icon = Icons.Rounded.MusicNote,
                                artworkUrl = genre.artworkUrl,
                                seed = genre.name,
                                onClick = { onOpenGenre(genre.name) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, note ->
                onCreatePlaylist(title, note)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun LibraryTabBar(
    tabs: List<LibraryTab>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIndex
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("library_tab_${tab.name.lowercase()}")
                        .clickable { onSelectTab(idx) }
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tab.label,
                        style = AurisType.TrackTitle.copy(
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) AurisColors.Ink else AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(color = AurisColors.Hairline)
    }
}

@Composable
private fun LibraryHeaderControlsRow(
    countText: String,
    isGridView: Boolean,
    sortMode: LibrarySortMode,
    sortMenuExpanded: Boolean,
    onOpenSortMenu: () -> Unit,
    onDismissSortMenu: () -> Unit,
    onSelectSort: (LibrarySortMode) -> Unit,
    onToggleView: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = countText,
            style = AurisType.SectionHeader.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = AurisColors.InkSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .testTag("library_sort_button")
                        .clickable(onClick = onOpenSortMenu)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "Sort library items",
                        tint = AurisColors.Ink,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = sortMode.label,
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = onDismissSortMenu,
                    containerColor = AurisColors.SurfaceElevated,
                    modifier = Modifier.background(AurisColors.SurfaceElevated),
                ) {
                    LibrarySortMode.entries.forEach { mode ->
                        val active = mode == sortMode
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    style = AurisType.TrackTitle.copy(
                                        fontSize = 14.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) AurisColors.Accent else AurisColors.Ink,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingIcon = if (active) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = AurisColors.Accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else null,
                            onClick = { onSelectSort(mode) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("library_sort_option_${mode.id}"),
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleView,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("library_view_toggle_button"),
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                    tint = AurisColors.Ink,
                )
            }
        }
    }
}

@Composable
fun LibraryPlayShuffleRow(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LibraryActionPill(
            text = "Play",
            icon = Icons.Rounded.PlayArrow,
            iconTint = AurisColors.Accent,
            onClick = onPlayAll,
            modifier = Modifier.weight(1f),
        )
        LibraryActionPill(
            text = "Shuffle",
            icon = Icons.Rounded.Shuffle,
            iconTint = AurisColors.Ink,
            onClick = onShuffle,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LibraryActionPill(
    text: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = modifier
            .height(48.dp)
            .softSurface(shape = shape, elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = AurisType.TrackTitle.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = AurisColors.Ink,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun SmartPlaylistRow(
    title: String,
    countText: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AurisColors.Accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                .border(1.dp, AurisColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = AurisColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = countText,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
        )
    }
}

@Composable
private fun UserPlaylistRow(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (playlist.artworkUrl != null) {
            AurisArtwork(
                url = playlist.artworkUrl,
                contentDescription = playlist.title,
                seed = playlist.id,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.75.dp, AurisColors.Hairline, RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AurisColors.Surface, RoundedCornerShape(10.dp))
                    .border(0.75.dp, AurisColors.Hairline, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = playlist.title,
                    tint = AurisColors.InkSecondary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = playlist.subtitle.ifBlank {
                    formatCount(playlist.trackCount, "song", "songs")
                },
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Playlist options",
                    tint = AurisColors.InkSecondary,
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = AurisColors.SurfaceElevated,
                modifier = Modifier.background(AurisColors.SurfaceElevated),
            ) {
                DropdownMenuItem(
                    text = { Text("Open playlist", style = AurisType.TrackTitle) },
                    onClick = {
                        menuOpen = false
                        onClick()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Delete playlist", style = AurisType.TrackTitle) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = AurisColors.InkSecondary,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumCoverGridCard(
    album: LibraryAlbumEntry,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    var menuOpen by remember { mutableStateOf(false) }
    val countLabel = if (album.tracks.isNotEmpty()) {
        formatCount(album.tracks.size, "song", "songs")
    } else {
        album.artist
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onOpen),
    ) {
        AurisArtwork(
            url = album.artworkUrl,
            contentDescription = album.title,
            seed = album.id,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.25f),
                            Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = AurisType.TrackTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = countLabel,
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 12.sp,
                        color = AurisColors.InkSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Album options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = AurisColors.SurfaceElevated,
                    modifier = Modifier.background(AurisColors.SurfaceElevated),
                ) {
                    DropdownMenuItem(
                        text = { Text("Play", style = AurisType.TrackTitle) },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = AurisColors.Ink) },
                        onClick = { menuOpen = false; onPlay() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    DropdownMenuItem(
                        text = { Text("Shuffle", style = AurisType.TrackTitle) },
                        leadingIcon = { Icon(Icons.Rounded.Shuffle, null, tint = AurisColors.Ink) },
                        onClick = { menuOpen = false; onShuffle() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                    DropdownMenuItem(
                        text = { Text("View Album", style = AurisType.TrackTitle) },
                        leadingIcon = { Icon(Icons.Rounded.Album, null, tint = AurisColors.Ink) },
                        onClick = { menuOpen = false; onOpen() },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumListRow(
    album: LibraryAlbumEntry,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    var menuOpen by remember { mutableStateOf(false) }
    val subtitle = buildString {
        append(album.artist)
        if (album.tracks.isNotEmpty()) {
            append(" · ")
            append(formatCount(album.tracks.size, "song", "songs"))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AurisArtwork(
            url = album.artworkUrl,
            contentDescription = album.title,
            seed = album.id,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(0.75.dp, AurisColors.Hairline, RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Album options",
                    tint = AurisColors.InkSecondary,
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = AurisColors.SurfaceElevated,
                modifier = Modifier.background(AurisColors.SurfaceElevated),
            ) {
                DropdownMenuItem(
                    text = { Text("Play", style = AurisType.TrackTitle) },
                    onClick = { menuOpen = false; onPlay() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("Shuffle", style = AurisType.TrackTitle) },
                    onClick = { menuOpen = false; onShuffle() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                DropdownMenuItem(
                    text = { Text("View Album", style = AurisType.TrackTitle) },
                    onClick = { menuOpen = false; onOpen() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun CollectionListRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    artworkUrl: String?,
    seed: String,
    isCircleArt: Boolean = false,
    onClick: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val artShape = if (isCircleArt) CircleShape else RoundedCornerShape(10.dp)
        if (artworkUrl != null) {
            AurisArtwork(
                url = artworkUrl,
                contentDescription = title,
                seed = seed,
                modifier = Modifier
                    .size(48.dp)
                    .clip(artShape)
                    .border(0.75.dp, AurisColors.Hairline, artShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(artShape)
                    .background(AurisColors.Accent.copy(alpha = 0.16f), artShape)
                    .border(1.dp, AurisColors.Accent.copy(alpha = 0.42f), artShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = AurisColors.Accent,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
        )
    }
}

@Composable
private fun CollectionGridCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    seed: String,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCircleArt: Boolean = false,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = modifier
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        val artShape = if (isCircleArt) CircleShape else RoundedCornerShape(12.dp)
        if (artworkUrl != null) {
            AurisArtwork(
                url = artworkUrl,
                contentDescription = title,
                seed = seed,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(artShape)
                    .border(0.75.dp, AurisColors.Hairline, artShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(artShape)
                    .background(AurisColors.Accent.copy(alpha = 0.14f), artShape)
                    .border(1.dp, AurisColors.Accent.copy(alpha = 0.35f), artShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = title,
                    tint = AurisColors.Accent,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = AurisType.TrackTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LocalPermissionBanner(onRequestAudioPermission: () -> Unit) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "On this device",
            style = AurisType.SectionEditorial.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Allow audio library access so Alya Beat can organize your local FLAC, WAV, AAC, and MP3 tracks.",
            style = AurisType.EditorialBody.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
        )
        Spacer(Modifier.height(14.dp))
        GlassPillButton(
            text = "Allow Local Music",
            filled = true,
            onClick = onRequestAudioPermission,
            testTag = "library_grant_audio_button",
        )
    }
}

@Composable
private fun EmptyLibraryCard(title: String, body: String) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .padding(20.dp),
    ) {
        Text(
            text = title,
            style = AurisType.SectionEditorial.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = AurisType.EditorialBody.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
        )
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AurisColors.SurfaceElevated,
        tonalElevation = 0.dp,
        titleContentColor = AurisColors.Ink,
        textContentColor = AurisColors.InkSecondary,
        title = {
            Text(
                text = "New playlist",
                style = AurisType.SectionEditorial.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Playlist name", style = AurisType.TrackSubtitle.copy(fontSize = 12.sp)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AurisColors.Accent,
                        unfocusedBorderColor = AurisColors.HairlineStrong,
                        focusedTextColor = AurisColors.Ink,
                        unfocusedTextColor = AurisColors.Ink,
                    ),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Description (optional)", style = AurisType.TrackSubtitle.copy(fontSize = 12.sp)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AurisColors.Accent,
                        unfocusedBorderColor = AurisColors.HairlineStrong,
                        focusedTextColor = AurisColors.Ink,
                        unfocusedTextColor = AurisColors.Ink,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onCreate(title, note) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("CREATE", style = AurisType.CapsuleCaps.copy(fontSize = 12.sp, color = AurisColors.Accent))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("CANCEL", style = AurisType.CapsuleCaps.copy(fontSize = 12.sp, color = AurisColors.InkSecondary))
            }
        },
    )
}

private fun formatCount(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"
