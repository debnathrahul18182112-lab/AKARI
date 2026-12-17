package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlbumSummary
import com.example.model.ArtistSummary
import com.example.model.MoodGenreTile
import com.example.model.PlaylistSummary
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.ShelfStyle
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.formatTimeMs
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType

@Composable
fun EditorialSectionHeader(
    title: String,
    strapline: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!strapline.isNullOrBlank()) {
                Text(
                    text = strapline.uppercase(),
                    style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = title,
                style = AurisType.SectionHeader.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onAction != null) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (actionLabel ?: "ALL").uppercase(),
                    style = AurisType.MicroCaps.copy(color = AurisColors.Accent, fontSize = 12.sp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "See all",
                    tint = AurisColors.Accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Clean Track Row (16.dp card corners, 50.dp 10.dp-rounded artwork, >= 12.sp text, 48.dp targets).
 */
@Composable
fun TrackListRow(
    track: Track,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    indexLabel: String? = null,
    isPlaying: Boolean = false,
    openStyle: Boolean = false,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    if (openStyle) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    color = if (isPlaying) Color(0x14E9B8FF) else Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable(onClick = onClick)
                .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (indexLabel != null) {
                Text(
                    text = indexLabel,
                    style = AurisType.MonoData.copy(
                        fontSize = 12.sp,
                        color = if (isPlaying) AurisColors.AlyaAccentSolid else AurisColors.TextSecondary,
                    ),
                    modifier = Modifier.width(24.dp),
                )
            }

            AurisArtwork(
                url = track.artworkUrl,
                contentDescription = track.title,
                seed = track.id,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (isPlaying) {
                            Modifier.border(1.dp, AurisColors.AlyaAccentSolid.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        } else {
                            Modifier
                        },
                    ),
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = AurisType.TrackTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPlaying) AurisColors.AlyaAccentSolid else AurisColors.TextPrimary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.isExplicit) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .border(0.75.dp, AurisColors.TextSecondary, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "E",
                                style = AurisType.MicroCaps.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 10.sp,
                                    letterSpacing = 0.sp,
                                    color = AurisColors.TextSecondary,
                                ),
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(track.artistText)
                            if (track.durationMs > 0L) {
                                append(" · ")
                                append(formatTimeMs(track.durationMs))
                            }
                        },
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 12.sp,
                            color = AurisColors.TextSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            val playInteraction = remember { MutableInteractionSource() }
            val playPressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = when {
                    playPressed -> 0.88f
                    isPlaying -> 1.04f
                    else -> 1f
                },
                animationSpec = AurisMotion.alyaSpring(),
                label = "row_play_scale",
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .clip(CircleShape)
                    .background(
                        color = if (isPlaying) Color(0x26E9B8FF) else Color.White.copy(alpha = 0.08f),
                        shape = CircleShape,
                    )
                    .border(
                        width = 1.dp,
                        color = if (isPlaying) AurisColors.AlyaAccentSolid.copy(alpha = 0.55f) else AurisColors.BorderSubtle,
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (isPlaying) AurisColors.AlyaAccentSolid else AurisColors.TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = AurisColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .softSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = isAmoled,
                accentBorder = isPlaying,
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indexLabel != null) {
            Text(
                text = indexLabel,
                style = AurisType.MonoData.copy(
                    fontSize = 12.sp,
                    color = if (isPlaying) AurisColors.Accent else AurisColors.InkSecondary,
                ),
                modifier = Modifier.width(26.dp),
            )
        }

        AurisArtwork(
            url = track.artworkUrl,
            contentDescription = track.title,
            seed = track.id,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = if (isPlaying) 1.25.dp else 0.75.dp,
                    color = if (isPlaying) AurisColors.Accent else AurisColors.Hairline,
                    shape = RoundedCornerShape(10.dp),
                ),
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AurisType.TrackTitle.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isPlaying) AurisColors.Accent else AurisColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.isExplicit) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .border(0.75.dp, AurisColors.InkSecondary, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "E",
                            style = AurisType.MicroCaps.copy(
                                fontSize = 12.sp,
                                lineHeight = 12.sp,
                                letterSpacing = 0.sp,
                                color = AurisColors.InkSecondary,
                            ),
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(track.artistText)
                        if (track.durationMs > 0L) {
                            append(" · ")
                            append(formatTimeMs(track.durationMs))
                        }
                    },
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        color = AurisColors.InkSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Track options",
                tint = AurisColors.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * 2-column Track Grid Card (16.dp corners, square artwork, single-line title + #B8AEB0 artist, 48.dp menu target).
 */
@Composable
fun TrackGridCard(
    track: Track,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = modifier
            .softSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = isAmoled,
                accentBorder = isPlaying,
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
    ) {
        AurisArtwork(
            url = track.artworkUrl,
            contentDescription = track.title,
            seed = track.id,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isPlaying) 1.25.dp else 0.75.dp,
                    color = if (isPlaying) AurisColors.Accent else AurisColors.Hairline,
                    shape = RoundedCornerShape(12.dp),
                ),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = AurisType.TrackTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isPlaying) AurisColors.Accent else AurisColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artistText,
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 12.sp,
                        color = AurisColors.InkSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = AurisColors.InkSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Tall Vertical Media Card (16.dp corner radius, artwork + >= 12.sp typography).
 */
@Composable
fun SquareMediaCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    seed: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = modifier
            .width(156.dp)
            .softSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = isAmoled,
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            seed = seed,
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(0.75.dp, AurisColors.SoftHighlight, RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = AurisType.TrackTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Circular Raised Medallion Card for Top Artists & Quick Picks.
 */
@Composable
fun MedallionCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    seed: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    monochrome: Boolean = false,
) {
    Column(
        modifier = modifier
            .width(114.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(102.dp)
                .softSurface(shape = CircleShape, elevated = true, elevation = 6.dp)
                .padding(5.dp),
            contentAlignment = Alignment.Center,
        ) {
            AurisArtwork(
                url = artworkUrl,
                contentDescription = title,
                monochrome = monochrome,
                seed = seed,
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .border(0.75.dp, AurisColors.Hairline, CircleShape),
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = title,
            style = AurisType.TrackTitle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun MonochromeArtistCard(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MedallionCard(
        title = artist.name,
        subtitle = artist.subtitle,
        artworkUrl = artist.artworkUrl,
        seed = artist.id,
        onClick = onClick,
        modifier = modifier,
        monochrome = false,
    )
}

@Composable
fun MoodTileCard(
    tile: MoodGenreTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Box(
        modifier = modifier
            .width(148.dp)
            .height(68.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = tile.title,
            style = AurisType.CapsuleCaps.copy(fontSize = 12.sp, letterSpacing = 0.4.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ArtistMediaCard(
    artist: ArtistSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = modifier
            .width(148.dp)
            .softSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = isAmoled,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AurisArtwork(
            url = artist.artworkUrl,
            contentDescription = artist.name,
            seed = artist.id,
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .border(0.75.dp, AurisColors.Hairline, CircleShape),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = artist.name,
            style = AurisType.TrackTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (artist.subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = artist.subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun RenderShelf(
    shelf: Shelf,
    currentTrackId: String?,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onMoreShelf: ((String, String?, String) -> Unit)? = null,
    openTrackRows: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EditorialSectionHeader(
            title = shelf.title,
            strapline = shelf.strapline,
            onAction = shelf.moreBrowseId?.let { bid ->
                { onMoreShelf?.invoke(bid, shelf.moreParams, shelf.title) }
            },
        )
        Spacer(Modifier.height(12.dp))

        when (shelf.style) {
            ShelfStyle.QUICK_PICKS, ShelfStyle.RANKED_SONGS -> {
                val songs = shelf.items.filterIsInstance<ShelfItem.SongItem>().map { it.track }
                shelf.items.take(8).forEachIndexed { idx, item ->
                    when (item) {
                        is ShelfItem.SongItem -> TrackListRow(
                            track = item.track,
                            indexLabel = if (shelf.style == ShelfStyle.RANKED_SONGS) "%02d".format(idx + 1) else null,
                            isPlaying = item.track.id == currentTrackId,
                            openStyle = openTrackRows,
                            onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                            onMoreClick = { onTrackMore(item.track) },
                        )
                        is ShelfItem.AlbumItem -> SquareRowFallback(
                            title = item.album.title,
                            subtitle = item.album.subtitle.ifBlank { "Album" },
                            artworkUrl = item.album.artworkUrl,
                            onClick = { onOpenAlbum(item.album) },
                        )
                        is ShelfItem.ArtistItem -> SquareRowFallback(
                            title = item.artist.name,
                            subtitle = item.artist.subtitle.ifBlank { "Artist" },
                            artworkUrl = item.artist.artworkUrl,
                            isCircle = true,
                            onClick = { onOpenArtist(item.artist) },
                        )
                        is ShelfItem.PlaylistItem -> SquareRowFallback(
                            title = item.playlist.title,
                            subtitle = item.playlist.subtitle.ifBlank { "Playlist" },
                            artworkUrl = item.playlist.artworkUrl,
                            onClick = { onOpenPlaylist(item.playlist) },
                        )
                        is ShelfItem.MoodItem -> MoodTileCard(
                            tile = item.tile,
                            onClick = { onOpenMood(item.tile) },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            ShelfStyle.MOODS -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shelf.items.filterIsInstance<ShelfItem.MoodItem>()) { m ->
                        MoodTileCard(tile = m.tile, onClick = { onOpenMood(m.tile) })
                    }
                }
            }

            ShelfStyle.CARDS -> {
                val songs = shelf.items.filterIsInstance<ShelfItem.SongItem>().map { it.track }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(shelf.items) { item ->
                        when (item) {
                            is ShelfItem.SongItem -> SquareMediaCard(
                                title = item.track.title,
                                subtitle = item.track.artistText,
                                artworkUrl = item.track.artworkUrl,
                                seed = item.track.id,
                                onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                            )
                            is ShelfItem.AlbumItem -> SquareMediaCard(
                                title = item.album.title,
                                subtitle = item.album.subtitle.ifBlank { "Album" },
                                artworkUrl = item.album.artworkUrl,
                                seed = item.album.id,
                                onClick = { onOpenAlbum(item.album) },
                            )
                            is ShelfItem.ArtistItem -> ArtistMediaCard(
                                artist = item.artist,
                                onClick = { onOpenArtist(item.artist) },
                            )
                            is ShelfItem.PlaylistItem -> SquareMediaCard(
                                title = item.playlist.title,
                                subtitle = item.playlist.subtitle.ifBlank { "Playlist" },
                                artworkUrl = item.playlist.artworkUrl,
                                seed = item.playlist.id,
                                onClick = { onOpenPlaylist(item.playlist) },
                            )
                            is ShelfItem.MoodItem -> MoodTileCard(
                                tile = item.tile,
                                onClick = { onOpenMood(item.tile) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unified vertical Track / Album / Artist / Playlist result rows matching Phase 3's MediaRows.kt.
 */
@Composable
fun RenderUnifiedShelfRows(
    shelf: Shelf,
    currentTrackId: String?,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistSummary) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenMood: (MoodGenreTile) -> Unit,
    onMoreShelf: ((String, String?, String) -> Unit)? = null,
    openTrackRows: Boolean = false,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EditorialSectionHeader(
            title = shelf.title,
            strapline = shelf.strapline,
            onAction = shelf.moreBrowseId?.let { bid ->
                { onMoreShelf?.invoke(bid, shelf.moreParams, shelf.title) }
            },
        )
        Spacer(Modifier.height(10.dp))
        val songs = shelf.items.filterIsInstance<ShelfItem.SongItem>().map { it.track }
        shelf.items.forEach { item ->
            when (item) {
                is ShelfItem.SongItem -> TrackListRow(
                    track = item.track,
                    isPlaying = item.track.id == currentTrackId,
                    openStyle = openTrackRows,
                    onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                    onMoreClick = { onTrackMore(item.track) },
                )
                is ShelfItem.AlbumItem -> SquareRowFallback(
                    title = item.album.title,
                    subtitle = item.album.subtitle.ifBlank { "Album" },
                    artworkUrl = item.album.artworkUrl,
                    onClick = { onOpenAlbum(item.album) },
                )
                is ShelfItem.ArtistItem -> SquareRowFallback(
                    title = item.artist.name,
                    subtitle = item.artist.subtitle.ifBlank { "Artist" },
                    artworkUrl = item.artist.artworkUrl,
                    isCircle = true,
                    onClick = { onOpenArtist(item.artist) },
                )
                is ShelfItem.PlaylistItem -> SquareRowFallback(
                    title = item.playlist.title,
                    subtitle = item.playlist.subtitle.ifBlank { "Playlist" },
                    artworkUrl = item.playlist.artworkUrl,
                    onClick = { onOpenPlaylist(item.playlist) },
                )
                is ShelfItem.MoodItem -> MoodTileCard(
                    tile = item.tile,
                    onClick = { onOpenMood(item.tile) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SquareRowFallback(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isCircle: Boolean = false,
    onClick: () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val shape = if (isCircle) CircleShape else RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .defaultMinSize(minHeight = 64.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            seed = title,
            modifier = Modifier
                .size(50.dp)
                .clip(shape)
                .border(0.75.dp, AurisColors.Hairline, shape),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = AurisType.TrackSubtitle.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
