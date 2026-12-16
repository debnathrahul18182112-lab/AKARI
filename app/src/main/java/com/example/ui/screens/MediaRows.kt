package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (actionLabel ?: "ALL").uppercase(),
                    style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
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
 * Horizontal Pill Track Card (20.dp radius Soft-3D tactile track row).
 */
@Composable
fun TrackListRow(
    track: Track,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    indexLabel: String? = null,
    isPlaying: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .softSurface(
                shape = RoundedCornerShape(20.dp),
                elevated = isPlaying,
                accentBorder = isPlaying,
                elevation = if (isPlaying) 6.dp else 3.dp,
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indexLabel != null) {
            Text(
                text = indexLabel,
                style = AurisType.MonoData.copy(
                    color = if (isPlaying) AurisColors.Accent else AurisColors.InkTertiary,
                ),
                modifier = Modifier.width(26.dp),
            )
        }

        AurisArtwork(
            url = track.artworkUrl,
            contentDescription = track.title,
            seed = track.id,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isPlaying) 1.25.dp else 0.75.dp,
                    color = if (isPlaying) AurisColors.Accent else AurisColors.Hairline,
                    shape = RoundedCornerShape(12.dp),
                ),
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AurisType.TrackTitle.copy(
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
                            .border(0.75.dp, AurisColors.InkTertiary, RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text("E", style = AurisType.MicroCaps.copy(fontSize = 8.sp, letterSpacing = 0.sp))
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
                    style = AurisType.TrackSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(onClick = onMoreClick) {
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
 * Tall Soft-3D Vertical Card (24.dp corner radius, raised inset artwork + crisp typography).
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
    Column(
        modifier = modifier
            .width(156.dp)
            .softSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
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
                .clip(RoundedCornerShape(16.dp))
                .border(0.75.dp, AurisColors.SoftHighlight, RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp, letterSpacing = 0.8.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 11.sp),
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
            text = title.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp, letterSpacing = 0.8.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 10.sp),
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
    Box(
        modifier = modifier
            .width(148.dp)
            .height(68.dp)
            .softSurface(shape = RoundedCornerShape(18.dp), elevated = true)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = tile.title.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp, letterSpacing = 0.8.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
                            onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                            onMoreClick = { onTrackMore(item.track) },
                        )
                        is ShelfItem.AlbumItem -> SquareRowFallback(
                            title = item.album.title,
                            subtitle = item.album.subtitle,
                            artworkUrl = item.album.artworkUrl,
                            onClick = { onOpenAlbum(item.album) },
                        )
                        is ShelfItem.ArtistItem -> SquareRowFallback(
                            title = item.artist.name,
                            subtitle = item.artist.subtitle,
                            artworkUrl = item.artist.artworkUrl,
                            isCircle = true,
                            onClick = { onOpenArtist(item.artist) },
                        )
                        is ShelfItem.PlaylistItem -> SquareRowFallback(
                            title = item.playlist.title,
                            subtitle = item.playlist.subtitle,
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
                val isArtistOrQuickRibbon = shelf.items.isNotEmpty() &&
                    shelf.items.all { it is ShelfItem.ArtistItem }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shelf.items) { item ->
                        when (item) {
                            is ShelfItem.SongItem -> {
                                if (isArtistOrQuickRibbon) {
                                    MedallionCard(
                                        title = item.track.title,
                                        subtitle = item.track.artistText,
                                        artworkUrl = item.track.artworkUrl,
                                        seed = item.track.id,
                                        onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                                    )
                                } else {
                                    SquareMediaCard(
                                        title = item.track.title,
                                        subtitle = item.track.artistText,
                                        artworkUrl = item.track.artworkUrl,
                                        seed = item.track.id,
                                        onClick = { onPlayTrack(item.track, songs.ifEmpty { listOf(item.track) }) },
                                    )
                                }
                            }
                            is ShelfItem.AlbumItem -> SquareMediaCard(
                                title = item.album.title,
                                subtitle = item.album.subtitle,
                                artworkUrl = item.album.artworkUrl,
                                seed = item.album.id,
                                onClick = { onOpenAlbum(item.album) },
                            )
                            is ShelfItem.ArtistItem -> MedallionCard(
                                title = item.artist.name,
                                subtitle = item.artist.subtitle,
                                artworkUrl = item.artist.artworkUrl,
                                seed = item.artist.id,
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

@Composable
private fun SquareRowFallback(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isCircle: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .softSurface(shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            seed = title,
            modifier = Modifier
                .size(48.dp)
                .clip(if (isCircle) CircleShape else RoundedCornerShape(12.dp))
                .border(0.75.dp, AurisColors.Hairline, if (isCircle) CircleShape else RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = AurisType.TrackTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, style = AurisType.TrackSubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
