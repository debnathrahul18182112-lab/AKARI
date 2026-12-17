package com.example.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.lyrics.LyricsDocument
import com.example.model.ArtworkTreatment
import com.example.model.PlaybackState
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    @Suppress("UNUSED_PARAMETER") visualizerLevelsFlow: StateFlow<FloatArray>,
    isLiked: Boolean,
    treatment: ArtworkTreatment,
    @Suppress("UNUSED_PARAMETER") lyricsAvailable: Boolean,
    lyricsDoc: LyricsDocument? = null,
    @Suppress("UNUSED_PARAMETER") wallpaperPresetId: String = "none",
    @Suppress("UNUSED_PARAMETER") wallpaperPath: String = "",
    @Suppress("UNUSED_PARAMETER") wallpaperDim: Float = 0.58f,
    sleepTimerRemainingMs: Long? = null,
    sleepTimerEndOfTrack: Boolean = false,
    downloadedIds: Set<String> = emptySet(),
    downloadProgress: Map<String, Float> = emptyMap(),
    offlineDownloadsEnabled: Boolean = true,
    onClose: () -> Unit,
    onCycleTreatment: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onAddToPlaylist: () -> Unit = {},
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualiser: () -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onToggleDownload: (Track) -> Unit = {},
    onSelectPlaybackSpeed: (Float) -> Unit = {},
    onOpenMore: (Track) -> Unit,
    onOpenArtist: (String, String) -> Unit,
) {
    BackHandler(onBack = onClose)
    val track = playback.currentTrack ?: return
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showPlaybackSpeedSheet by remember { mutableStateOf(false) }
    val sleepTimerActive = sleepTimerEndOfTrack || sleepTimerRemainingMs != null
    val isDownloaded = track.id in downloadedIds
    val trackDownloadProgress = downloadProgress[track.id]
    val speedActive = abs(playback.playbackSpeed - 1.0f) > 0.01f

    // Continuous 26s vinyl rotation when playing; pauses cleanly at current angle
    val vinylRotation = remember(track.id) { Animatable(0f) }
    LaunchedEffect(playback.isPlaying, track.id) {
        if (playback.isPlaying) {
            val startDeg = vinylRotation.value % 360f
            vinylRotation.snapTo(startDeg)
            vinylRotation.animateTo(
                targetValue = startDeg + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 26_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            )
        } else {
            vinylRotation.stop()
        }
    }

    // Spring scale pop for Sakura heart on toggle
    val likePopScale = remember(track.id) { Animatable(1f) }
    var lastObservedLiked by remember(track.id) { mutableStateOf(isLiked) }
    LaunchedEffect(isLiked, track.id) {
        if (isLiked != lastObservedLiked) {
            lastObservedLiked = isLiked
            if (isLiked) {
                likePopScale.snapTo(1.28f)
                likePopScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.48f, stiffness = 420f),
                )
            } else {
                likePopScale.snapTo(0.88f)
                likePopScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                )
            }
        }
    }

    // Expressive morphing corner radius on Play/Pause orb
    val playOrbRadius by animateDpAsState(
        targetValue = if (playback.isPlaying) 22.dp else 32.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "np_play_orb_radius",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
            .background(AurisColors.Background)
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
            },
    ) {
        // 1. Blurred Artwork Top Ambient Wash (~54% height) fading into pure #0B0C12 by 96%
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.54f)
                .align(Alignment.TopCenter),
        ) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(36.dp)
                    .alpha(0.76f)
            } else {
                Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
            }
            AurisArtwork(
                url = track.artworkUrl,
                contentDescription = null,
                treatment = treatment,
                fallbackRes = R.mipmap.ic_launcher,
                seed = track.id,
                modifier = blurModifier,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color(0x1F0B0C12),
                            0.55f to Color(0x730B0C12),
                            0.96f to Color(0xFF0B0C12),
                            1.00f to Color(0xFF0B0C12),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 2. Clean Top Bar: Back/Collapse left, "Now Playing" center, Sakura Like heart right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("np_close_button")
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse now playing",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Text(
                    text = "Now Playing",
                    style = AurisType.TrackTitle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("np_like_button")
                        .clickable {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleLike()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(
                                width = 1.dp,
                                color = if (isLiked) Color(0x66F9A8D4) else Color.White.copy(alpha = 0.12f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Remove from favourites" else "Favourite",
                            tint = if (isLiked) AurisColors.AlyaSakura else Color.White,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = likePopScale.value
                                    scaleY = likePopScale.value
                                },
                        )
                    }
                }
            }

            // 3. Centered Floating Circular Album Art (236.dp) with Slow Vinyl Spin
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                contentAlignment = Alignment.Center,
            ) {
                val artSize = min(maxWidth * 0.74f, min(maxHeight * 0.88f, 236.dp))
                    .coerceAtLeast(164.dp)
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .testTag("np_artwork_stage")
                        .shadow(
                            elevation = 24.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                        )
                        .graphicsLayer { rotationZ = vinylRotation.value }
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onCycleTreatment()
                            },
                            onLongClick = {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onOpenMore(track)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AurisArtwork(
                        url = track.artworkUrl,
                        contentDescription = track.title,
                        treatment = treatment,
                        fallbackRes = R.mipmap.ic_launcher,
                        seed = track.id,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // 4. Centered Track Title, Artist & 3-Line Inline Synced Lyrics Preview
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                val artist = track.primaryArtist
                                if (artist?.id != null) {
                                    onClose()
                                    onOpenArtist(artist.id, artist.name)
                                }
                            },
                            onLongClick = {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                onOpenMore(track)
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = track.title,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = track.artistText,
                        style = AurisType.EditorialSub.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.56f),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                InlineSyncedLyricsPreview(
                    lyricsDoc = lyricsDoc,
                    positionMs = playback.positionMs,
                    onClick = onOpenLyrics,
                )
            }

            Spacer(Modifier.height(10.dp))

            // 5. Sleek Alya-Gradient Scrubber + 5-Control Transport + 4-Pill Utility Strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            style = AurisType.TrackSubtitle.copy(
                                fontSize = 12.sp,
                                color = AurisColors.WarningAmber,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                AlyaGradientScrubber(
                    trackId = track.id,
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeek = onSeek,
                )

                // 5-Control Transport Row: Shuffle, Previous, Morphing Play/Pause Orb, Next, Queue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportIconButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.shuffle) AurisColors.AlyaSakura else Color.White.copy(alpha = 0.65f),
                        iconSize = 22.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleShuffle()
                        },
                        testTag = "np_shuffle_button",
                    )

                    val prevInteraction = remember { MutableInteractionSource() }
                    val prevPressed by prevInteraction.collectIsPressedAsState()
                    val prevScale by animateFloatAsState(
                        targetValue = if (prevPressed) 0.88f else 1f,
                        animationSpec = AurisMotion.alyaSpring(),
                        label = "np_prev_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = prevScale
                                scaleY = prevScale
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                            .testTag("np_prev_button")
                            .clickable(
                                interactionSource = prevInteraction,
                                indication = null,
                            ) {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onPrevious()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    // Expressive 64.dp glowing Alya-gradient Play/Pause orb with morphing corner radius
                    val playOrbInteraction = remember { MutableInteractionSource() }
                    val playOrbPressed by playOrbInteraction.collectIsPressedAsState()
                    val playOrbScale by animateFloatAsState(
                        targetValue = if (playOrbPressed) 0.92f else 1f,
                        animationSpec = AurisMotion.alyaSpring(),
                        label = "np_orb_press_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer {
                                scaleX = playOrbScale
                                scaleY = playOrbScale
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x5CE9B8FF),
                                        Color(0x2EF9A8D4),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                        }
                        val orbShape = RoundedCornerShape(playOrbRadius)
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(orbShape)
                                .background(AurisColors.AlyaAccentGradient, orbShape)
                                .testTag("np_play_pause_button")
                                .clickable(
                                    interactionSource = playOrbInteraction,
                                    indication = null,
                                ) {
                                    if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onTogglePlayPause()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (playback.isBuffering) {
                                CircularProgressIndicator(
                                    color = AurisColors.OnAlyaAccent,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(26.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                    tint = AurisColors.OnAlyaAccent,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    val nextPressed by nextInteraction.collectIsPressedAsState()
                    val nextScale by animateFloatAsState(
                        targetValue = if (nextPressed) 0.88f else 1f,
                        animationSpec = AurisMotion.alyaSpring(),
                        label = "np_next_scale",
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = nextScale
                                scaleY = nextScale
                            }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                            .testTag("np_next_button")
                            .clickable(
                                interactionSource = nextInteraction,
                                indication = null,
                            ) {
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onNext()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    TransportIconButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = Color.White.copy(alpha = 0.72f),
                        iconSize = 23.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenQueue()
                        },
                        testTag = "np_queue_button",
                    )
                }

                // Compact Bottom Utility Pill Strip: EQ, Speed, Offline, Sleep
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UtilityPillChip(
                        icon = Icons.Rounded.Equalizer,
                        label = "EQ",
                        active = false,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onClose()
                            onOpenEqualiser()
                        },
                        testTag = "np_eq_button",
                        modifier = Modifier.weight(1f),
                    )

                    UtilityPillChip(
                        icon = Icons.Rounded.Speed,
                        label = "${formatSpeedLabel(playback.playbackSpeed)}x",
                        active = speedActive,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSelectPlaybackSpeed(nextPlaybackSpeed(playback.playbackSpeed))
                        },
                        onLongClick = { showPlaybackSpeedSheet = true },
                        testTag = "np_speed_pill",
                        modifier = Modifier.weight(1f),
                    )

                    val offlineLabel = when {
                        trackDownloadProgress != null -> "${(trackDownloadProgress * 100f).roundToInt().coerceIn(1, 99)}%"
                        isDownloaded -> "Saved"
                        else -> "Offline"
                    }
                    UtilityPillChip(
                        icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        label = offlineLabel,
                        active = isDownloaded || trackDownloadProgress != null,
                        enabled = offlineDownloadsEnabled,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleDownload(track)
                        },
                        testTag = "np_offline_pill",
                        modifier = Modifier.weight(1f),
                    )

                    val sleepLabel = when {
                        sleepTimerEndOfTrack -> "End"
                        sleepTimerRemainingMs != null -> formatSleepTimerCountdown(sleepTimerRemainingMs)
                        else -> "Sleep"
                    }
                    UtilityPillChip(
                        icon = Icons.Rounded.Timer,
                        label = sleepLabel,
                        active = sleepTimerActive,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            showSleepTimerSheet = true
                        },
                        testTag = "np_sleep_timer_pill",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                onDismiss = { showSleepTimerSheet = false },
                onSelectMinutes = { mins ->
                    onSetSleepTimerMinutes(mins)
                    showSleepTimerSheet = false
                },
                onSelectEndOfTrack = {
                    onSetSleepTimerEndOfTrack()
                    showSleepTimerSheet = false
                },
                onTurnOff = {
                    onCancelSleepTimer()
                    showSleepTimerSheet = false
                },
            )
        }

        if (showPlaybackSpeedSheet) {
            PlaybackSpeedSheet(
                currentSpeed = playback.playbackSpeed,
                onDismiss = { showPlaybackSpeedSheet = false },
                onSelectSpeed = { speed ->
                    onSelectPlaybackSpeed(speed)
                    showPlaybackSpeedSheet = false
                },
            )
        }
    }
}

@Composable
private fun InlineSyncedLyricsPreview(
    lyricsDoc: LyricsDocument?,
    positionMs: Long,
    onClick: () -> Unit,
) {
    val lines = lyricsDoc?.lines.orEmpty()
    if (lines.isNotEmpty()) {
        val activeIndex = remember(lyricsDoc, positionMs) {
            if (!lyricsDoc!!.isSynced) 0
            else {
                var idx = -1
                for (i in lines.indices) {
                    if (positionMs >= lines[i].startMs - 120L) idx = i else break
                }
                idx.coerceAtLeast(0)
            }
        }
        val prevText = lines.getOrNull(activeIndex - 1)?.text?.ifBlank { " " } ?: " "
        val currText = lines.getOrNull(activeIndex)?.text?.ifBlank { "♪" } ?: "♪"
        val nextText = lines.getOrNull(activeIndex + 1)?.text?.ifBlank { " " } ?: " "

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .testTag("np_lyrics_button")
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = prevText,
                style = AurisType.EditorialBody.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = Color.White.copy(alpha = 0.30f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = currText,
                style = AurisType.TrackTitle.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = nextText,
                style = AurisType.EditorialBody.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = Color.White.copy(alpha = 0.30f),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(CircleShape)
                .background(AurisColors.SurfaceCardToken, CircleShape)
                .border(1.dp, AurisColors.BorderSubtle, CircleShape)
                .testTag("np_lyrics_button")
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = AurisColors.AlyaAccentSolid,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Tap for lyrics",
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.78f),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UtilityPillChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = AurisMotion.alyaSpring(),
        label = "np_util_pill_scale",
    )
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(AurisColors.SurfaceCardToken, shape)
            .border(
                width = 1.dp,
                color = if (active) AurisColors.AlyaSakura.copy(alpha = 0.55f) else AurisColors.BorderSubtle,
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                !enabled -> Color.White.copy(alpha = 0.30f)
                active -> AurisColors.AlyaSakura
                else -> Color.White.copy(alpha = 0.78f)
            },
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = AurisType.MicroCaps.copy(
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = when {
                    !enabled -> Color.White.copy(alpha = 0.30f)
                    active -> AurisColors.AlyaSakura
                    else -> Color.White.copy(alpha = 0.84f)
                },
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TransportIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun AlyaGradientScrubber(
    trackId: String,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val latestDuration = rememberUpdatedState(durationMs)
    val latestOnSeek = rememberUpdatedState(onSeek)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayFraction = (if (isDragging) dragFraction else liveFraction).coerceIn(0f, 1f)
    val shownPosMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        positionMs
    }
    val remainingMs = if (durationMs > 0L) (durationMs - shownPosMs).coerceAtLeast(0L) else 0L

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag("np_seek_bar")
                .pointerInput(trackId) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (offset.x / w).coerceIn(0f, 1f)
                        val dur = latestDuration.value
                        if (dur > 0L) {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            latestOnSeek.value((frac * dur).toLong())
                        }
                    }
                }
                .pointerInput(trackId) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            dragFraction = (offset.x / w).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            dragFraction = (change.position.x / w).coerceIn(0f, 1f)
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
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
            ) {
                val trackHeight = 4.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Unplayed track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(0f, cy - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner,
                )

                // Played track in Alya lavender -> sakura gradient
                val activeW = (size.width * displayFraction).coerceIn(0f, size.width)
                if (activeW > 0.5f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFC4B5FD), Color(0xFFF9A8D4)),
                            startX = 0f,
                            endX = activeW.coerceAtLeast(1f),
                        ),
                        topLeft = Offset(0f, cy - trackHeight / 2f),
                        size = Size(activeW, trackHeight),
                        cornerRadius = corner,
                    )
                }

                // Glowing circular #F9A8D4 thumb
                val thumbX = activeW.coerceIn(6.dp.toPx(), (size.width - 6.dp.toPx()).coerceAtLeast(6.dp.toPx()))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x70F9A8D4),
                            Color.Transparent,
                        ),
                        center = Offset(thumbX, cy),
                        radius = 12.dp.toPx(),
                    ),
                    radius = 12.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = AurisColors.AlyaSakura,
                    radius = if (isDragging) 7.5.dp.toPx() else 6.dp.toPx(),
                    center = Offset(thumbX, cy),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTimeMs(shownPosMs),
                style = AurisType.MonoData.copy(
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.52f),
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = "-${formatTimeMs(remainingMs)}",
                style = AurisType.MonoData.copy(
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.52f),
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

private fun formatSleepTimerCountdown(ms: Long): String {
    val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        "$hours:${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    } else {
        "$mins:${secs.toString().padStart(2, '0')}"
    }
}

private fun nextPlaybackSpeed(current: Float): Float {
    val steps = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val idx = steps.indexOfFirst { abs(it - current) < 0.03f }
    return if (idx >= 0) steps[(idx + 1) % steps.size] else 1.0f
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerSheet(
    sleepTimerRemainingMs: Long?,
    sleepTimerEndOfTrack: Boolean,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onTurnOff: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val active = sleepTimerEndOfTrack || sleepTimerRemainingMs != null
    val presets = listOf(15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AurisColors.OpaqueSheet,
        contentColor = AurisColors.Ink,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(AurisColors.HairlineStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SLEEP TIMER",
                        style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = AurisColors.Accent),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            sleepTimerEndOfTrack && sleepTimerRemainingMs != null ->
                                "Pauses after track (${formatSleepTimerCountdown(sleepTimerRemainingMs)})"
                            sleepTimerEndOfTrack -> "Pauses at end of current track"
                            sleepTimerRemainingMs != null ->
                                "Pauses playback in ${formatSleepTimerCountdown(sleepTimerRemainingMs)}"
                            else -> "Fade out and pause automatically"
                        },
                        style = AurisType.SectionEditorial.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("sleep_timer_close_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sleep timer",
                        tint = AurisColors.Ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            HorizontalDivider(color = AurisColors.Hairline)

            presets.forEach { mins ->
                SleepTimerOptionRow(
                    title = "$mins min",
                    subtitle = "Fade out in the final 3 seconds",
                    icon = Icons.Rounded.Timer,
                    selected = false,
                    onClick = { onSelectMinutes(mins) },
                    testTag = "sleep_timer_${mins}m",
                )
            }

            SleepTimerOptionRow(
                title = "End of Current Track",
                subtitle = "Stop cleanly when this song finishes",
                icon = Icons.Rounded.MusicNote,
                selected = sleepTimerEndOfTrack,
                onClick = onSelectEndOfTrack,
                testTag = "sleep_timer_end_of_track",
            )

            SleepTimerOptionRow(
                title = "Off",
                subtitle = if (active) "Cancel active sleep timer" else "Timer is currently off",
                icon = Icons.Rounded.Close,
                selected = !active,
                accentTint = active,
                onClick = onTurnOff,
                testTag = "sleep_timer_off",
            )

            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SleepTimerOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accentTint: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val highlight = selected || accentTint
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .softSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = selected,
                accentBorder = selected,
            )
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) AurisColors.Accent else AurisColors.InkSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(
                    fontSize = 15.sp,
                    fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (highlight) AurisColors.Accent else AurisColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(
                    fontSize = 12.sp,
                    color = AurisColors.InkSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Active",
                tint = AurisColors.Accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun formatSpeedLabel(speed: Float): String {
    return when {
        abs(speed - 0.75f) < 0.02f -> "0.75"
        abs(speed - 0.9f) < 0.02f -> "0.9"
        abs(speed - 1.0f) < 0.02f -> "1.0"
        abs(speed - 1.1f) < 0.02f -> "1.1"
        abs(speed - 1.25f) < 0.02f -> "1.25"
        abs(speed - 1.5f) < 0.02f -> "1.5"
        else -> "%.2f".format(speed).trimEnd('0').trimEnd('.')
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onDismiss: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = listOf(
        0.75f to "Slower · Relaxed tempo",
        1.0f to "Normal · Original studio speed",
        1.25f to "Fast · Energetic tempo",
        1.5f to "Rapid · 1.5x speed",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AurisColors.OpaqueSheet,
        contentColor = AurisColors.Ink,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(AurisColors.HairlineStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PLAYBACK SPEED",
                        style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = AurisColors.Accent),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Current: ${formatSpeedLabel(currentSpeed)}x",
                        style = AurisType.SectionEditorial.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("playback_speed_close_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close playback speed",
                        tint = AurisColors.Ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            HorizontalDivider(color = AurisColors.Hairline)

            presets.forEach { (speed, desc) ->
                val selected = abs(currentSpeed - speed) < 0.02f
                SleepTimerOptionRow(
                    title = "${formatSpeedLabel(speed)}x",
                    subtitle = desc,
                    icon = Icons.Rounded.Speed,
                    selected = selected,
                    onClick = { onSelectSpeed(speed) },
                    testTag = "playback_speed_${formatSpeedLabel(speed)}",
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueOverlay(
    playback: PlaybackState,
    onClose: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = AurisColors.OpaqueSheet,
        contentColor = AurisColors.Ink,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(AurisColors.HairlineStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UP NEXT",
                        style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${playback.queue.size} songs in queue",
                        style = AurisType.SectionEditorial.copy(fontSize = 18.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (playback.queue.isNotEmpty()) {
                        GlassPillButton(text = "Clear", onClick = onClear)
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                            .testTag("queue_close_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close queue",
                            tint = AurisColors.Ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = AurisColors.Hairline)

            if (playback.queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Your queue is empty.",
                        style = AurisType.EditorialBody,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                        val isCurrent = idx == playback.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .softSurface(
                                    shape = RoundedCornerShape(16.dp),
                                    elevated = isCurrent,
                                    accentBorder = isCurrent,
                                )
                                .clickable { onSelectIndex(idx) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .clickable { onMove(idx, idx - 1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move up",
                                        tint = AurisColors.InkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (idx < playback.queue.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .clickable { onMove(idx, idx + 1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move down",
                                        tint = AurisColors.InkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemove(idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove from queue",
                                    tint = AurisColors.InkTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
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
    isDownloaded: Boolean = false,
    downloadProgress: Float? = null,
    offlineDownloadsEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: (() -> Unit)? = null,
    onStartRadio: () -> Unit,
    onShareCard: () -> Unit,
    onGoToAlbum: ((String, String) -> Unit)? = null,
    onGoToArtist: ((String, String) -> Unit)? = null,
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val sheetShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .clip(sheetShape)
                .background(AurisColors.OpaqueSheet, sheetShape)
                .border(1.dp, AurisColors.BorderSubtle, sheetShape)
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
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = AurisColors.Hairline)

            MenuActionRow(Icons.Rounded.QueuePlayNext, "Play next") { onPlayNext(); onDismiss() }
            MenuActionRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") { onAddToQueue(); onDismiss() }
            MenuActionRow(
                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isLiked) "Remove from Favourites" else "Add to Favourites",
            ) { onToggleLike(); onDismiss() }
            MenuActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") { onAddToPlaylist() }
            if (offlineDownloadsEnabled && onToggleDownload != null) {
                val dlLabel = when {
                    downloadProgress != null ->
                        "Downloading ${(downloadProgress * 100f).roundToInt().coerceIn(1, 99)}%"
                    isDownloaded -> "Downloaded"
                    else -> "Download"
                }
                MenuActionRow(
                    icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    label = dlLabel,
                    tint = if (isDownloaded || downloadProgress != null) AurisColors.Accent else AurisColors.Ink,
                ) { onToggleDownload(); onDismiss() }
            }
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
private fun MenuActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = AurisColors.Ink,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = AurisType.TrackTitle.copy(color = tint),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val sheetShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(16.dp)
                .navigationBarsPadding()
                .clip(sheetShape)
                .background(AurisColors.OpaqueSheet, sheetShape)
                .border(1.dp, AurisColors.BorderSubtle, sheetShape)
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Add to playlist",
                style = AurisType.SectionEditorial,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.title,
                style = AurisType.TrackSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            HorizontalDivider(color = AurisColors.Hairline)

            if (playlists.isEmpty()) {
                Text(
                    text = "No playlists yet — create one below.",
                    style = AurisType.EditorialBody,
                )
            } else {
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onPickPlaylist(pl.id)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pl.title,
                            style = AurisType.TrackTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = pl.subtitle,
                            style = AurisType.TrackSubtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            GlassPillButton(
                text = "New Playlist: \"${track.artistText.take(18)}\"",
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
