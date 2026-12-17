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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.design.GlassPillButton
import com.example.ui.design.LightCross
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisPaletteTheme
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
    onOpenTheme: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val eclipseConfig by EclipseRemoteManager.config.collectAsState()
    val dismissedBannerId by EclipseRemoteManager.dismissedBannerId.collectAsState()
    val showEclipseBanner = eclipseConfig.banner?.let { it.enabled && it.id != dismissedBannerId } == true
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
    ) {
        // Clean Top Header: AKARI title + Theme, Search, and Settings icon buttons (>= 48.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LightCross(size = 18.dp, tint = AurisColors.Accent, glow = false)
                Text(
                    text = "Alya Beat",
                    style = AurisType.WordmarkScript.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AurisColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
                        .testTag("home_search_button"),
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

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("home_listen_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            if (showEclipseBanner) {
                item(key = "eclipse_remote_banner") {
                    RemoteBannerCard(
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            if (remoteConfig != null && remoteConfig.hasNotice) {
                item(key = "remote_notice_banner") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .softSurface(
                                shape = RoundedCornerShape(16.dp),
                                elevated = isAmoled,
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
                            text = remoteConfig.noticeTitle.ifBlank { "Alya Beat Update" },
                            style = AurisType.TrackTitle.copy(
                                fontWeight = FontWeight.Bold,
                                color = AurisColors.Accent,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (remoteConfig.noticeMessage.isNotBlank()) {
                            Text(
                                text = remoteConfig.noticeMessage,
                                style = AurisType.TrackSubtitle.copy(color = AurisColors.Ink),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Mood & Quick Navigation Filter Ribbon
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

            // Recently Played / Quick Picks (Consistent 8% white 16.dp cards)
            if (recentTracks.isNotEmpty()) {
                item(key = "recent_shelf") {
                    Column {
                        EditorialSectionHeader(
                            title = "Recently Played",
                            strapline = "QUICK PICKS",
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(recentTracks.take(12), key = { it.id }) { track ->
                                SquareMediaCard(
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

            // User Playlists (Consistent 8% white 16.dp cards)
            if (playlists.isNotEmpty()) {
                item(key = "playlists_shelf") {
                    Column {
                        EditorialSectionHeader(
                            title = "Your Playlists",
                            strapline = "COLLECTIONS",
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(playlists, key = { it.id }) { pl ->
                                SquareMediaCard(
                                    title = pl.title,
                                    subtitle = pl.subtitle.ifBlank {
                                        "${pl.trackCount} ${if (pl.trackCount == 1) "song" else "songs"}"
                                    },
                                    artworkUrl = pl.artworkUrl ?: pl.previewArtworks.firstOrNull(),
                                    seed = pl.id,
                                    onClick = { onOpenPlaylist(pl) },
                                )
                            }
                        }
                    }
                }
            }

            // On This Device (Phase 3 TrackListRow)
            if (localTracks.isNotEmpty()) {
                item(key = "local_shelf") {
                    Column {
                        EditorialSectionHeader(
                            title = "On This Device",
                            strapline = "LOCAL AUDIO · ${localTracks.size} SONGS",
                        )
                        Spacer(Modifier.height(8.dp))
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

            // Recommended / YT Music Mixes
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
                            .padding(horizontal = 20.dp)
                            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = homeState.error,
                            style = AurisType.EditorialBody.copy(color = AurisColors.InkSecondary),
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
        }
    }
}

@Composable
private fun MoodFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(AurisColors.Accent, shape)
                } else {
                    Modifier.softSurface(shape = shape, elevated = isAmoled)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AurisType.CapsuleCaps.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
