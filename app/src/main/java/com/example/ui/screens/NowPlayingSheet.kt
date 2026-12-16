package com.example.ui.screens

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.lyrics.LyricsDocument
import com.example.model.ArtworkTreatment
import com.example.model.PlaybackState
import com.example.model.PlaylistSummary
import com.example.model.RepeatMode
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    @Suppress("UNUSED_PARAMETER") visualizerLevelsFlow: StateFlow<FloatArray>,
    isLiked: Boolean,
    treatment: ArtworkTreatment,
    lyricsAvailable: Boolean,
    lyricsDoc: LyricsDocument? = null,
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
    onOpenEqualiser: () -> Unit = {},
    onOpenMore: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
) {
    BackHandler(onBack = onClose)
    val track = playback.currentTrack ?: return
    val view = LocalView.current
    val context = LocalContext.current
    val haptics = LocalHapticsEnabled.current
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val outputRoute = remember(track.id, playback.isPlaying) {
        detectAudioOutputRoute(context)
    }

    val activeOrigin = playback.activeSource ?: if (track.source == SourceOrigin.LOCAL) SourceOrigin.LOCAL else null
    val sourceLabel = when (activeOrigin) {
        SourceOrigin.SAAVN -> "JioSaavn"
        SourceOrigin.YTMUSIC -> "YT Music"
        SourceOrigin.LOCAL -> "Local"
        else -> "AKARI"
    }

    val activeLyricIndex = remember(lyricsDoc, playback.positionMs) {
        val lines = lyricsDoc?.lines ?: return@remember -1
        if (lines.isEmpty()) return@remember -1
        if (!lyricsDoc.isSynced) return@remember 0
        var idx = 0
        for (i in lines.indices) {
            if (playback.positionMs >= lines[i].startMs - 140L) idx = i else break
        }
        idx.coerceIn(0, lines.lastIndex)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
            .background(AurisColors.Void)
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
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Editorial Header: Dismiss + Bold Uppercase Title & Artist/Output Subtitle + Queue / EQ / More
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Top,
                ) {
                    GlassCircleButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close now playing",
                        onClick = onClose,
                        size = 42.dp,
                        iconSize = 24.dp,
                        testTag = "np_close_button",
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title.uppercase(),
                            style = AurisType.DisplayTrack,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = track.artistText,
                            style = AurisType.EditorialSub,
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
                        Spacer(Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("np_source_pill"),
                        ) {
                            Text(
                                text = "$sourceLabel • $outputRoute",
                                style = AurisType.MicroCaps.copy(
                                    color = AurisColors.Accent,
                                    letterSpacing = 0.8.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (playback.heardFormat.isKnown) {
                                Text(
                                    text = playback.heardFormat.badgeText,
                                    style = AurisType.MonoData.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircleButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Up Next Queue",
                        onClick = onOpenQueue,
                        size = 40.dp,
                        iconSize = 18.dp,
                        testTag = "np_queue_button",
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.Equalizer,
                        contentDescription = "Equaliser",
                        onClick = {
                            onClose()
                            onOpenEqualiser()
                        },
                        size = 40.dp,
                        iconSize = 18.dp,
                        testTag = "np_eq_button",
                    )
                    GlassCircleButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Track menu",
                        onClick = { onOpenMore(track) },
                        size = 40.dp,
                        iconSize = 18.dp,
                        testTag = "np_more_button",
                    )
                }
            }

            // Asymmetric Split Centerpiece: Left 58dp Vertical Tactile Pill Dock + Right Rotating Vinyl Turntable Disc
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                val discOuterSize = min(maxWidth - 78.dp, min(maxHeight - 36.dp, 310.dp))
                    .coerceAtLeast(210.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Left Vertical Tactile Pill Control Dock
                    VerticalTransportPillDock(
                        isPlaying = playback.isPlaying,
                        isBuffering = playback.isBuffering,
                        shuffle = playback.shuffle,
                        repeatMode = playback.repeatMode,
                        isLiked = isLiked,
                        onToggleShuffle = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleShuffle()
                        },
                        onPrevious = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onPrevious()
                        },
                        onTogglePlayPause = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onTogglePlayPause()
                        },
                        onNext = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onNext()
                        },
                        onCycleRepeat = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onCycleRepeat()
                        },
                        onToggleLike = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleLike()
                        },
                    )

                    // Right Oversized Rotating Vinyl Disc + Interactive Curved Progress Arc
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        VinylTurntableDisc(
                            artworkUrl = track.artworkUrl,
                            title = track.title,
                            seed = track.id,
                            treatment = treatment,
                            isPlaying = playback.isPlaying,
                            isBuffering = playback.isBuffering,
                            positionMs = playback.positionMs,
                            durationMs = playback.durationMs,
                            discSize = discOuterSize,
                            onSeek = onSeek,
                            onCycleTreatment = {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onCycleTreatment()
                            },
                            modifier = Modifier.offset(x = 12.dp),
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatTimeMs(playback.positionMs),
                                style = AurisType.MonoData.copy(
                                    color = AurisColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            if (treatment != ArtworkTreatment.ORIGINAL) {
                                Text(
                                    text = treatment.label.uppercase(),
                                    style = AurisType.MicroCaps.copy(color = AurisColors.Accent, fontSize = 9.sp),
                                )
                            }
                            Text(
                                text = if (playback.durationMs > 0L) formatTimeMs(playback.durationMs) else "0:00",
                                style = AurisType.MonoData.copy(color = AurisColors.InkSecondary),
                            )
                        }
                    }
                }
            }

            // Bottom Synced Live Lyrics Strip + Solid Tactile "See All Lyrics" Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (playback.error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AurisColors.WarningContainer)
                            .border(1.dp, AurisColors.WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = playback.error,
                            style = AurisType.TrackSubtitle.copy(color = AurisColors.WarningAmber),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val lines = lyricsDoc?.lines.orEmpty()
                val activeLine = if (activeLyricIndex in lines.indices) lines[activeLyricIndex].text else null
                val nextLine = if (activeLyricIndex in lines.indices && activeLyricIndex + 1 < lines.size) {
                    lines[activeLyricIndex + 1].text
                } else null

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softSurface(shape = RoundedCornerShape(20.dp), elevated = false)
                        .clickable(onClick = onOpenLyrics)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!activeLine.isNullOrBlank()) {
                        Text(
                            text = activeLine,
                            style = AurisType.TrackTitle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AurisColors.Ink,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        if (!nextLine.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = nextLine,
                                style = AurisType.TrackSubtitle.copy(
                                    fontSize = 12.sp,
                                    color = AurisColors.InkSecondary,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        Text(
                            text = if (lyricsAvailable) "Synced lyrics ready" else "Tap to open lyrics stage",
                            style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .softSurface(shape = CircleShape, elevated = true)
                        .testTag("np_lyrics_button")
                        .clickable(onClick = onOpenLyrics)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "See All Lyrics",
                        tint = AurisColors.Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "SEE ALL LYRICS",
                        style = AurisType.CapsuleCaps.copy(color = AurisColors.Ink),
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalTransportPillDock(
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    isLiked: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .softSurface(shape = CircleShape, elevated = true, elevation = 8.dp)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .size(40.dp)
                .testTag("np_shuffle_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffle) AurisColors.Accent else AurisColors.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(
            onClick = onPrevious,
            modifier = Modifier
                .size(42.dp)
                .testTag("np_prev_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                tint = AurisColors.Ink,
                modifier = Modifier.size(26.dp),
            )
        }

        // Tactile Electric-Blue Center Play/Pause Button (zero red/pink)
        Box(
            modifier = Modifier
                .size(46.dp)
                .shadow(6.dp, CircleShape, ambientColor = AurisColors.Accent.copy(alpha = 0.45f))
                .clip(CircleShape)
                .background(
                    brush = Brush.verticalGradient(
                        listOf(AurisColors.GlowSecondary, AurisColors.Accent),
                    ),
                    shape = CircleShape,
                )
                .testTag("np_play_pause_button")
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier
                .size(42.dp)
                .testTag("np_next_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                tint = AurisColors.Ink,
                modifier = Modifier.size(26.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .size(40.dp)
                .testTag("np_repeat_button"),
        ) {
            Icon(
                imageVector = if (repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = "Repeat mode",
                tint = if (repeatMode != RepeatMode.OFF) AurisColors.Accent else AurisColors.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        // Electric Blue Like Heart (Strict Zero Red Rule)
        IconButton(
            onClick = onToggleLike,
            modifier = Modifier
                .size(40.dp)
                .testTag("np_like_button"),
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike" else "Like",
                tint = if (isLiked) AurisColors.Accent else AurisColors.InkSecondary,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun VinylTurntableDisc(
    artworkUrl: String?,
    title: String,
    seed: String,
    treatment: ArtworkTreatment,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    discSize: androidx.compose.ui.unit.Dp,
    onSeek: (Long) -> Unit,
    onCycleTreatment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val latestDuration = rememberUpdatedState(durationMs)
    val latestOnSeek = rememberUpdatedState(onSeek)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var boxSizePx by remember { mutableFloatStateOf(1f) }
    var rotationDegrees by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, isBuffering, seed) {
        var lastNanos = 0L
        if (isPlaying && !isBuffering) {
            while (true) {
                withFrameNanos { nowNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        rotationDegrees = (rotationDegrees + dt * 22f) % 360f
                    }
                    lastNanos = nowNanos
                }
            }
        }
    }

    val progress = if (isDragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    fun angleFractionFromOffset(offset: Offset): Float {
        val cx = boxSizePx / 2f
        val cy = boxSizePx / 2f
        val dx = offset.x - cx
        val dy = offset.y - cy
        // Start at 12 o'clock (-90 deg) and sweep clockwise [0..1]
        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
        if (deg < 0f) deg += 360f
        return (deg / 360f).coerceIn(0f, 1f)
    }

    val trackBg = AurisColors.Hairline
    val accentStart = AurisColors.Accent
    val accentEnd = AurisColors.GlowSecondary
    val grooveColor = if (AurisColors.IsLight) Color(0x140F172A) else Color(0x18FFFFFF)
    val rimColor = AurisColors.SoftHighlight
    val spindleOuter = AurisColors.SurfaceElevated
    val spindleInner = AurisColors.Void

    Box(
        modifier = modifier
            .size(discSize)
            .onSizeChanged { boxSizePx = minOf(it.width, it.height).toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val cx = boxSizePx / 2f
                    val cy = boxSizePx / 2f
                    val dist = kotlin.math.hypot(offset.x - cx, offset.y - cy)
                    val arcThreshold = (boxSizePx / 2f) * 0.78f
                    if (dist >= arcThreshold) {
                        val frac = angleFractionFromOffset(offset)
                        val dur = latestDuration.value
                        if (dur > 0L) {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            latestOnSeek.value((frac * dur).toLong())
                        }
                    } else {
                        onCycleTreatment()
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = angleFractionFromOffset(offset)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragFraction = angleFractionFromOffset(change.position)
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
        // Outer Curved Progress Arc Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.5.dp.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Inactive track circle
            drawArc(
                color = trackBg,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active electric blue gradient progress arc
            if (progress > 0.002f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(accentStart, accentEnd, accentStart)),
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Thumb dot along the circular arc
            val rad = Math.toRadians((-90f + progress * 360f).toDouble())
            val arcRadius = arcSize.width / 2f
            val tx = size.width / 2f + cos(rad).toFloat() * arcRadius
            val ty = size.height / 2f + sin(rad).toFloat() * arcRadius
            drawCircle(
                color = accentStart.copy(alpha = 0.28f),
                radius = 10.dp.toPx(),
                center = Offset(tx, ty),
            )
            drawCircle(
                color = accentEnd,
                radius = 5.5.dp.toPx(),
                center = Offset(tx, ty),
            )
            drawCircle(
                color = Color.White,
                radius = 2.2.dp.toPx(),
                center = Offset(tx, ty),
            )
        }

        // Tactile Soft-3D Vinyl Platter & Rotating Artwork
        val platterSize = discSize - 34.dp
        Box(
            modifier = Modifier
                .size(platterSize)
                .softSurface(shape = CircleShape, elevated = true, elevation = 10.dp)
                .padding(8.dp)
                .testTag("np_artwork_stage"),
            contentAlignment = Alignment.Center,
        ) {
            AurisArtwork(
                url = artworkUrl,
                contentDescription = title,
                treatment = treatment,
                seed = seed,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = rotationDegrees }
                    .clip(CircleShape),
            )

            // Concentric vinyl grooves overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                listOf(0.88f, 0.74f, 0.58f).forEach { factor ->
                    drawCircle(
                        color = grooveColor,
                        radius = r * factor,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                drawCircle(
                    color = rimColor,
                    radius = r - 1.dp.toPx(),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            // Center Turntable Spindle Hub
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(spindleOuter, CircleShape)
                    .border(1.5.dp, AurisColors.SoftHighlight, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(spindleInner, CircleShape)
                        .border(1.dp, AurisColors.Accent, CircleShape),
                )
            }
        }
    }
}

private fun detectAudioOutputRoute(context: Context): String = runCatching {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching "Speaker"
    val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    when {
        devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        } -> "Bluetooth"
        devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        } -> "Wired"
        else -> "Speaker"
    }
}.getOrDefault("Speaker")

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
            .background(AurisColors.Void)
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
                Text(text = "UP NEXT", style = AurisType.MicroCaps.copy(color = AurisColors.Accent))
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
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .softSurface(
                            shape = RoundedCornerShape(18.dp),
                            elevated = isCurrent,
                            accentBorder = isCurrent,
                        )
                        .clickable { onSelectIndex(idx) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AurisArtwork(
                        url = track.artworkUrl,
                        contentDescription = track.title,
                        seed = track.id,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = AurisType.TrackTitle.copy(
                                color = if (isCurrent) AurisColors.Accent else AurisColors.Ink,
                            ),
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
            .background(MaterialTheme.colorScheme.scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .softSurface(shape = RoundedCornerShape(24.dp), elevated = true, elevation = 12.dp)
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
                        .clip(RoundedCornerShape(12.dp)),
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
            .background(MaterialTheme.colorScheme.scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .softSurface(shape = RoundedCornerShape(24.dp), elevated = true, elevation = 12.dp)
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
