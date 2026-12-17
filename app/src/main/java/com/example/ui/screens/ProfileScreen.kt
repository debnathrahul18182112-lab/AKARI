package com.example.ui.screens

import android.app.Activity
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.AurisSettings
import com.example.model.ArtistStat
import com.example.model.ListeningStats
import com.example.model.Track
import com.example.ui.account.GoogleAccountSyncHelper
import com.example.ui.account.GoogleSignInOutcome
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
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    settings: AurisSettings,
    stats: ListeningStats,
    currentTrackId: String?,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMore: (Track) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenTheme: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    hasMiniPlayer: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    var isSigningIn by remember { mutableStateOf(false) }
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = (if (hasMiniPlayer) 168.dp else 104.dp) + navBottomPadding

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isSigningIn = false
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = GoogleAccountSyncHelper.extractPickedAccountEmail(result.data)
            if (!pickedEmail.isNullOrBlank()) {
                val derivedName = GoogleAccountSyncHelper.deriveDisplayNameFromEmail(pickedEmail)
                onUpdateSettings {
                    it.copy(
                        googleEmail = pickedEmail,
                        googleDisplayName = derivedName,
                        googlePhotoUrl = "",
                    )
                }
                Toast.makeText(context, "Signed in as $pickedEmail", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val isSignedIn = settings.googleEmail.isNotBlank()
    val displayName = settings.googleDisplayName.ifBlank {
        if (isSignedIn) GoogleAccountSyncHelper.deriveDisplayNameFromEmail(settings.googleEmail)
        else "Alya Beat Listener"
    }
    val initialChar = (displayName.firstOrNull() ?: settings.googleEmail.firstOrNull() ?: 'A').uppercaseChar()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
    ) {
        // Clean Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Profile",
                style = AurisType.WordmarkScript.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AurisColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val settingsInteraction = remember { MutableInteractionSource() }
            val settingsPressed by settingsInteraction.collectIsPressedAsState()
            val settingsScale by animateFloatAsState(
                targetValue = if (settingsPressed) 0.90f else 1f,
                animationSpec = AurisMotion.alyaSpring(),
                label = "profile_settings_scale",
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = settingsScale
                        scaleY = settingsScale
                    }
                    .clip(CircleShape)
                    .testTag("top_settings_button")
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        onClick = onOpenSettings,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = AurisColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("profile_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Unified Google Account Header Card
            item(key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(AurisColors.SurfaceElevated, CircleShape)
                                .border(1.dp, AurisColors.HairlineStrong, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initialChar.toString(),
                                style = AurisType.SectionEditorial.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AurisColors.Accent,
                                ),
                            )
                            if (isSignedIn && settings.googlePhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = settings.googlePhotoUrl,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = AurisType.SectionEditorial.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isSignedIn) settings.googleEmail else "Sign in to sync your profile",
                                style = AurisType.TrackSubtitle.copy(
                                    fontSize = 13.sp,
                                    color = AurisColors.InkSecondary,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (!isSignedIn && GoogleAccountSyncHelper.isGoogleSignInEnabled()) {
                        GlassPillButton(
                            text = if (isSigningIn) "Signing in…" else "Sign in with Google",
                            leadingIcon = Icons.AutoMirrored.Rounded.Login,
                            filled = true,
                            onClick = {
                                if (isSigningIn) return@GlassPillButton
                                isSigningIn = true
                                scope.launch {
                                    when (val outcome = GoogleAccountSyncHelper.signInWithCredentialManager(context)) {
                                        is GoogleSignInOutcome.Success -> {
                                            onUpdateSettings {
                                                it.copy(
                                                    googleEmail = outcome.email,
                                                    googleDisplayName = outcome.displayName,
                                                    googlePhotoUrl = outcome.photoUrl,
                                                )
                                            }
                                            isSigningIn = false
                                            Toast.makeText(context, "Signed in as ${outcome.email}", Toast.LENGTH_SHORT).show()
                                        }
                                        GoogleSignInOutcome.Cancelled -> {
                                            isSigningIn = false
                                        }
                                        is GoogleSignInOutcome.FallbackRequired -> {
                                            runCatching {
                                                accountPickerLauncher.launch(
                                                    GoogleAccountSyncHelper.createNativeAccountPickerIntent(),
                                                )
                                            }.onFailure {
                                                isSigningIn = false
                                            }
                                        }
                                    }
                                }
                            },
                            testTag = "profile_google_signin_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (isSignedIn) {
                        GlassPillButton(
                            text = if (isSigningIn) "Signing out…" else "Sign Out",
                            leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                            filled = false,
                            onClick = {
                                if (isSigningIn) return@GlassPillButton
                                isSigningIn = true
                                scope.launch {
                                    GoogleAccountSyncHelper.clearCredentialState(context)
                                    onUpdateSettings {
                                        it.copy(
                                            googleEmail = "",
                                            googleDisplayName = "",
                                            googlePhotoUrl = "",
                                        )
                                    }
                                    isSigningIn = false
                                    Toast.makeText(context, "Signed out of Google Account", Toast.LENGTH_SHORT).show()
                                }
                            },
                            testTag = "profile_google_signout_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Compact Horizontal Stats Strip (Plays | Hours | Active Days)
            item(key = "stats_strip") {
                CompactListeningStatsStrip(stats = stats)
            }

            // Circular Top Artists Row
            if (stats.topArtists.isNotEmpty()) {
                item(key = "artist_deck") {
                    Column {
                        EditorialSectionHeader(title = "Top Artists", strapline = "YOUR ROTATION")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(stats.topArtists, key = { it.name }) { artist ->
                                CircularArtistChip(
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

            // Clean Top Tracks List
            if (stats.topTracks.isNotEmpty()) {
                item(key = "top_songs_header") {
                    EditorialSectionHeader(title = "Top Tracks", strapline = "MOST PLAYED")
                }
                items(stats.topTracks.take(10), key = { it.track.id }) { item ->
                    TrackListRow(
                        track = item.track,
                        indexLabel = "%02d".format(item.playCount),
                        isPlaying = item.track.id == currentTrackId,
                        openStyle = true,
                        onClick = { onPlayTrack(item.track, stats.topTracks.map { it.track }) },
                        onMoreClick = { onTrackMore(item.track) },
                    )
                }
            } else {
                item(key = "empty_tracks_note") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
                            .padding(20.dp),
                    ) {
                        Text(
                            text = "No listening activity yet",
                            style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Play songs to build your Top Artists and Top Tracks.",
                            style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactListeningStatsStrip(
    stats: ListeningStats,
    modifier: Modifier = Modifier,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    val hours = stats.totalMs / 3_600_000.0
    val hourText = if (hours >= 10) "%.0f".format(hours) else "%.1f".format(hours)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompactStatColumn(label = "Plays", value = "${stats.totalPlays}", modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(38.dp)
                .background(AurisColors.Hairline),
        )
        CompactStatColumn(label = "Hours", value = hourText, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(38.dp)
                .background(AurisColors.Hairline),
        )
        CompactStatColumn(label = "Active Days", value = "${stats.streakDays}", modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = AurisType.SectionEditorial.copy(
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = AurisType.TrackSubtitle.copy(
                fontSize = 12.sp,
                color = AurisColors.InkSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CircularArtistChip(
    stat: ArtistStat,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(84.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AurisArtwork(
            url = stat.artworkUrl,
            contentDescription = stat.name,
            seed = stat.name,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(1.dp, AurisColors.Hairline, CircleShape),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stat.name,
            style = AurisType.TrackTitle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "${stat.playCount} plays",
            style = AurisType.TrackSubtitle.copy(fontSize = 12.sp, color = AurisColors.InkSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Interactive Metallic Alya Beat Card overlay (Black Anodized / Brushed Silver)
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
        "AB · $year · $code"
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
                    text = if (featuredTrack != null) "SONG EDITION CARD" else "ALYA BEAT MEMBER CARD",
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
                                text = "Alya Beat",
                                style = AurisType.WordmarkScript.copy(fontSize = 26.sp, color = inkColor),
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
    canvas.drawText("Alya Beat", 76f, 130f, brandPaint)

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
            put(MediaStore.Images.Media.DISPLAY_NAME, "AlyaBeat_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AlyaBeat")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            Toast.makeText(context, "Saved to Pictures/AlyaBeat", Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(context, "Could not save image", Toast.LENGTH_SHORT).show()
    }
}

private fun shareCardBitmap(context: Context, bmp: Bitmap) {
    runCatching {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "alya_beat_card.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Alya Beat Card"))
    }.onFailure {
        Toast.makeText(context, "Unable to share card", Toast.LENGTH_SHORT).show()
    }
}
