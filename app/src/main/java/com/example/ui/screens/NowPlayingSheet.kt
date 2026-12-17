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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import coil.compose.AsyncImage
import com.example.lyrics.LyricsDocument
import com.example.model.ArtworkTreatment
import com.example.model.PlaybackState
import com.example.model.PlaylistSummary
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassPillButton
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import com.example.ui.theme.AurisWallpaperPreset
import com.example.ui.theme.LocalHapticsEnabled
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    @Suppress("UNUSED_PARAMETER") visualizerLevelsFlow: StateFlow<FloatArray>,
    isLiked: Boolean,
    treatment: ArtworkTreatment,
    @Suppress("UNUSED_PARAMETER") lyricsAvailable: Boolean,
    @Suppress("UNUSED_PARAMETER") lyricsDoc: LyricsDocument? = null,
    wallpaperPresetId: String = "none",
    wallpaperPath: String = "",
    wallpaperDim: Float = 0.58f,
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
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit = {},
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
    var menuExpanded by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showPlaybackSpeedSheet by remember { mutableStateOf(false) }
    val sleepTimerActive = sleepTimerEndOfTrack || sleepTimerRemainingMs != null
    val isDownloaded = track.id in downloadedIds
    val trackDownloadProgress = downloadProgress[track.id]
    val speedActive = abs(playback.playbackSpeed - 1.0f) > 0.01f

    val customWallpaperFile = remember(wallpaperPath) {
        if (wallpaperPath.isNotBlank()) File(wallpaperPath).takeIf { it.exists() } else null
    }
    val activePreset = AurisWallpaperPreset.byId(wallpaperPresetId)
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK

    val progressFraction = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
            .background(AurisColors.BackgroundBrush)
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
        // Optional wallpaper backdrop with dark readability scrim
        if (customWallpaperFile != null) {
            AsyncImage(
                model = customWallpaperFile,
                contentDescription = "Now playing wallpaper backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = wallpaperDim.coerceIn(0.42f, 0.88f))),
            )
        } else if (activePreset != AurisWallpaperPreset.NONE) {
            WallpaperBackdropLayer(presetId = activePreset.id)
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
            // 1. Top Bar: Collapse Down-Chevron (v), Centered "Playing Now", Overflow Menu (⋮)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .testTag("np_close_button")
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse now playing",
                        tint = AurisColors.Ink,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text(
                    text = "Playing Now",
                    style = AurisType.TrackTitle.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurisColors.Ink,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )

                Box {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .testTag("np_more_button")
                            .clickable { menuExpanded = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More playback options",
                            tint = AurisColors.Ink,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = AurisColors.SurfaceElevated,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Equalizer",
                                    style = AurisType.TrackTitle.copy(fontSize = 14.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Equalizer,
                                    contentDescription = null,
                                    tint = AurisColors.Accent,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onClose()
                                onOpenEqualiser()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("np_eq_button"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Lyrics",
                                    style = AurisType.TrackTitle.copy(fontSize = 14.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = null,
                                    tint = AurisColors.Ink,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenLyrics()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Sleep Timer",
                                    style = AurisType.TrackTitle.copy(
                                        fontSize = 14.sp,
                                        color = if (sleepTimerActive) AurisColors.Accent else AurisColors.Ink,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = if (sleepTimerActive) AurisColors.Accent else AurisColors.Ink,
                                )
                            },
                            trailingIcon = if (sleepTimerActive) {
                                {
                                    Text(
                                        text = when {
                                            sleepTimerEndOfTrack -> "End"
                                            sleepTimerRemainingMs != null -> formatSleepTimerCountdown(sleepTimerRemainingMs)
                                            else -> ""
                                        },
                                        style = AurisType.MonoData.copy(
                                            fontSize = 12.sp,
                                            color = AurisColors.Accent,
                                        ),
                                    )
                                }
                            } else null,
                            onClick = {
                                menuExpanded = false
                                showSleepTimerSheet = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("np_sleep_timer_menu_item"),
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Playback Speed",
                                    style = AurisType.TrackTitle.copy(
                                        fontSize = 14.sp,
                                        color = if (speedActive) AurisColors.Accent else AurisColors.Ink,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = if (speedActive) AurisColors.Accent else AurisColors.Ink,
                                )
                            },
                            trailingIcon = if (speedActive) {
                                {
                                    Text(
                                        text = "${formatSpeedLabel(playback.playbackSpeed)}x",
                                        style = AurisType.MonoData.copy(
                                            fontSize = 12.sp,
                                            color = AurisColors.Accent,
                                        ),
                                    )
                                }
                            } else null,
                            onClick = {
                                menuExpanded = false
                                showPlaybackSpeedSheet = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("np_playback_speed_menu_item"),
                        )
                        if (offlineDownloadsEnabled) {
                            val downloadLabel = when {
                                trackDownloadProgress != null ->
                                    "Downloading ${(trackDownloadProgress * 100f).roundToInt().coerceIn(1, 99)}%"
                                isDownloaded -> "Downloaded"
                                else -> "Download"
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = downloadLabel,
                                        style = AurisType.TrackTitle.copy(
                                            fontSize = 14.sp,
                                            color = if (isDownloaded || trackDownloadProgress != null) AurisColors.Accent else AurisColors.Ink,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = if (isDownloaded || trackDownloadProgress != null) AurisColors.Accent else AurisColors.Ink,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDownload(track)
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("np_download_menu_item"),
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Track Info & Options",
                                    style = AurisType.TrackTitle.copy(fontSize = 14.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = AurisColors.InkSecondary,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenMore(track)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }

            // 2. Centered Circular Album Art (~230dp) with Thin Progress Ring & Arc-Head Dot
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                contentAlignment = Alignment.Center,
            ) {
                val outerRingSize = min(maxWidth * 0.76f, min(maxHeight * 0.88f, 256.dp))
                    .coerceAtLeast(188.dp)
                CircularArtWithProgressRing(
                    artworkUrl = track.artworkUrl,
                    title = track.title,
                    seed = track.id,
                    treatment = treatment,
                    progress = progressFraction,
                    outerSize = outerRingSize,
                    onClick = {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onCycleTreatment()
                    },
                )
            }

            // 3. Centered Metadata + Action Pill + Easy Lyrics Access
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = track.title,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = 22.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AurisColors.Ink,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = track.artistText,
                        style = AurisType.EditorialSub.copy(
                            fontSize = 15.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable(enabled = track.primaryArtist?.id != null) {
                                val artist = track.primaryArtist
                                if (artist?.id != null) {
                                    onClose()
                                    onOpenArtist(artist.id, artist.name)
                                }
                            },
                    )
                }

                // Centered Action Pill (28dp rounded capsule with vertical dividers and 3 x 48dp buttons)
                Row(
                    modifier = Modifier
                        .softSurface(
                            shape = RoundedCornerShape(28.dp),
                            elevated = isAmoled,
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    ActionPillButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add to playlist",
                        tint = AurisColors.Ink,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onAddToPlaylist()
                        },
                        testTag = "np_add_playlist_button",
                    )
                    VerticalDivider(
                        modifier = Modifier.height(22.dp),
                        thickness = 1.dp,
                        color = AurisColors.HairlineStrong,
                    )
                    ActionPillButton(
                        icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Remove from favourites" else "Favourite",
                        tint = if (isLiked) AurisColors.Accent else AurisColors.Ink,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleLike()
                        },
                        testTag = "np_like_button",
                    )
                    VerticalDivider(
                        modifier = Modifier.height(22.dp),
                        thickness = 1.dp,
                        color = AurisColors.HairlineStrong,
                    )
                    ActionPillButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = AurisColors.Ink,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onOpenQueue()
                        },
                        testTag = "np_queue_button",
                    )
                }

                // Unobtrusive 1-tap Lyrics chip + optional Sleep Timer countdown pill (48dp touch area)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag("np_lyrics_button")
                            .clickable(onClick = onOpenLyrics),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .softSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    elevated = isAmoled,
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = null,
                                tint = AurisColors.Accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Lyrics",
                                style = AurisType.TrackTitle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AurisColors.Ink,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (sleepTimerActive) {
                        val timerLabel = when {
                            sleepTimerEndOfTrack && sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L ->
                                "Timer • ${formatSleepTimerCountdown(sleepTimerRemainingMs)}"
                            sleepTimerEndOfTrack -> "Timer • End of Track"
                            sleepTimerRemainingMs != null ->
                                "Timer • ${formatSleepTimerCountdown(sleepTimerRemainingMs)}"
                            else -> "Timer"
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .testTag("np_sleep_timer_pill")
                                .clickable {
                                    if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    showSleepTimerSheet = true
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier
                                    .softSurface(
                                        shape = RoundedCornerShape(20.dp),
                                        elevated = isAmoled,
                                        accentBorder = true,
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = AurisColors.Accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = timerLabel,
                                    style = AurisType.TrackTitle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AurisColors.Ink,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Playback Error (if any) + Interactive Waveform Seek Bar + Transport Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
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

                InteractiveWaveformSeekBar(
                    trackId = track.id,
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeek = onSeek,
                )

                // Transport Controls Row: Shuffle, Previous, 64dp Play/Pause, Next, Repeat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportIconButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.shuffle) AurisColors.Accent else AurisColors.InkSecondary,
                        iconSize = 22.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleShuffle()
                        },
                        testTag = "np_shuffle_button",
                    )

                    TransportIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = AurisColors.Ink,
                        iconSize = 30.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onPrevious()
                        },
                        testTag = "np_prev_button",
                    )

                    // 64dp circular accent Play/Pause button
                    Box(
                        modifier = Modifier
                            .size(64.dp)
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
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.4.dp,
                                modifier = Modifier.size(26.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    TransportIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = AurisColors.Ink,
                        iconSize = 30.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onNext()
                        },
                        testTag = "np_next_button",
                    )

                    TransportIconButton(
                        icon = if (playback.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Repeat mode",
                        tint = if (playback.repeatMode != RepeatMode.OFF) AurisColors.Accent else AurisColors.InkSecondary,
                        iconSize = 22.dp,
                        onClick = {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onCycleRepeat()
                        },
                        testTag = "np_repeat_button",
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
private fun CircularArtWithProgressRing(
    artworkUrl: String?,
    title: String,
    seed: String,
    treatment: ArtworkTreatment,
    progress: Float,
    outerSize: Dp,
    onClick: () -> Unit,
) {
    val trackBg = Color.White.copy(alpha = 0.16f)
    val accent = AurisColors.Accent

    Box(
        modifier = Modifier
            .size(outerSize)
            .testTag("np_artwork_stage"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.dp.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Circular base track ring
            drawArc(
                color = trackBg,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active theme-accent progress arc
            val clamped = progress.coerceIn(0f, 1f)
            if (clamped > 0.001f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = clamped * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Small circular progress dot at the arc head
            val angleRad = Math.toRadians((-90f + clamped * 360f).toDouble())
            val arcRadius = arcSize.width / 2f
            val dotX = size.width / 2f + cos(angleRad).toFloat() * arcRadius
            val dotY = size.height / 2f + sin(angleRad).toFloat() * arcRadius
            drawCircle(
                color = accent.copy(alpha = 0.35f),
                radius = 7.dp.toPx(),
                center = Offset(dotX, dotY),
            )
            drawCircle(
                color = accent,
                radius = 4.5.dp.toPx(),
                center = Offset(dotX, dotY),
            )
            drawCircle(
                color = if (accent == Color.White) Color.Black else Color.White,
                radius = 1.8.dp.toPx(),
                center = Offset(dotX, dotY),
            )
        }

        val artSize = (outerSize - 26.dp).coerceAtLeast(164.dp)
        AurisArtwork(
            url = artworkUrl,
            contentDescription = title,
            treatment = treatment,
            seed = seed,
            modifier = Modifier
                .size(artSize)
                .clip(CircleShape)
                .border(1.dp, AurisColors.Hairline, CircleShape)
                .clickable(onClick = onClick),
        )
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp),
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
private fun InteractiveWaveformSeekBar(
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

    // Stable deterministic 56-bar waveform seeded from track.id.hashCode()
    val bars = remember(trackId) {
        val barCount = 56
        val rng = Random(trackId.hashCode().toLong())
        List(barCount) { idx ->
            val phase = idx.toDouble() / barCount.toDouble()
            val waveEnvelope = 0.55f + 0.30f * sin(phase * PI * 3.0).toFloat()
            val jitter = 0.25f + rng.nextFloat() * 0.75f
            (waveEnvelope * jitter).coerceIn(0.20f, 1f)
        }
    }

    val liveFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val shownPosMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        positionMs
    }

    val activeColor = AurisColors.Accent
    val inactiveColor = Color.White.copy(alpha = 0.35f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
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
                    .height(34.dp),
            ) {
                val count = bars.size
                val slotWidth = size.width / count.toFloat()
                val barWidth = (slotWidth * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                val centerY = size.height / 2f
                val maxHalfHeight = (size.height * 0.48f)

                for (i in 0 until count) {
                    val barCenterFraction = (i + 0.5f) / count.toFloat()
                    val isPlayed = barCenterFraction <= displayFraction
                    val halfH = (bars[i] * maxHalfHeight).coerceAtLeast(3.dp.toPx())
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f

                    drawRoundRect(
                        color = if (isPlayed) activeColor else inactiveColor,
                        topLeft = Offset(left, centerY - halfH),
                        size = Size(barWidth, halfH * 2f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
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
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AurisColors.Accent,
                ),
            )
            Text(
                text = if (durationMs > 0L) formatTimeMs(durationMs) else "0:00",
                style = AurisType.MonoData.copy(
                    fontSize = 12.sp,
                    color = AurisColors.InkSecondary,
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
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val active = sleepTimerEndOfTrack || sleepTimerRemainingMs != null
    val presets = listOf(15, 30, 45, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AurisColors.SurfaceElevated,
        contentColor = AurisColors.Ink,
        scrimColor = MaterialTheme.colorScheme.scrim,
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
                    isAmoled = isAmoled,
                    onClick = { onSelectMinutes(mins) },
                    testTag = "sleep_timer_${mins}m",
                )
            }

            SleepTimerOptionRow(
                title = "End of Current Track",
                subtitle = "Stop cleanly when this song finishes",
                icon = Icons.Rounded.MusicNote,
                selected = sleepTimerEndOfTrack,
                isAmoled = isAmoled,
                onClick = onSelectEndOfTrack,
                testTag = "sleep_timer_end_of_track",
            )

            SleepTimerOptionRow(
                title = "Turn Off",
                subtitle = if (active) "Cancel active sleep timer" else "Timer is currently off",
                icon = Icons.Rounded.Close,
                selected = false,
                isAmoled = isAmoled,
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
    isAmoled: Boolean,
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
                elevated = isAmoled || selected,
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
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    val presets = listOf(
        0.75f to "Slower · Relaxed tempo",
        0.9f to "Gentle · Slightly slower",
        1.0f to "Normal · Original studio speed",
        1.1f to "Brisk · Subtle pace lift",
        1.25f to "Fast · Energetic tempo",
        1.5f to "Rapid · 1.5x speed",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AurisColors.SurfaceElevated,
        contentColor = AurisColors.Ink,
        scrimColor = MaterialTheme.colorScheme.scrim,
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
                    isAmoled = isAmoled,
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
        containerColor = AurisColors.SurfaceElevated,
        contentColor = AurisColors.Ink,
        scrimColor = MaterialTheme.colorScheme.scrim,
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
