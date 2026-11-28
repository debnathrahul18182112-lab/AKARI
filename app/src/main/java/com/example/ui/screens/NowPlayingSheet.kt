package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ArtworkTreatment
import com.example.model.PlaybackState
import com.example.model.PlaylistSummary
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.ClockDial
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import kotlin.math.roundToInt

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    isLiked: Boolean,
    treatment: ArtworkTreatment,
    lyricsAvailable: Boolean,
    onClose: () -> Unit,
    onCycleTreatment: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMore: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
) {
    BackHandler(onBack = onClose)
    val track = playback.currentTrack ?: return
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
            .background(if (AurisColors.hasCustomWallpaper) AurisColors.Void.copy(alpha = 0.56f) else AurisColors.Void)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragOffsetY > 180f) onClose()
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                    },
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: dismiss, treatment badge, more
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassCircleButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Close now playing",
                    onClick = onClose,
                    testTag = "np_close_button",
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NOW PLAYING",
                        style = AurisType.MicroCaps,
                    )
                    if (playback.heardFormat.isKnown) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = playback.heardFormat.badgeText,
                            style = AurisType.MonoData.copy(
                                fontSize = 10.sp,
                                color = AurisColors.Ink.copy(alpha = 0.85f),
                            ),
                        )
                    }
                }

                GlassCircleButton(
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = "Track menu",
                    onClick = { onOpenMore(track) },
                    testTag = "np_more_button",
                )
            }

            // Artwork Stage — tap to cycle AGSL treatment
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(20.dp))
                    .testTag("np_artwork_stage")
                    .clickable {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onCycleTreatment()
                    },
            ) {
                AurisArtwork(
                    url = track.artworkUrl,
                    contentDescription = track.title,
                    treatment = treatment,
                    seed = track.id,
                    modifier = Modifier.fillMaxSize(),
                )
                if (treatment != ArtworkTreatment.ORIGINAL) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .aurisGlass(CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = treatment.label.uppercase(),
                            style = AurisType.MicroCaps.copy(fontSize = 9.sp, color = AurisColors.Ink),
                        )
                    }
                }
            }

            // Track Title & Artist
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track.title,
                    style = AurisType.SectionEditorial.copy(fontSize = 24.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = track.artistText.uppercase(),
                    style = AurisType.MicroCaps.copy(
                        color = AurisColors.InkSecondary,
                        letterSpacing = 1.6.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = track.primaryArtist?.id != null) {
                        val artist = track.primaryArtist
                        if (artist?.id != null) {
                            onClose()
                            onOpenArtist(artist.id, artist.name)
                        }
                    },
                )
                if (playback.error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = playback.error,
                        style = AurisType.TrackSubtitle.copy(color = AurisColors.NeedleRed),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Semicircular ClockDial seekbar with #FF3B30 red hand
            ClockDial(
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                onSeek = onSeek,
            )

            // Primary Transport + Ring Controls bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircleButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        onClick = onPrevious,
                        size = 54.dp,
                        iconSize = 24.dp,
                        testTag = "np_prev_button",
                    )
                    Spacer(Modifier.width(24.dp))
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(AurisColors.Accent, CircleShape)
                            .testTag("np_play_pause_button")
                            .clickable {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onTogglePlayPause()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                color = AurisColors.Void,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(26.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                tint = AurisColors.Void,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(24.dp))
                    GlassCircleButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        onClick = onNext,
                        size = 54.dp,
                        iconSize = 24.dp,
                        testTag = "np_next_button",
                    )
                }

                // Secondary Radial Glass Housing: Shuffle · Like · Lyrics · Queue · Repeat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aurisGlass(CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("np_shuffle_button")) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playback.shuffle) AurisColors.Accent else AurisColors.InkTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onToggleLike, modifier = Modifier.testTag("np_like_button")) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            tint = if (isLiked) AurisColors.Accent else AurisColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onOpenLyrics, modifier = Modifier.testTag("np_lyrics_button")) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Timed lyrics",
                            tint = if (lyricsAvailable) AurisColors.Accent else AurisColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onOpenQueue, modifier = Modifier.testTag("np_queue_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Up next queue",
                            tint = AurisColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("np_repeat_button")) {
                        Icon(
                            imageVector = if (playback.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat mode",
                            tint = if (playback.repeatMode != RepeatMode.OFF) AurisColors.Accent else AurisColors.InkTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QueueOverlay(
    playback: PlaybackState,
    onClose: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(text = "UP NEXT", style = AurisType.MicroCaps)
                Text(text = "${playback.queue.size} songs in queue", style = AurisType.SectionEditorial)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playback.queue.isNotEmpty()) {
                    GlassPillButton(text = "Clear", onClick = onClear)
                }
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close queue",
                    onClick = onClose,
                )
            }
        }

        HorizontalDivider(color = AurisColors.Hairline)

        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                val isCurrent = idx == playback.currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isCurrent) AurisColors.Accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelectIndex(idx) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AurisArtwork(
                        url = track.artworkUrl,
                        contentDescription = track.title,
                        seed = track.id,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp)),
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
                    if (idx > 0) {
                        IconButton(onClick = { onMove(idx, idx - 1) }) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = AurisColors.InkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < playback.queue.lastIndex) {
                        IconButton(onClick = { onMove(idx, idx + 1) }) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = AurisColors.InkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = { onRemove(idx) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from queue", tint = AurisColors.InkTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TrackMenuOverlay(
    track: Track,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onStartRadio: () -> Unit,
    onShareCard: () -> Unit,
    onGoToAlbum: ((String, String) -> Unit)? = null,
    onGoToArtist: ((String, String) -> Unit)? = null,
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .aurisGlass(RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AurisArtwork(
                    url = track.artworkUrl,
                    contentDescription = track.title,
                    seed = track.id,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = track.title, style = AurisType.TrackTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text = track.artistText, style = AurisType.TrackSubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = AurisColors.Hairline)

            MenuActionRow(Icons.Rounded.QueuePlayNext, "Play next") { onPlayNext(); onDismiss() }
            MenuActionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") { onAddToQueue(); onDismiss() }
            MenuActionRow(
                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isLiked) "Remove from Liked" else "Like song",
            ) { onToggleLike(); onDismiss() }
            MenuActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to folio") { onAddToPlaylist() }
            MenuActionRow(Icons.Rounded.Radio, "Start radio") { onStartRadio(); onDismiss() }
            MenuActionRow(Icons.Rounded.Share, "Share song card") { onShareCard() }
            if (track.albumId != null && onGoToAlbum != null) {
                MenuActionRow(Icons.Rounded.Album, "Go to album") {
                    onDismiss()
                    onGoToAlbum(track.albumId, track.albumTitle ?: "Album")
                }
            }
            val artist = track.primaryArtist
            if (artist?.id != null && onGoToArtist != null) {
                MenuActionRow(Icons.Rounded.Person, "Go to artist") {
                    onDismiss()
                    onGoToArtist(artist.id, artist.name)
                }
            }
        }
    }
}

@Composable
private fun MenuActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = AurisColors.Ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = AurisType.TrackTitle)
    }
}

@Composable
fun AddToPlaylistOverlay(
    track: Track,
    playlists: List<PlaylistSummary>,
    onDismiss: () -> Unit,
    onPickPlaylist: (String) -> Unit,
    onCreateNew: (String) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .aurisGlass(RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Add to folio", style = AurisType.SectionEditorial)
            Text(text = track.title, style = AurisType.TrackSubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            HorizontalDivider(color = AurisColors.Hairline)

            if (playlists.isEmpty()) {
                Text(
                    text = "No folios yet — create a quick folio below.",
                    style = AurisType.EditorialBody,
                )
            } else {
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onPickPlaylist(pl.id)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = pl.title, style = AurisType.TrackTitle)
                        Text(text = pl.subtitle, style = AurisType.TrackSubtitle)
                    }
                }
            }

            GlassPillButton(
                text = "New Folio: \"${track.artistText.take(18)}\"",
                filled = true,
                onClick = {
                    onCreateNew(track.artistText.take(24))
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
