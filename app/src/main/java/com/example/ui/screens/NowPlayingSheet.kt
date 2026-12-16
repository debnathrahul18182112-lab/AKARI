package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ArtworkTreatment
import com.example.model.PlaybackState
import com.example.model.PlaylistSummary
import com.example.model.RepeatMode
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.player.EqualiserProcessor
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.exp
import kotlin.math.roundToInt

private val NeonCyan = Color(0xFF2EE6D6)
private val NeonViolet = Color(0xFF9B5CFF)
private val NeonMagenta = Color(0xFFFF4FD8)
private val NeonGradientColors = listOf(NeonCyan, NeonViolet, NeonMagenta)

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    visualizerLevelsFlow: StateFlow<FloatArray>,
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

    val ambientBackdrop = if (AurisColors.hasCustomWallpaper) {
        Brush.verticalGradient(
            colors = listOf(
                AurisColors.Void.copy(alpha = 0.62f),
                AurisColors.VoidBottom.copy(alpha = 0.72f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                AurisColors.Void,
                AurisColors.VoidBottom,
                AurisColors.Void,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
            .background(ambientBackdrop)
            .drawBehind {
                // Subtle ambient cyan & magenta room glow matching the neon stage
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonCyan.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.24f),
                        radius = size.width * 0.78f,
                    ),
                    radius = size.width * 0.78f,
                    center = Offset(size.width * 0.18f, size.height * 0.24f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonMagenta.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.62f),
                        radius = size.width * 0.82f,
                    ),
                    radius = size.width * 0.82f,
                    center = Offset(size.width * 0.86f, size.height * 0.62f),
                )
            }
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
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: dismiss, title + audio format badge, track menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("np_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close now playing",
                        tint = AurisColors.Ink.copy(alpha = 0.90f),
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Now Playing",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AurisColors.Ink,
                        ),
                    )
                    val activeOrigin = playback.activeSource ?: if (track.source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null
                    val sourceLabel = when (activeOrigin) {
                        SourceOrigin.SAAVN -> "JioSaavn"
                        SourceOrigin.YTMUSIC -> "YT Music"
                        SourceOrigin.LOCAL -> "Local"
                        else -> null
                    }
                    val sourceTint = when (activeOrigin) {
                        SourceOrigin.SAAVN -> NeonCyan
                        SourceOrigin.YTMUSIC -> NeonMagenta
                        SourceOrigin.LOCAL -> NeonViolet
                        else -> NeonCyan
                    }
                    if (sourceLabel != null || playback.heardFormat.isKnown) {
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (sourceLabel != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(sourceTint.copy(alpha = 0.14f), CircleShape)
                                        .border(0.65.dp, sourceTint.copy(alpha = 0.42f), CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                        .testTag("np_source_pill"),
                                ) {
                                    Text(
                                        text = sourceLabel,
                                        style = AurisType.MonoData.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = sourceTint.copy(alpha = 0.92f),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (playback.heardFormat.isKnown) {
                                Text(
                                    text = playback.heardFormat.badgeText,
                                    style = AurisType.MonoData.copy(
                                        fontSize = 10.sp,
                                        color = NeonCyan.copy(alpha = 0.85f),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { onOpenMore(track) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("np_more_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track menu",
                        tint = AurisColors.Ink.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Artwork Stage — rounded card with crisp cyan-to-magenta neon gradient border & soft outer glow
            val artShape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = 8.dp)
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 310.dp)
                    .aspectRatio(1f)
                    .drawBehind {
                        val cornerPx = 22.dp.toPx()
                        val borderBrush = Brush.linearGradient(
                            colors = NeonGradientColors,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        )
                        // Soft multi-layer neon outer glow around the album card
                        drawRoundRect(
                            brush = borderBrush,
                            topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()),
                            size = Size(size.width + 12.dp.toPx(), size.height + 12.dp.toPx()),
                            cornerRadius = CornerRadius(cornerPx + 6.dp.toPx(), cornerPx + 6.dp.toPx()),
                            alpha = 0.14f,
                            style = Stroke(width = 14.dp.toPx()),
                        )
                        drawRoundRect(
                            brush = borderBrush,
                            topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                            size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                            cornerRadius = CornerRadius(cornerPx + 3.dp.toPx(), cornerPx + 3.dp.toPx()),
                            alpha = 0.26f,
                            style = Stroke(width = 7.dp.toPx()),
                        )
                        drawRoundRect(
                            brush = borderBrush,
                            topLeft = Offset(-1.dp.toPx(), -1.dp.toPx()),
                            size = Size(size.width + 2.dp.toPx(), size.height + 2.dp.toPx()),
                            cornerRadius = CornerRadius(cornerPx + 1.dp.toPx(), cornerPx + 1.dp.toPx()),
                            alpha = 0.48f,
                            style = Stroke(width = 3.dp.toPx()),
                        )
                    }
                    .clip(artShape)
                    .border(
                        width = 1.75.dp,
                        brush = Brush.linearGradient(colors = NeonGradientColors),
                        shape = artShape,
                    )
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

            // Real-Time Music-Reactive Mirrored Neon Waveform Visualizer directly below album art
            NeonWaveformVisualizer(
                levelsFlow = visualizerLevelsFlow,
                isPlaying = playback.isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 4.dp)
                    .testTag("np_neon_visualizer"),
            )

            // Track Title & Artist row with glowing pink Heart (left) & More (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleLike()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        NeonMagenta.copy(alpha = if (isLiked) 0.34f else 0.16f),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = size.minDimension * 0.56f,
                            )
                        }
                        .testTag("np_like_button"),
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        tint = NeonMagenta,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = track.title,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Ink,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = track.artistText,
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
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
                            style = AurisType.TrackSubtitle.copy(color = NeonMagenta),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                IconButton(
                    onClick = { onOpenMore(track) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("np_row_more_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More track actions",
                        tint = AurisColors.Ink.copy(alpha = 0.84f),
                        modifier = Modifier.size(23.dp),
                    )
                }
            }

            // Glowing Cyan-to-Pink Seek Progress Bar + Elapsed / Remaining Timestamps
            NeonSeekBar(
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                onSeek = onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )

            // Primary Transport Row (Shuffle · Previous · Glowing Pink Play/Pause · Next · Repeat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggleShuffle()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .drawBehind {
                            if (playback.shuffle) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(NeonMagenta.copy(alpha = 0.30f), Color.Transparent),
                                    ),
                                    radius = size.minDimension * 0.52f,
                                )
                            }
                        }
                        .testTag("np_shuffle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.shuffle) NeonMagenta else NeonCyan.copy(alpha = 0.72f),
                        modifier = Modifier.size(23.dp),
                    )
                }

                IconButton(
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onPrevious()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(NeonCyan.copy(alpha = 0.22f), Color.Transparent),
                                ),
                                radius = size.minDimension * 0.50f,
                            )
                        }
                        .testTag("np_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = NeonCyan,
                        modifier = Modifier.size(32.dp),
                    )
                }

                // Glowing Neon Pink-Bordered Center Play/Pause Circle with Crisp Cyan Icon
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .drawBehind {
                            val r = size.minDimension / 2f
                            // Multi-layer outer neon pink halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        NeonMagenta.copy(alpha = 0.42f),
                                        NeonMagenta.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                ),
                                radius = r * 1.48f,
                            )
                            drawCircle(
                                color = NeonMagenta.copy(alpha = 0.32f),
                                radius = r + 2.dp.toPx(),
                                style = Stroke(width = 6.dp.toPx()),
                            )
                        }
                        .clip(CircleShape)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonMagenta.copy(alpha = 0.24f),
                                    AurisColors.Surface.copy(alpha = 0.92f),
                                ),
                            ),
                            shape = CircleShape,
                        )
                        .border(
                            width = 2.4.dp,
                            brush = Brush.sweepGradient(
                                colors = listOf(NeonMagenta, Color(0xFFFF7AE8), NeonViolet, NeonMagenta),
                            ),
                            shape = CircleShape,
                        )
                        .testTag("np_play_pause_button")
                        .clickable {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            color = NeonCyan,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Play",
                            tint = NeonCyan,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onNext()
                    },
                    modifier = Modifier
                        .size(52.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(NeonCyan.copy(alpha = 0.22f), Color.Transparent),
                                ),
                                radius = size.minDimension * 0.50f,
                            )
                        }
                        .testTag("np_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = NeonCyan,
                        modifier = Modifier.size(32.dp),
                    )
                }

                IconButton(
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onCycleRepeat()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .drawBehind {
                            if (playback.repeatMode != RepeatMode.OFF) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(NeonViolet.copy(alpha = 0.34f), Color.Transparent),
                                    ),
                                    radius = size.minDimension * 0.52f,
                                )
                            }
                        }
                        .testTag("np_repeat_button"),
                ) {
                    Icon(
                        imageVector = if (playback.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Repeat mode",
                        tint = if (playback.repeatMode != RepeatMode.OFF) NeonCyan else NeonViolet.copy(alpha = 0.80f),
                        modifier = Modifier.size(23.dp),
                    )
                }
            }

            // Sleek Secondary Pill Actions: Lyrics & Up Next Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NowPlayingActionChip(
                    icon = Icons.Rounded.Lyrics,
                    label = "Lyrics",
                    highlighted = lyricsAvailable,
                    onClick = onOpenLyrics,
                    testTag = "np_lyrics_button",
                )
                NowPlayingActionChip(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Up Next",
                    highlighted = false,
                    onClick = onOpenQueue,
                    testTag = "np_queue_button",
                )
            }
        }
    }
}

@Composable
private fun NowPlayingActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val rimColor = if (highlighted) NeonCyan.copy(alpha = 0.55f) else AurisColors.HairlineStrong
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(AurisColors.Surface.copy(alpha = 0.65f), CircleShape)
            .border(0.85.dp, rimColor, CircleShape)
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) NeonCyan else AurisColors.InkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = AurisType.MonoData.copy(
                fontSize = 11.sp,
                color = if (highlighted) AurisColors.Ink else AurisColors.InkSecondary,
            ),
        )
    }
}

/**
 * Real-Time Music-Reactive Mirrored Neon Waveform Visualizer.
 * - Driven directly by live PCM FFT energy levels from [EqualiserProcessor] (no RECORD_AUDIO needed).
 * - Playing: 40 mirrored vertical bars dance smoothly in real time with cyan -> violet -> magenta gradient & glow.
 * - Paused: smoothly collapses every bar down to 0 into a single glowing straight horizontal linear line,
 *   then idles the frame loop for zero background GPU/CPU overhead.
 */
@Composable
private fun NeonWaveformVisualizer(
    levelsFlow: StateFlow<FloatArray>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val rawLevels by levelsFlow.collectAsStateWithLifecycle()
    val latestLevels = rememberUpdatedState(rawLevels)
    val barCount = EqualiserProcessor.VISUALIZER_BAR_COUNT
    val displayed = remember { FloatArray(barCount) }
    val frameTick = remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        if (isPlaying) {
            while (true) {
                withFrameNanos { nowNanos ->
                    val dt = if (lastNanos == 0L) 0.016f else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    lastNanos = nowNanos
                    val target = latestLevels.value
                    val attackLerp = 1f - exp(-dt * 26f)
                    val decayLerp = 1f - exp(-dt * 10.5f)
                    for (i in 0 until barCount) {
                        val self = if (i < target.size) target[i] else 0f
                        val left = if (i > 0 && i - 1 < target.size) target[i - 1] else self
                        val right = if (i + 1 < barCount && i + 1 < target.size) target[i + 1] else self
                        val coupled = (self * 0.74f + left * 0.13f + right * 0.13f).coerceIn(0f, 1f)
                        val cur = displayed[i]
                        val factor = if (coupled > cur) attackLerp else decayLerp
                        displayed[i] = cur + (coupled - cur) * factor
                    }
                    frameTick.intValue++
                }
            }
        } else {
            // Smoothly collapse every bar to 0 into a glowing straight horizontal linear line
            var stillAnimating = true
            while (stillAnimating) {
                withFrameNanos { nowNanos ->
                    val dt = if (lastNanos == 0L) 0.016f else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    lastNanos = nowNanos
                    val collapseLerp = 1f - exp(-dt * 12f)
                    var maxRemaining = 0f
                    for (i in 0 until barCount) {
                        val next = displayed[i] * (1f - collapseLerp)
                        if (next < 0.002f) {
                            displayed[i] = 0f
                        } else {
                            displayed[i] = next
                            if (next > maxRemaining) maxRemaining = next
                        }
                    }
                    frameTick.intValue++
                    if (maxRemaining <= 0.002f) {
                        displayed.fill(0f)
                        stillAnimating = false
                    }
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        // Subscribe Canvas draw phase to animation ticks without recomposing parent UI
        val tick = frameTick.intValue
        if (tick < 0 || size.width <= 0f || size.height <= 0f) return@Canvas

        val centerY = size.height * 0.5f
        val maxHalfHeight = (size.height * 0.45f).coerceAtLeast(4f)
        val gradientBrush = Brush.horizontalGradient(
            colors = NeonGradientColors,
            startX = 0f,
            endX = size.width,
        )

        // Glowing straight horizontal linear centerline (anchors playing bars & remains as crisp line when paused)
        drawLine(
            brush = gradientBrush,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 7.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = 0.18f,
        )
        drawLine(
            brush = gradientBrush,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = 0.42f,
        )
        drawLine(
            brush = gradientBrush,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = 0.94f,
        )

        val stepX = size.width / barCount.toFloat()
        val coreStroke = (stepX * 0.36f).coerceIn(1.8.dp.toPx(), 3.6.dp.toPx())
        val midGlowStroke = coreStroke * 1.95f
        val outerGlowStroke = coreStroke * 3.1f

        for (i in 0 until barCount) {
            val level = displayed[i]
            if (level <= 0.003f) continue
            val x = stepX * (i + 0.5f)
            val halfH = level * maxHalfHeight
            val topY = centerY - halfH
            val bottomY = centerY + halfH

            // Outer soft neon aura
            drawLine(
                brush = gradientBrush,
                start = Offset(x, topY),
                end = Offset(x, bottomY),
                strokeWidth = outerGlowStroke,
                cap = StrokeCap.Round,
                alpha = 0.16f * level.coerceIn(0.3f, 1f),
            )
            // Mid glow halo
            drawLine(
                brush = gradientBrush,
                start = Offset(x, topY),
                end = Offset(x, bottomY),
                strokeWidth = midGlowStroke,
                cap = StrokeCap.Round,
                alpha = 0.34f * level.coerceIn(0.4f, 1f),
            )
            // Crisp neon vertical mirrored bar
            drawLine(
                brush = gradientBrush,
                start = Offset(x, topY),
                end = Offset(x, bottomY),
                strokeWidth = coreStroke,
                cap = StrokeCap.Round,
                alpha = 0.98f,
            )
            // Bright white-core filament on energetic peaks for authentic neon tube luminance
            if (level > 0.25f) {
                drawLine(
                    color = Color.White,
                    start = Offset(x, centerY - halfH * 0.62f),
                    end = Offset(x, centerY + halfH * 0.62f),
                    strokeWidth = (coreStroke * 0.36f).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                    alpha = ((level - 0.25f) * 0.55f).coerceIn(0f, 0.42f),
                )
            }
        }
    }
}

@Composable
private fun NeonSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val latestDuration = rememberUpdatedState(durationMs)
    val latestOnSeek = rememberUpdatedState(onSeek)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val progress = if (isDragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val shownPositionMs = if (isDragging) {
        (dragFraction * durationMs).toLong().coerceIn(0L, durationMs.coerceAtLeast(0L))
    } else {
        positionMs.coerceAtLeast(0L)
    }
    val remainingMs = (durationMs - shownPositionMs).coerceAtLeast(0L)

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        val dur = latestDuration.value
                        if (dur > 0L) {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            latestOnSeek.value((frac * dur).toLong())
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val dur = latestDuration.value
                            if (dur > 0L) {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                latestOnSeek.value((dragFraction * dur).toLong())
                            }
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                    )
                }
                .testTag("np_seek_bar"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height * 0.5f
                val padX = 7.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val thumbX = padX + usableW * progress

                // Subtle inactive track
                drawLine(
                    color = AurisColors.Ink.copy(alpha = 0.16f),
                    start = Offset(padX, centerY),
                    end = Offset(padX + usableW, centerY),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val trackBrush = Brush.horizontalGradient(
                    colors = NeonGradientColors,
                    startX = padX,
                    endX = padX + usableW,
                )

                // Active neon glowing track
                if (thumbX > padX) {
                    drawLine(
                        brush = trackBrush,
                        start = Offset(padX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = 10.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = 0.22f,
                    )
                    drawLine(
                        brush = trackBrush,
                        start = Offset(padX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = 0.42f,
                    )
                    drawLine(
                        brush = trackBrush,
                        start = Offset(padX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = 3.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = 1f,
                    )
                }

                // Glowing thumb dot (interpolated cyan -> violet -> magenta tint)
                val thumbColor = when {
                    progress < 0.5f -> lerpNeonColor(NeonCyan, NeonViolet, progress * 2f)
                    else -> lerpNeonColor(NeonViolet, NeonMagenta, (progress - 0.5f) * 2f)
                }
                val thumbRadius = if (isDragging) 7.5.dp.toPx() else 6.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(thumbColor.copy(alpha = 0.58f), Color.Transparent),
                        center = Offset(thumbX, centerY),
                        radius = thumbRadius * 2.4f,
                    ),
                    radius = thumbRadius * 2.4f,
                    center = Offset(thumbX, centerY),
                )
                drawCircle(
                    color = thumbColor,
                    radius = thumbRadius,
                    center = Offset(thumbX, centerY),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = thumbRadius * 0.44f,
                    center = Offset(thumbX, centerY),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTimeMs(shownPositionMs),
                style = AurisType.MonoData.copy(
                    fontSize = 11.sp,
                    color = AurisColors.InkSecondary,
                ),
            )
            Text(
                text = if (durationMs > 0L) "-${formatTimeMs(remainingMs)}" else "0:00",
                style = AurisType.MonoData.copy(
                    fontSize = 11.sp,
                    color = AurisColors.InkSecondary,
                ),
            )
        }
    }
}

private fun lerpNeonColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f,
    )
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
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
            .background(AurisColors.Void.copy(alpha = 1f))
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
                .clip(RoundedCornerShape(24.dp))
                .background(AurisColors.SurfaceElevated.copy(alpha = 1f), RoundedCornerShape(24.dp))
                .border(1.dp, AurisColors.HairlineStrong, RoundedCornerShape(24.dp))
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
                .clip(RoundedCornerShape(24.dp))
                .background(AurisColors.SurfaceElevated.copy(alpha = 1f), RoundedCornerShape(24.dp))
                .border(1.dp, AurisColors.HairlineStrong, RoundedCornerShape(24.dp))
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
