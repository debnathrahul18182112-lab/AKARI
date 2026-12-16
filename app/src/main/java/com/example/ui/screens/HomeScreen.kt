package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.HomePage
import com.example.model.MoodChip
import com.example.model.MoodGenreTile
import com.example.model.PlaylistSummary
import com.example.model.Shelf
import com.example.model.Track
import com.example.remote.EclipseRemoteManager
import com.example.remote.RemoteBannerCard
import com.example.sources.RemoteConfigPayload
import com.example.ui.DetailLoadState
import com.example.ui.design.AurisColophon
import com.example.ui.design.FolderCard
import com.example.ui.design.GlassPillButton
import com.example.ui.design.LightCross
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun HomeScreen(
    homeState: DetailLoadState<HomePage>,
    activeMoodChip: MoodChip?,
    localTracks: List<Track>,
    recentTracks: List<Track>,
    playlists: List<PlaylistSummary>,
    currentTrackId: String?,
    remoteConfig: RemoteConfigPayload? = null,
    remoteFeaturedShelf: Shelf? = null,
    onSelectChip: (MoodChip?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onOpenBrowse: (String, String?, String) -> Unit,
    onOpenCharts: () -> Unit,
    onOpenMoods: () -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val eclipseConfig by EclipseRemoteManager.config.collectAsState()
    val dismissedBannerId by EclipseRemoteManager.dismissedBannerId.collectAsState()
    val showEclipseBanner = eclipseConfig.banner?.let { it.enabled && it.id != dismissedBannerId } == true

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 4 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("home_listen_list"),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Clean Non-Overlapping Editorial Header
        item(key = "masthead") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 60.dp, start = 20.dp, end = 20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LightCross(size = 14.dp, tint = AurisColors.Accent, glow = false)
                    Text(
                        text = "AKARI · LISTEN",
                        style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Listen",
                    style = AurisType.RoomScript,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Curated editions, local folders & smart discovery.",
                    style = AurisType.EditorialSub,
                )
            }
        }

        if (showEclipseBanner) {
            item(key = "eclipse_remote_banner") {
                RemoteBannerCard(
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        // Mood / Quick Filter Ribbon
        item(key = "mood_ribbon") {
            val chips = homeState.data?.chips.orEmpty()
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    MoodFilterPill(
                        label = "All",
                        selected = activeMoodChip == null,
                        onClick = { onSelectChip(null) },
                    )
                }
                items(chips) { chip ->
                    MoodFilterPill(
                        label = chip.label,
                        selected = activeMoodChip?.label == chip.label,
                        onClick = {
                            if (activeMoodChip?.label == chip.label) onSelectChip(null) else onSelectChip(chip)
                        },
                    )
                }
                item {
                    MoodFilterPill(
                        label = "Charts",
                        selected = false,
                        onClick = onOpenCharts,
                    )
                }
                item {
                    MoodFilterPill(
                        label = "Moods",
                        selected = false,
                        onClick = onOpenMoods,
                    )
                }
            }
        }

        // Live Remote Notice Banner
        if (remoteConfig != null && remoteConfig.hasNotice) {
            item(key = "remote_notice_banner") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .softSurface(
                            shape = RoundedCornerShape(22.dp),
                            elevated = true,
                            accentBorder = true,
                        )
                        .clickable(enabled = remoteConfig.noticeUrl.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(remoteConfig.noticeUrl)))
                            }
                        }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = remoteConfig.noticeTitle.ifBlank { "AKARI LIVE DROP" }.uppercase(),
                        style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
                    )
                    if (remoteConfig.noticeMessage.isNotBlank()) {
                        Text(
                            text = remoteConfig.noticeMessage,
                            style = AurisType.EditorialBody.copy(color = AurisColors.Ink),
                        )
                    }
                }
            }
        }

        // Live Remote Featured Shelf
        if (remoteFeaturedShelf != null) {
            item(key = remoteFeaturedShelf.id) {
                RenderShelf(
                    shelf = remoteFeaturedShelf,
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

        // Circular Raised Medallions Row (Recently Played / Quick Picks)
        if (recentTracks.isNotEmpty()) {
            item(key = "recent_shelf") {
                Column {
                    EditorialSectionHeader(
                        title = "Quick picks & recent",
                        strapline = "YOUR ARCHIVE",
                    )
                    Spacer(Modifier.height(14.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(recentTracks.take(12), key = { it.id }) { track ->
                            MedallionCard(
                                title = track.title,
                                subtitle = track.artistText,
                                artworkUrl = track.artworkUrl,
                                seed = track.id,
                                onClick = { onPlayTrack(track, recentTracks) },
                            )
                        }
                    }
                }
            }
        }

        // Tall Soft-3D Vertical Cards (Popular Playlists / Your Folios)
        if (playlists.isNotEmpty()) {
            item(key = "playlists_shelf") {
                Column {
                    EditorialSectionHeader(
                        title = "Popular playlists & folios",
                        strapline = "COLLECTIONS",
                    )
                    Spacer(Modifier.height(14.dp))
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
                                testTag = "home_folder_${pl.id}",
                            )
                        }
                    }
                }
            }
        }

        // Horizontal Pill Track Cards (On This Phone)
        if (localTracks.isNotEmpty()) {
            item(key = "local_shelf") {
                Column {
                    EditorialSectionHeader(
                        title = "On this phone",
                        strapline = "LOCAL AUDIO · ${localTracks.size} TRACKS",
                    )
                    Spacer(Modifier.height(10.dp))
                    localTracks.take(5).forEach { track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTrack(track, localTracks) },
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }
        }

        // Live YouTube Music Shelves
        val shelves = homeState.data?.shelves.orEmpty()
        if (homeState.loading && shelves.isEmpty()) {
            item(key = "home_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = AurisColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        } else if (shelves.isEmpty() && homeState.error != null) {
            item(key = "home_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = homeState.error,
                        style = AurisType.EditorialBody,
                    )
                    Spacer(Modifier.height(14.dp))
                    GlassPillButton(
                        text = "Retry",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRefresh,
                        testTag = "home_retry_button",
                    )
                }
            }
        } else {
            items(shelves, key = { it.id }) { shelf ->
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

        item(key = "colophon") {
            AurisColophon()
        }
    }
}

@Composable
private fun MoodFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.background(AurisColors.Accent, CircleShape)
                } else {
                    Modifier.softSurface(CircleShape, elevated = false)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = AurisType.MicroCaps.copy(
                color = if (selected) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
                letterSpacing = 1.0.sp,
            ),
        )
    }
}
