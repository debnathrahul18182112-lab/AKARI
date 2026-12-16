package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.ui.design.AurisColophon
import com.example.ui.design.CrossedKeysEmblem
import com.example.ui.design.FolderCard
import com.example.ui.design.GlassPillButton
import com.example.ui.design.GlassSegments
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun LibraryScreen(
    playlists: List<PlaylistSummary>,
    likedTracks: List<Track>,
    localTracks: List<Track>,
    savedAlbums: List<AlbumSummary>,
    savedArtists: List<ArtistSummary>,
    recentTracks: List<Track>,
    hasAudioPermission: Boolean,
    currentTrackId: String?,
    onRequestAudioPermission: () -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenMusicFolders: () -> Unit,
    onOpenSpotifyBridge: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayQueue: (List<Track>, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
) {
    var segment by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("library_list"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CrossedKeysEmblem(size = 54.dp)
                Spacer(Modifier.height(10.dp))
                Text(text = "AKARI · ROOM III", style = AurisType.MicroCaps)
                Text(text = "Library", style = AurisType.RoomScript)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Stored solely on this device.",
                    style = AurisType.EditorialSub,
                )
            }
        }

        item(key = "segments") {
            GlassSegments(
                options = listOf("Folios", "Liked", "Phone", "Saved"),
                selectedIndex = segment,
                onSelect = { segment = it },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        when (segment) {
            // 0: Playlists (Glass Folders) + Recent History
            0 -> {
                item(key = "new_folio_btn") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassPillButton(
                                text = "New Playlist",
                                leadingIcon = Icons.Rounded.Add,
                                neonGradient = AurisColors.IsGlowy,
                                pinkLead = true,
                                onClick = { showCreateDialog = true },
                                testTag = "library_create_playlist_button",
                                modifier = Modifier.weight(1f),
                            )
                            GlassPillButton(
                                text = "Folders",
                                leadingIcon = Icons.Rounded.FolderOpen,
                                neonGradient = AurisColors.IsGlowy,
                                pinkLead = true,
                                onClick = onOpenMusicFolders,
                                testTag = "library_folders_button",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        GlassPillButton(
                            text = "Connect Spotify · YT · Saavn · Amazon · Gaana",
                            leadingIcon = Icons.Rounded.Link,
                            onClick = onOpenSpotifyBridge,
                            testTag = "library_spotify_bridge_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (playlists.isEmpty()) {
                    item(key = "empty_playlists") {
                        EmptyLibraryCard(
                            title = "No folios yet",
                            body = "Create a glass folio to collect songs from YouTube Music, JioSaavn, Spotify links, and your phone together.",
                        )
                    }
                } else {
                    item(key = "folders_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(playlists, key = { it.id }) { pl ->
                                FolderCard(
                                    title = pl.title,
                                    subtitle = pl.subtitle,
                                    previewUrls = pl.previewArtworks,
                                    onClick = { onOpenPlaylist(pl) },
                                )
                            }
                        }
                    }
                }

                if (recentTracks.isNotEmpty()) {
                    item(key = "history_header") {
                        EditorialSectionHeader(title = "Listening ledger", strapline = "RECENTLY PLAYED")
                    }
                    items(recentTracks.take(15), key = { "hist_${it.id}" }) { track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTrack(track, recentTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }

            // 1: Liked Songs
            1 -> {
                if (likedTracks.isEmpty()) {
                    item(key = "empty_liked") {
                        EmptyLibraryCard(
                            title = "No liked songs yet",
                            body = "Tap the heart in Now Playing or any track menu to keep favourites here.",
                        )
                    }
                } else {
                    item(key = "liked_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassPillButton(
                                text = "Play",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                filled = true,
                                onClick = { onPlayQueue(likedTracks, false) },
                                modifier = Modifier.weight(1f),
                            )
                            GlassPillButton(
                                text = "Shuffle",
                                leadingIcon = Icons.Rounded.Shuffle,
                                onClick = { onPlayQueue(likedTracks, true) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    items(likedTracks, key = { "liked_${it.id}" }) { track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTrack(track, likedTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }

            // 2: On This Phone (Local Audio)
            2 -> {
                if (!hasAudioPermission) {
                    item(key = "local_perm") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .aurisGlass(RoundedCornerShape(20.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(text = "On this phone", style = AurisType.SectionEditorial)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Grant audio library access so AKARI can play your local FLAC, WAV, AAC, and MP3 files.",
                                style = AurisType.EditorialBody,
                            )
                            Spacer(Modifier.height(16.dp))
                            GlassPillButton(
                                text = "Allow Local Music",
                                filled = true,
                                onClick = onRequestAudioPermission,
                                testTag = "library_grant_audio_button",
                            )
                        }
                    }
                } else if (localTracks.isEmpty()) {
                    item(key = "local_empty") {
                        EmptyLibraryCard(
                            title = "No local audio files found",
                            body = "Audio files stored in your Music or Downloads folders will appear here automatically.",
                        )
                    }
                } else {
                    item(key = "local_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassPillButton(
                                text = "Play All",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                filled = true,
                                onClick = { onPlayQueue(localTracks, false) },
                                modifier = Modifier.weight(1f),
                            )
                            GlassPillButton(
                                text = "Folders",
                                leadingIcon = Icons.Rounded.FolderOpen,
                                onClick = onOpenMusicFolders,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    items(localTracks, key = { it.id }) { track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTrack(track, localTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }

            // 3: Saved Albums & Artists
            3 -> {
                if (savedAlbums.isEmpty() && savedArtists.isEmpty()) {
                    item(key = "saved_empty") {
                        EmptyLibraryCard(
                            title = "Nothing saved yet",
                            body = "Save albums or follow artists from their pages to keep them pinned here.",
                        )
                    }
                } else {
                    if (savedAlbums.isNotEmpty()) {
                        item(key = "saved_albums") {
                            Column {
                                EditorialSectionHeader(title = "Albums", strapline = "SAVED EDITIONS")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(savedAlbums, key = { it.id }) { album ->
                                        SquareMediaCard(
                                            title = album.title,
                                            subtitle = album.subtitle,
                                            artworkUrl = album.artworkUrl,
                                            seed = album.id,
                                            onClick = { onOpenAlbum(album) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (savedArtists.isNotEmpty()) {
                        item(key = "saved_artists") {
                            Column {
                                EditorialSectionHeader(title = "Artists", strapline = "FOLLOWED")
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(savedArtists, key = { it.id }) { artist ->
                                        MonochromeArtistCard(
                                            artist = artist,
                                            onClick = { onOpenArtist(artist) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "colophon") {
            AurisColophon()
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
private fun EmptyLibraryCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .aurisGlass(
                shape = RoundedCornerShape(22.dp),
                frosted = true,
                neonBorder = AurisColors.IsGlowy,
                pinkLead = true,
            )
            .then(
                if (AurisColors.IsGlowy) {
                    Modifier.background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(
                                AurisColors.GlowSecondary.copy(alpha = 0.28f),
                                AurisColors.Accent.copy(alpha = 0.26f),
                            ),
                        ),
                    )
                } else Modifier,
            )
            .padding(22.dp),
    ) {
        Text(text = title, style = AurisType.SectionEditorial)
        Spacer(Modifier.height(6.dp))
        Text(text = body, style = AurisType.EditorialBody.copy(color = AurisColors.Ink.copy(alpha = 0.88f)))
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
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        titleContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
        textContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("New folio", style = AurisType.SectionEditorial) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title", style = AurisType.TrackSubtitle) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AurisColors.Ink,
                        unfocusedBorderColor = AurisColors.HairlineStrong,
                        focusedTextColor = AurisColors.Ink,
                        unfocusedTextColor = AurisColors.Ink,
                    ),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Editorial note (optional)", style = AurisType.TrackSubtitle) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AurisColors.Ink,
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
            ) {
                Text("CREATE", style = AurisType.CapsuleCaps)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = AurisType.CapsuleCaps.copy(color = AurisColors.InkSecondary))
            }
        },
    )
}
