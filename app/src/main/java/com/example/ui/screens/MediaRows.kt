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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.design.FolderCard
import com.example.ui.design.formatTimeMs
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
                    style = AurisType.MicroCaps,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = AurisType.SectionEditorial,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onAction != null) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (actionLabel ?: "ALL").uppercase(),
                    style = AurisType.MicroCaps.copy(color = AurisColors.InkSecondary),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "See all",
                    tint = AurisColors.InkSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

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
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indexLabel != null) {
            Text(
                text = indexLabel,
                style = AurisType.MonoData.copy(
                    color = if (isPlaying) AurisColors.Ink else AurisColors.InkTertiary,
                ),
                modifier = Modifier.width(26.dp),
            )
        }

        // Covers remain full colour against the pure monochrome editorial UI
        AurisArtwork(
            url = track.artworkUrl,
            contentDescription = track.title,
            seed = track.id,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(
                    width = if (isPlaying) 1.dp else 0.5.dp,
                    color = if (isPlaying) AurisColors.Ink else AurisColors.Hairline,
                    shape = RoundedCornerShape(8.dp),
                ),
        )

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = AurisType.TrackTitle.copy(
                    color = if (isPlaying) AurisColors.Ink else AurisColors.Ink.copy(alpha = 0.94f),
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
                            .border(0.75.dp, AurisColors.InkTertiary, RoundedCornerShape(3.dp))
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
            .width(148.dp)
            .clickable(onClick = onClick),
    ) {
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            seed = seed,
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(0.75.dp, AurisColors.Hairline, RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp, letterSpacing = 1.0.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    Column(
        modifier = modifier
            .width(126.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Artists are rendered in high-contrast monochrome black & white
        AurisArtwork(
            url = artist.artworkUrl,
            contentDescription = artist.name,
            monochrome = true,
            seed = artist.id,
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .border(0.75.dp, AurisColors.HairlineStrong, CircleShape),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = artist.name.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (artist.subtitle.isNotBlank()) {
            Text(
                text = artist.subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun MoodTileCard(
    tile: MoodGenreTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(146.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF121212))
            .border(0.75.dp, AurisColors.Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = tile.title.uppercase(),
            style = AurisType.CapsuleCaps.copy(fontSize = 11.sp, letterSpacing = 1.2.sp),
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
                            monochrome = true,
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
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                                subtitle = item.album.subtitle,
                                artworkUrl = item.album.artworkUrl,
                                seed = item.album.id,
                                onClick = { onOpenAlbum(item.album) },
                            )
                            is ShelfItem.ArtistItem -> MonochromeArtistCard(
                                artist = item.artist,
                                onClick = { onOpenArtist(item.artist) },
                            )
                            is ShelfItem.PlaylistItem -> FolderCard(
                                title = item.playlist.title,
                                subtitle = item.playlist.subtitle.ifBlank { "Playlist" },
                                previewUrls = item.playlist.artworkUrl?.let { listOf(it) } ?: emptyList(),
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
    monochrome: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            monochrome = monochrome,
            seed = title,
            modifier = Modifier
                .size(50.dp)
                .clip(if (monochrome) CircleShape else RoundedCornerShape(8.dp))
                .border(0.5.dp, AurisColors.Hairline, if (monochrome) CircleShape else RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = AurisType.TrackTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, style = AurisType.TrackSubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
