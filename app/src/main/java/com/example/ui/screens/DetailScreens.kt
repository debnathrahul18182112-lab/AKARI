package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumPage
import com.example.model.AlbumSummary
import com.example.model.ArtistPage
import com.example.model.ArtistSummary
import com.example.model.BrowsePage
import com.example.model.ChartsPage
import com.example.model.MoodGenreTile
import com.example.model.MoodsSection
import com.example.model.PlaylistPage
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.ui.DetailLoadState
import com.example.ui.design.AurisArtwork
import com.example.ui.design.AurisColophon
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun AlbumDetailScreen(
    state: DetailLoadState<AlbumPage>,
    isSaved: Boolean,
    currentTrackId: String?,
    onBack: () -> Unit,
    onToggleSave: (AlbumSummary) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayQueue: (List<Track>, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
) {
    BackHandler(onBack = onBack)
    val page = state.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.loading && page == null) {
            item { DetailLoadingBox() }
        } else if (page == null) {
            item { DetailErrorBox(state.error ?: "Album unavailable") }
        } else {
            item(key = "album_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                ) {
                    // Monochrome chiaroscuro album head per Auris editorial aesthetic
                    AurisArtwork(
                        url = page.artworkUrl,
                        contentDescription = page.title,
                        monochrome = true,
                        seed = page.id,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.75f),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        AurisColors.Void.copy(alpha = 0.65f),
                                        AurisColors.Void,
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = buildString {
                                append("ALBUM")
                                if (!page.year.isNullOrBlank()) append(" · ${page.year}")
                            },
                            style = AurisType.MicroCaps,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = page.title,
                            style = AurisType.SectionEditorial.copy(fontSize = 32.sp, lineHeight = 36.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = page.artistName,
                            style = AurisType.EditorialSub,
                            modifier = Modifier.clickable(enabled = page.artistId != null) {
                                page.artistId?.let { onOpenArtist(it, page.artistName) }
                            },
                        )
                    }
                }
            }

            item(key = "album_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPillButton(
                        text = "Play",
                        leadingIcon = Icons.Rounded.PlayArrow,
                        filled = true,
                        onClick = { onPlayQueue(page.tracks, false) },
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        text = "Shuffle",
                        leadingIcon = Icons.Rounded.Shuffle,
                        onClick = { onPlayQueue(page.tracks, true) },
                        modifier = Modifier.weight(1f),
                    )
                    GlassCircleButton(
                        icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove album" else "Save album",
                        onClick = {
                            onToggleSave(
                                AlbumSummary(
                                    id = page.id,
                                    title = page.title,
                                    subtitle = page.artistName,
                                    artistId = page.artistId,
                                    artworkUrl = page.artworkUrl,
                                    year = page.year,
                                ),
                            )
                        },
                    )
                }
            }

            itemsIndexed(page.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                TrackListRow(
                    track = track,
                    indexLabel = "%02d".format(idx + 1),
                    isPlaying = track.id == currentTrackId,
                    onClick = { onPlayTrack(track, page.tracks) },
                    onMoreClick = { onTrackMore(track) },
                )
            }

            if (page.otherVersions.isNotEmpty()) {
                item(key = "other_versions") {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        EditorialSectionHeader(title = "Other editions")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(page.otherVersions) { alb ->
                                SquareMediaCard(
                                    title = alb.title,
                                    subtitle = alb.subtitle,
                                    artworkUrl = alb.artworkUrl,
                                    seed = alb.id,
                                    onClick = { onOpenAlbum(alb) },
                                )
                            }
                        }
                    }
                }
            }

            item { AurisColophon() }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    state: DetailLoadState<ArtistPage>,
    isSaved: Boolean,
    currentTrackId: String?,
    onBack: () -> Unit,
    onToggleSave: (ArtistSummary) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayQueue: (List<Track>, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onOpenBrowse: (String, String?, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val page = state.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        if (state.loading && page == null) {
            item { DetailLoadingBox() }
        } else if (page == null) {
            item { DetailErrorBox(state.error ?: "Artist unavailable") }
        } else {
            item(key = "artist_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                ) {
                    AurisArtwork(
                        url = page.artworkUrl,
                        contentDescription = page.name,
                        monochrome = true,
                        seed = page.id,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.76f),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        AurisColors.Void.copy(alpha = 0.65f),
                                        AurisColors.Void,
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(text = "ARTIST", style = AurisType.MicroCaps)
                        Text(
                            text = page.name,
                            style = AurisType.RoomScript.copy(fontSize = 52.sp, lineHeight = 56.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!page.subscribers.isNullOrBlank()) {
                            Text(text = page.subscribers, style = AurisType.EditorialSub)
                        }
                    }
                }
            }

            item(key = "artist_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (page.topSongs.isNotEmpty()) {
                        GlassPillButton(
                            text = "Play",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            filled = true,
                            onClick = { onPlayQueue(page.topSongs, false) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    GlassPillButton(
                        text = if (isSaved) "Following" else "Follow",
                        onClick = {
                            onToggleSave(
                                ArtistSummary(
                                    id = page.id,
                                    name = page.name,
                                    subtitle = page.subscribers.orEmpty(),
                                    artworkUrl = page.artworkUrl,
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (page.topSongs.isNotEmpty()) {
                item(key = "top_songs_h") {
                    EditorialSectionHeader(title = "Top songs", strapline = "ESSENTIALS")
                }
                itemsIndexed(page.topSongs.take(8), key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    TrackListRow(
                        track = track,
                        indexLabel = "%02d".format(idx + 1),
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTrack(track, page.topSongs) },
                        onMoreClick = { onTrackMore(track) },
                    )
                }
            }

            items(page.shelves, key = { it.id }) { shelf ->
                RenderShelf(
                    shelf = shelf,
                    currentTrackId = currentTrackId,
                    onPlayTrack = onPlayTrack,
                    onTrackMore = onTrackMore,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenMood = onOpenMood,
                    onMoreShelf = onOpenBrowse,
                )
            }

            item { AurisColophon() }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    state: DetailLoadState<PlaylistPage>,
    currentTrackId: String?,
    onBack: () -> Unit,
    onDeleteLocal: (String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onPlayQueue: (List<Track>, Boolean) -> Unit,
    onTrackMore: (Track) -> Unit,
) {
    BackHandler(onBack = onBack)
    val page = state.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.loading && page == null) {
            item { DetailLoadingBox() }
        } else if (page == null) {
            item { DetailErrorBox(state.error ?: "Playlist unavailable") }
        } else {
            item(key = "pl_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AurisArtwork(
                        url = page.artworkUrl,
                        contentDescription = page.title,
                        seed = page.id,
                        modifier = Modifier
                            .size(190.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (page.isLocal) "LOCAL FOLIO" else "PLAYLIST",
                        style = AurisType.MicroCaps,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(text = page.title, style = AurisType.SectionEditorial.copy(fontSize = 30.sp))
                    if (!page.subtitle.isNullOrBlank()) {
                        Text(text = page.subtitle, style = AurisType.EditorialSub)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassPillButton(
                            text = "Play",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            filled = true,
                            onClick = { onPlayQueue(page.tracks, false) },
                            modifier = Modifier.weight(1f),
                        )
                        GlassPillButton(
                            text = "Shuffle",
                            leadingIcon = Icons.Rounded.Shuffle,
                            onClick = { onPlayQueue(page.tracks, true) },
                            modifier = Modifier.weight(1f),
                        )
                        if (page.isLocal) {
                            GlassCircleButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete playlist",
                                onClick = { onDeleteLocal(page.id) },
                            )
                        }
                    }
                }
            }

            if (page.tracks.isEmpty()) {
                item {
                    Text(
                        text = "This folio is empty. Add songs from any track menu.",
                        style = AurisType.EditorialBody,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                itemsIndexed(page.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    TrackListRow(
                        track = track,
                        indexLabel = "%02d".format(idx + 1),
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTrack(track, page.tracks) },
                        onMoreClick = { onTrackMore(track) },
                    )
                }
            }

            item { AurisColophon() }
        }
    }
}

@Composable
fun ChartsDetailScreen(
    state: DetailLoadState<ChartsPage>,
    currentTrackId: String?,
    onBack: () -> Unit,
    onSelectCountry: (String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onOpenBrowse: (String, String?, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val page = state.data

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "GLOBAL & REGIONAL", style = AurisType.MicroCaps)
                Text(text = "Charts", style = AurisType.RoomScript)
            }
        }

        if (page != null && page.countries.isNotEmpty()) {
            item(key = "country_picker") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(page.countries, key = { it.code }) { c ->
                        val active = c.code == page.selectedCountry.code
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .then(
                                    if (active) Modifier.background(AurisColors.Accent, CircleShape)
                                    else Modifier.aurisGlass(CircleShape),
                                )
                                .clickable { onSelectCountry(c.code) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = c.name.uppercase(),
                                style = AurisType.MicroCaps.copy(
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (state.loading) {
            item { DetailLoadingBox() }
        } else if (page != null) {
            items(page.shelves, key = { it.id }) { shelf ->
                RenderShelf(
                    shelf = shelf,
                    currentTrackId = currentTrackId,
                    onPlayTrack = onPlayTrack,
                    onTrackMore = onTrackMore,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenMood = onOpenMood,
                    onMoreShelf = onOpenBrowse,
                )
            }
        }

        item { AurisColophon() }
    }
}

@Composable
fun MoodsDetailScreen(
    state: DetailLoadState<List<MoodsSection>>,
    onBack: () -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "ATMOSPHERES & ERAS", style = AurisType.MicroCaps)
                Text(text = "Moods", style = AurisType.RoomScript)
            }
        }
        if (state.loading) {
            item { DetailLoadingBox() }
        } else {
            state.data.orEmpty().forEach { section ->
                item(key = "mood_sec_${section.title}") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = section.title)
                        val rows = section.tiles.chunked(2)
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { tile ->
                                    MoodTileCard(
                                        tile = tile,
                                        onClick = { onOpenMood(tile) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        item { AurisColophon() }
    }
}

@Composable
fun BrowseDetailScreen(
    state: DetailLoadState<BrowsePage>,
    currentTrackId: String?,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onOpenBrowse: (String, String?, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val page = state.data
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "EDITION", style = AurisType.MicroCaps)
                Text(text = page?.title?.ifBlank { "Explore" } ?: "Explore", style = AurisType.RoomScript)
            }
        }
        if (state.loading) {
            item { DetailLoadingBox() }
        } else if (page != null) {
            items(page.shelves, key = { it.id }) { shelf ->
                RenderShelf(
                    shelf = shelf,
                    currentTrackId = currentTrackId,
                    onPlayTrack = onPlayTrack,
                    onTrackMore = onTrackMore,
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenMood = onOpenMood,
                    onMoreShelf = onOpenBrowse,
                )
            }
        }
        item { AurisColophon() }
    }
}

@Composable
private fun DetailLoadingBox() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = AurisColors.Ink,
            strokeWidth = 1.5.dp,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun DetailErrorBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, style = AurisType.EditorialBody)
    }
}
