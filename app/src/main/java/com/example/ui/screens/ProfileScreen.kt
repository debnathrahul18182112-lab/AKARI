package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.model.ArtistStat
import com.example.model.ListeningStats
import com.example.model.Track
import com.example.ui.design.AurisArtwork
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.GlassSegments
import com.example.ui.design.LightCross
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ProfileScreen(
    listenerName: String,
    stats: ListeningStats,
    currentTrackId: String?,
    ytSignedIn: Boolean = false,
    ytSyncing: Boolean = false,
    ytSyncStatus: String? = null,
    onSignInYouTubeMusic: () -> Unit = {},
    onSyncYouTubeMusic: () -> Unit = {},
    onRenameListener: (String) -> Unit,
    onOpenMemberCard: () -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    onOpenTheme: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var editingName by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
    ) {
        // Clean Top Bar (Theme & Settings >= 48.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Profile",
                style = AurisType.WordmarkScript.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AurisColors.Ink,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("profile_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Member Card & Account Header
            item(key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listenerName,
                                style = AurisType.SectionEditorial.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Member Edition",
                                style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        GlassCircleButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Edit listener name",
                            onClick = { editingName = true },
                            size = 44.dp,
                            iconSize = 18.dp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassPillButton(
                        text = "Metal Member Card",
                        leadingIcon = Icons.Rounded.CreditCard,
                        filled = true,
                        onClick = onOpenMemberCard,
                        testTag = "profile_member_card_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    GlassPillButton(
                        text = when {
                            ytSyncing -> "Syncing YouTube Music…"
                            ytSignedIn -> "Sync YouTube Music Taste"
                            else -> "Connect YouTube Music"
                        },
                        leadingIcon = if (ytSignedIn) Icons.Rounded.Sync else Icons.AutoMirrored.Rounded.Login,
                        filled = false,
                        onClick = {
                            if (ytSignedIn) {
                                if (!ytSyncing) onSyncYouTubeMusic()
                            } else {
                                onSignInYouTubeMusic()
                            }
                        },
                        testTag = "profile_yt_sync_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!ytSyncStatus.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = ytSyncStatus,
                            style = AurisType.MonoData.copy(color = AurisColors.Accent),
                        )
                    }
                }
            }

            // Stats Grid
            item(key = "stats_band") {
                ListeningStatsGridCard(stats = stats)
            }

            // Top Artists
            if (stats.topArtists.isNotEmpty()) {
                item(key = "artist_deck") {
                    Column {
                        EditorialSectionHeader(title = "Top Artists", strapline = "YOUR ROTATION")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(stats.topArtists, key = { it.name }) { artist ->
                                ArtistDeckCard(
                                    stat = artist,
                                    onClick = {
                                        if (artist.artistId != null) onOpenArtist(artist.artistId, artist.name)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Orbit Gauges
            item(key = "orbit_rings") {
                ListeningGaugesRow(stats = stats)
            }

            // 24-Hour Listening Clock + Weekday Rhythm
            item(key = "listening_clock") {
                ListeningClockCard(stats = stats)
            }

            // Top Songs
            if (stats.topTracks.isNotEmpty()) {
                item(key = "top_songs_header") {
                    EditorialSectionHeader(title = "Most Played", strapline = "TOP TRACKS")
                }
                items(stats.topTracks.take(8), key = { it.track.id }) { item ->
                    TrackListRow(
                        track = item.track,
                        indexLabel = "%02d".format(item.playCount),
                        isPlaying = item.track.id == currentTrackId,
                        onClick = { onPlayTrack(item.track, stats.topTracks.map { it.track }) },
                        onMoreClick = { onTrackMore(item.track) },
                    )
                }
            }
        }
    }

    if (editingName) {
        CardholderNameDialog(
            initialName = listenerName,
            onDismiss = { editingName = false },
            onSave = { name ->
                onRenameListener(name)
                editingName = false
            },
        )
    }
}

@Composable
fun CardholderNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AurisColors.SurfaceElevated,
        tonalElevation = 0.dp,
        titleContentColor = AurisColors.Ink,
        textContentColor = AurisColors.InkSecondary,
        title = {
            Text(
                text = "Cardholder Name",
                style = AurisType.SectionEditorial.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                label = { Text("Display name", style = AurisType.TrackSubtitle.copy(fontSize = 12.sp)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AurisColors.Accent,
                    unfocusedBorderColor = AurisColors.HairlineStrong,
                    focusedTextColor = AurisColors.Ink,
                    unfocusedTextColor = AurisColors.Ink,
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (draft.isNotBlank()) onSave(draft.trim()) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("SAVE", style = AurisType.CapsuleCaps.copy(color = AurisColors.Accent))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("CANCEL", style = AurisType.CapsuleCaps.copy(color = AurisColors.InkSecondary))
            }
        },
    )
}

@Composable
fun ListeningStatsGridCard(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val hours = stats.totalMs / 3_600_000.0
    val hourText = if (hours >= 10) "%.0f".format(hours) else "%.1f".format(hours)
    val peakLabel = "%02d:00".format(stats.peakHour)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell("PLAYS", "${stats.totalPlays}", Modifier.weight(1f))
            Box(Modifier.width(0.75.dp).height(86.dp).background(AurisColors.Hairline))
            StatCell("HOURS", hourText, Modifier.weight(1f))
        }
        HorizontalDivider(color = AurisColors.Hairline)
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell("ACTIVE DAYS", "${stats.streakDays}", Modifier.weight(1f))
            Box(Modifier.width(0.75.dp).height(86.dp).background(AurisColors.Hairline))
            StatCell("PEAK HOUR", peakLabel, Modifier.weight(1f))
        }
    }
}

@Composable
fun ListeningGaugesRow(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val variety = if (stats.totalPlays > 0) {
        (stats.uniqueTracks.toFloat() / stats.totalPlays.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val localRatio = stats.localShare.coerceIn(0f, 1f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OrbitRingGauge(
            label = "VARIETY",
            valueText = "${(variety * 100).toInt()}%",
            progress = variety,
            modifier = Modifier.weight(1f),
        )
        OrbitRingGauge(
            label = "LOCAL AUDIO",
            valueText = "${(localRatio * 100).toInt()}%",
            progress = localRatio,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun ListeningClockCard(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "24-HOUR LISTENING CLOCK",
            style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
        )
        Spacer(Modifier.height(14.dp))
        ListeningClockDial(
            hourly = stats.hourlyDistribution,
            modifier = Modifier.size(180.dp),
        )
        Spacer(Modifier.height(18.dp))
        WeekdayBars(
            weekdays = stats.weekdayDistribution,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 18.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = label,
            style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = AurisType.SectionEditorial.copy(
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistDeckCard(stat: ArtistStat, onClick: () -> Unit) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    Column(
        modifier = Modifier
            .width(156.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        AurisArtwork(
            url = stat.artworkUrl,
            contentDescription = stat.name,
            seed = stat.name,
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stat.name,
            style = AurisType.TrackTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${stat.playCount} plays",
            style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OrbitRingGauge(
    label: String,
    valueText: String,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, AurisMotion.snappy(), label = "orbit")

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (pressed) Modifier.background(AurisColors.Accent, RoundedCornerShape(16.dp))
                else Modifier.softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled),
            )
            .clickable(interactionSource = interaction, indication = null) {}
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        val onAccent = MaterialTheme.colorScheme.onPrimary
        val fg = if (pressed) onAccent else AurisColors.Accent
        val textFg = if (pressed) onAccent else AurisColors.Ink
        val subFg = if (pressed) onAccent.copy(alpha = 0.78f) else AurisColors.InkSecondary
        val bgTrack = if (pressed) onAccent.copy(alpha = 0.22f) else AurisColors.Hairline

        Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 5.dp.toPx()
                drawArc(
                    color = bgTrack,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = fg,
                    startAngle = -90f,
                    sweepAngle = (progress.coerceIn(0.04f, 1f)) * 360f,
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueText,
                    style = AurisType.SectionEditorial.copy(fontSize = 20.sp, color = textFg),
                )
                Text(
                    text = label,
                    style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = subFg),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ListeningClockDial(hourly: List<Int>, modifier: Modifier = Modifier) {
    val maxVal = (hourly.maxOrNull() ?: 1).coerceAtLeast(1)
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val innerR = size.minDimension * 0.24f
        val maxOuterR = size.minDimension * 0.46f

        drawCircle(
            color = AurisColors.Hairline,
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(1f),
        )
        drawCircle(
            color = AurisColors.Hairline,
            radius = maxOuterR,
            center = Offset(cx, cy),
            style = Stroke(1f),
        )

        for (h in 0 until 24) {
            val angle = -PI / 2.0 + (h / 24.0) * 2.0 * PI
            val frac = (hourly.getOrElse(h) { 0 }.toFloat() / maxVal).coerceIn(0f, 1f)
            val endR = innerR + (maxOuterR - innerR) * (0.14f + frac * 0.86f)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = if (frac > 0.6f) AurisColors.Accent else AurisColors.Ink.copy(alpha = 0.25f + frac * 0.6f),
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * endR, cy + sinA * endR),
                strokeWidth = if (frac > 0.6f) 4f else 2.2f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun WeekdayBars(weekdays: List<Int>, modifier: Modifier = Modifier) {
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    val maxVal = (weekdays.maxOrNull() ?: 1).coerceAtLeast(1)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        labels.forEachIndexed { idx, day ->
            val count = weekdays.getOrElse(idx) { 0 }
            val h = 10.dp + (42.dp * (count.toFloat() / maxVal))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(h)
                        .clip(CircleShape)
                        .background(if (count > 0) AurisColors.Accent else AurisColors.InkDim),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = day,
                    style = AurisType.MicroCaps.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
                )
            }
        }
    }
}

/**
 * Interactive Metallic AKARI Member Card overlay (Black Anodized / Brushed Silver)
 * with drag-tilt specular highlight and real PNG export + Android Share.
 */
@Composable
fun MemberCardOverlay(
    listenerName: String,
    stats: ListeningStats,
    silverFinish: Boolean,
    featuredTrack: Track? = null,
    onToggleFinish: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val memberNumber = remember(stats.totalPlays, listenerName) {
        val code = (absHash(listenerName) % 9000) + 1000
        "AKR · $year · $code"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 500.dp)
                .align(Alignment.Center)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (featuredTrack != null) "SONG EDITION CARD" else "AKARI MEMBER CARD",
                    style = AurisType.MicroCaps,
                )
                GlassCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close card",
                    onClick = onClose,
                )
            }

            // Interactive Metallic Member Card
            val bgColors = if (silverFinish) {
                listOf(Color(0xFFE6E6E8), Color(0xFFBFC1C6), Color(0xFFECEEEF), Color(0xFFA7A9AF))
            } else {
                listOf(AurisColors.SurfaceElevated, AurisColors.Void, AurisColors.SurfaceElevated, AurisColors.Void)
            }
            val inkColor = if (silverFinish) Color(0xFF121214) else Color(0xFFF4F4F6)
            val subInk = if (silverFinish) Color(0x99121214) else Color(0x99FFFFFF)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.586f)
                    .graphicsLayer {
                        rotationY = tiltX * 14f
                        rotationX = -tiltY * 10f
                        cameraDistance = 14f * density
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { tiltX = 0f; tiltY = 0f },
                            onDragCancel = { tiltX = 0f; tiltY = 0f },
                            onDrag = { _, drag ->
                                tiltX = (tiltX + drag.x / 220f).coerceIn(-1f, 1f)
                                tiltY = (tiltY + drag.y / 220f).coerceIn(-1f, 1f)
                            },
                        )
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = bgColors,
                            start = Offset(tiltX * 300f, 0f),
                            end = Offset(900f + tiltX * 300f, 600f),
                        ),
                    )
                    .border(
                        1.dp,
                        if (silverFinish) Color(0x88FFFFFF) else Color(0x44FFFFFF),
                        RoundedCornerShape(16.dp),
                    )
                    .padding(22.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = inkColor.copy(alpha = 0.03f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f,
                        )
                        y += 4f
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LightCross(size = 20.dp, tint = inkColor, glow = false)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "AKARI",
                                style = AurisType.WordmarkScript.copy(fontSize = 28.sp, color = inkColor),
                            )
                        }
                        Text(
                            text = if (silverFinish) "SILVER" else "OBSIDIAN",
                            style = AurisType.MicroCaps.copy(color = subInk),
                        )
                    }

                    if (featuredTrack != null) {
                        Column {
                            Text(
                                text = featuredTrack.title,
                                style = AurisType.SectionEditorial.copy(fontSize = 22.sp, color = inkColor),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = featuredTrack.artistText.uppercase(),
                                style = AurisType.MicroCaps.copy(color = subInk),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        val hours = "%.1f HRS".format(stats.totalMs / 3_600_000.0)
                        Column {
                            Text(
                                text = listenerName.uppercase(),
                                style = AurisType.CapsuleCaps.copy(fontSize = 15.sp, letterSpacing = 2.4.sp, color = inkColor),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${stats.totalPlays} PLAYS · $hours · ${stats.topArtists.firstOrNull()?.name?.uppercase() ?: "SOUND FIRST"}",
                                style = AurisType.MicroCaps.copy(color = subInk),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = memberNumber, style = AurisType.MonoData.copy(color = subInk))
                        Text(text = "EDITION ${BuildConfig.VERSION_NAME}", style = AurisType.MonoData.copy(color = subInk))
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassSegments(
                    options = listOf("Black Anodized", "Brushed Silver"),
                    selectedIndex = if (silverFinish) 1 else 0,
                    onSelect = { onToggleFinish(it == 1) },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassPillButton(
                        text = "Save PNG",
                        leadingIcon = Icons.Rounded.Download,
                        onClick = {
                            val bmp = renderChargeCardBitmap(
                                title = featuredTrack?.title ?: listenerName.uppercase(),
                                subtitle = featuredTrack?.artistText
                                    ?: "${stats.totalPlays} PLAYS · ${"%.1f".format(stats.totalMs / 3_600_000.0)} HOURS",
                                serial = memberNumber,
                                silver = silverFinish,
                            )
                            saveCardToPictures(context, bmp)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        text = "Share",
                        leadingIcon = Icons.Rounded.Share,
                        filled = true,
                        onClick = {
                            val bmp = renderChargeCardBitmap(
                                title = featuredTrack?.title ?: listenerName.uppercase(),
                                subtitle = featuredTrack?.artistText
                                    ?: "${stats.totalPlays} PLAYS · ${"%.1f".format(stats.totalMs / 3_600_000.0)} HOURS",
                                serial = memberNumber,
                                silver = silverFinish,
                            )
                            shareCardBitmap(context, bmp)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun absHash(s: String): Int = kotlin.math.abs(s.hashCode())

private fun renderChargeCardBitmap(
    title: String,
    subtitle: String,
    serial: String,
    silver: Boolean,
): Bitmap {
    val w = 1200
    val h = 756
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            if (silver) intArrayOf(0xFFE6E6E8.toInt(), 0xFFB8BAC0.toInt(), 0xFFECEEEF.toInt())
            else intArrayOf(0xFF1F1F22.toInt(), 0xFF070708.toInt(), 0xFF242428.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 54f, 54f, bgPaint)

    val ink = if (silver) 0xFF121214.toInt() else 0xFFF4F4F6.toInt()
    val sub = if (silver) 0x99121214.toInt() else 0x99FFFFFF.toInt()

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 72f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText("AKARI", 76f, 130f, brandPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textSize = 54f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText(title.take(28), 76f, 430f, titlePaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sub
        textSize = 30f
        typeface = Typeface.MONOSPACE
    }
    canvas.drawText(subtitle.take(44), 76f, 492f, subPaint)
    canvas.drawText(serial, 76f, 670f, subPaint)
    canvas.drawText("EDITION ${BuildConfig.VERSION_NAME}", w - 340f, 670f, subPaint)
    return bmp
}

private fun saveCardToPictures(context: Context, bmp: Bitmap) {
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "AKARI_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AKARI")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            Toast.makeText(context, "Saved to Pictures/AKARI", Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(context, "Could not save image", Toast.LENGTH_SHORT).show()
    }
}

private fun shareCardBitmap(context: Context, bmp: Bitmap) {
    runCatching {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "akari_card.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share AKARI Card"))
    }.onFailure {
        Toast.makeText(context, "Unable to share card", Toast.LENGTH_SHORT).show()
    }
}
