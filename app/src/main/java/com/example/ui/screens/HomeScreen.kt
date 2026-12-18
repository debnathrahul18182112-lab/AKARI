package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.HomePage
import com.example.model.MoodChip
import com.example.model.MoodGenreTile
import com.example.model.PlaylistSummary
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.Track
import com.example.remote.EclipseRemoteManager
import com.example.remote.RemoteBannerCard
import com.example.sources.RemoteConfigPayload
import com.example.ui.DetailLoadState
import com.example.ui.account.GoogleAccountSyncHelper
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import com.example.ui.theme.liquidGlass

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
    @Suppress("UNUSED_PARAMETER") onOpenTheme: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    googleEmail: String = "",
    googleDisplayName: String = "",
    googlePhotoUrl: String = "",
    showTopActions: Boolean = true,
    likedIds: Set<String> = emptySet(),
    hasMiniPlayer: Boolean = false,
    onToggleLike: (Track) -> Unit = {},
    onPlayQueue: (List<Track>, Boolean) -> Unit = { list, _ ->
        list.firstOrNull()?.let { onPlayTrack(it, list) }
    },
    onOpenProfile: () -> Unit = {},
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val eclipseConfig by EclipseRemoteManager.config.collectAsState()
    val dismissedBannerId by EclipseRemoteManager.dismissedBannerId.collectAsState()
    val showEclipseBanner = eclipseConfig.banner?.let { it.enabled && it.id != dismissedBannerId } == true
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST

    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = (if (hasMiniPlayer) 168.dp else 104.dp) + navBottomPadding

    val greetingText = remember(googleEmail, googleDisplayName) {
        GoogleAccountSyncHelper.extractGreetingText(googleEmail, googleDisplayName)
    }
    val avatarUrl = remember(googleEmail, googlePhotoUrl) {
        if (googleEmail.isNotBlank()) googlePhotoUrl.trim().takeIf { it.isNotBlank() } else null
    }

    val shelves = homeState.data?.shelves.orEmpty()
    val heroTracks = remember(remoteFeaturedShelf, shelves, recentTracks, localTracks) {
        val remoteSongs = remoteFeaturedShelf?.items
            ?.filterIsInstance<ShelfItem.SongItem>()
            ?.map { it.track }
            .orEmpty()
        val shelfSongs = shelves
            .flatMap { it.items }
            .filterIsInstance<ShelfItem.SongItem>()
            .map { it.track }
        when {
            remoteSongs.isNotEmpty() -> remoteSongs
            shelfSongs.isNotEmpty() -> shelfSongs
            recentTracks.isNotEmpty() -> recentTracks
            else -> localTracks
        }
    }
    val heroTrack = heroTracks.firstOrNull()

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas),
    ) {
        // Soft top-left Alya Aurora ambient glow behind avatar and greeting
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .align(Alignment.TopStart),
        ) {
            val glowCenter = Offset(x = size.width * 0.14f, y = size.height * 0.20f)
            val glowRadius = maxOf(size.width, size.height) * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.14f),
                        Color(0xFF38BDF8).copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = glowCenter,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = glowCenter,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Top Header Row: Left 44.dp Google/App Avatar + Right Search & Settings circular dark icon buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("home_profile_avatar")
                        .clickable(onClick = onOpenProfile),
                    contentAlignment = Alignment.Center,
                ) {
                    AurisArtwork(
                        url = avatarUrl,
                        contentDescription = "Profile",
                        fallbackRes = R.mipmap.ic_launcher,
                        seed = googleEmail.ifBlank { "alya_beat" },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }

                if (showTopActions) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        HomeHeaderCircleAction(
                            icon = Icons.Rounded.Search,
                            contentDescription = "Search",
                            onClick = onOpenSearch,
                            testTag = "home_search_button",
                        )
                        HomeHeaderCircleAction(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            onClick = onOpenSettings,
                            testTag = "top_settings_button",
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("home_listen_list"),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Dynamic First-Name Greeting directly below Header
                item(key = "home_greeting") {
                    Text(
                        text = greetingText,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AurisColors.TextPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("home_greeting_text"),
                    )
                }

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
                                .liquidGlass(shape = RoundedCornerShape(24.dp), activeRim = true)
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

                // Horizontal Filter Pills: All, mood chips, Charts, Moods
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

                // "Curated & trending" + Alya Discover Weekly Pastel Gradient Hero Card
                item(key = "discover_weekly_hero") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(title = "Curated & trending")
                        DiscoverWeeklyHeroCard(
                            heroTrack = heroTrack,
                            isLiked = heroTrack?.id?.let { it in likedIds } == true,
                            onPlay = {
                                if (heroTracks.isNotEmpty()) {
                                    onPlayQueue(heroTracks, false)
                                } else {
                                    onOpenCharts()
                                }
                            },
                            onShuffle = {
                                if (heroTracks.isNotEmpty()) {
                                    onPlayQueue(heroTracks, true)
                                } else {
                                    onOpenMoods()
                                }
                            },
                            onToggleLike = {
                                heroTrack?.let(onToggleLike)
                            },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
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
                            openTrackRows = true,
                        )
                    }
                }

                // Recently Played / Quick Picks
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

                // User Playlists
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

                // On This Device (Open Airy Track Rows)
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
                                    openStyle = true,
                                    onClick = { onPlayTrack(track, localTracks) },
                                    onMoreClick = { onTrackMore(track) },
                                )
                            }
                        }
                    }
                }

                // Recommended / YT Music Mixes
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
                                .liquidGlass(shape = RoundedCornerShape(24.dp))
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
                            openTrackRows = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeaderCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = AurisMotion.alyaSpring(),
        label = "home_header_scale",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .testTag(testTag)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .liquidGlass(shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = AurisColors.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DiscoverWeeklyHeroCard(
    heroTrack: Track?,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(30.dp)
    val darkInk = Color(0xFF12101F)
    val deepButton = Color(0xFF1A1333)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(cardShape)
            .background(AurisColors.AlyaHeroCardGradient, cardShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.Transparent,
                        Color(0xFF09132B).copy(alpha = 0.08f),
                    ),
                ),
                shape = cardShape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.44f), cardShape)
            .testTag("discover_weekly_hero")
            .clickable(onClick = onPlay),
    ) {
        // Right (~46%) artwork softly blended into the pastel gradient card
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.46f)
                .fillMaxHeight(),
        ) {
            AurisArtwork(
                url = heroTrack?.artworkUrl,
                contentDescription = heroTrack?.title ?: "Discover weekly",
                fallbackRes = R.mipmap.ic_launcher,
                seed = heroTrack?.id ?: "discover_weekly",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f),
                                    Color.Black,
                                ),
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            )
        }

        // Left (~64%) title, subtitle & compact Play / Heart / Shuffle controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.64f)
                .fillMaxHeight()
                .padding(start = 20.dp, top = 18.dp, bottom = 16.dp, end = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Discover weekly",
                    style = AurisType.SectionEditorial.copy(
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = darkInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Your daily chill mixes & top picks",
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = darkInk.copy(alpha = 0.74f),
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed) 0.90f else 1f,
                    animationSpec = AurisMotion.alyaSpring(),
                    label = "hero_play_scale",
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .clip(CircleShape)
                        .background(deepButton, CircleShape)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            onClick = onPlay,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play Discover weekly",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                if (heroTrack != null) {
                    val likeInteraction = remember { MutableInteractionSource() }
                    val likePressed by likeInteraction.collectIsPressedAsState()
                    val likeScale by animateFloatAsState(
                        targetValue = when {
                            likePressed -> 0.88f
                            isLiked -> 1.08f
                            else -> 1f
                        },
                        animationSpec = AurisMotion.alyaSpring(),
                        label = "hero_like_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = likeScale
                                scaleY = likeScale
                            }
                            .clip(CircleShape)
                            .background(deepButton.copy(alpha = 0.12f), CircleShape)
                            .clickable(
                                interactionSource = likeInteraction,
                                indication = null,
                                onClick = onToggleLike,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            tint = if (isLiked) Color(0xFFD81B60) else deepButton,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                val shuffleInteraction = remember { MutableInteractionSource() }
                val shufflePressed by shuffleInteraction.collectIsPressedAsState()
                val shuffleScale by animateFloatAsState(
                    targetValue = if (shufflePressed) 0.90f else 1f,
                    animationSpec = AurisMotion.alyaSpring(),
                    label = "hero_shuffle_scale",
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            scaleX = shuffleScale
                            scaleY = shuffleScale
                        }
                        .clip(CircleShape)
                        .background(deepButton.copy(alpha = 0.12f), CircleShape)
                        .clickable(
                            interactionSource = shuffleInteraction,
                            indication = null,
                            onClick = onShuffle,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle mixes",
                        tint = deepButton,
                        modifier = Modifier.size(18.dp),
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
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = AurisMotion.alyaSpring(),
        label = "home_pill_scale_$label",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) AurisColors.OnAlyaAccent else Color.White.copy(alpha = 0.78f),
        animationSpec = AurisMotion.alyaSpring(),
        label = "home_pill_text_$label",
    )
    val shape = CircleShape
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(AurisColors.AlyaAccentGradient, shape)
                        .border(1.dp, Color.White.copy(alpha = 0.34f), shape)
                } else {
                    Modifier.liquidGlass(shape = shape)
                },
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AurisType.CapsuleCaps.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = labelColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
