package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.BuildConfig
import com.example.data.EqualiserStore
import com.example.sources.RemoteConfigPayload
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AurisSettings
import com.example.model.ArtworkTreatment
import com.example.model.EqProfile
import com.example.model.FolderSummary
import com.example.model.LyricsStyle
import com.example.remote.EclipseRemoteManager
import com.example.ui.design.AurisColophon
import com.example.ui.design.GlassPillButton
import com.example.ui.design.GlassSegments
import com.example.ui.design.NeonSlider
import com.example.ui.design.PillToggle
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisFontStyle
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun SettingsScreen(
    settings: AurisSettings,
    eqEnabled: Boolean,
    eqActiveProfile: EqProfile,
    remoteConfig: RemoteConfigPayload? = null,
    checkingUpdate: Boolean = false,
    updateStatusText: String? = null,
    ytSignedIn: Boolean = false,
    ytAccountEmail: String? = null,
    ytSyncing: Boolean = false,
    ytSyncStatus: String? = null,
    onSignInYouTubeMusic: () -> Unit = {},
    onSyncYouTubeMusic: () -> Unit = {},
    onSignOutYouTubeMusic: () -> Unit = {},
    onBack: () -> Unit,
    onOpenEqualiser: () -> Unit,
    onOpenMusicFolders: () -> Unit,
    onOpenSpotifyBridge: () -> Unit,
    onOpenLabs: () -> Unit = {},
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onToggleAutoMatchWallpaperTheme: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearches: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val eclipseRemoteConfig by EclipseRemoteManager.config.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("settings_list"),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "settings_header") {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "AKARI · PREFERENCES", style = AurisType.MicroCaps)
                Text(text = "Settings", style = AurisType.RoomScript)
            }
        }

        // YouTube Music Account & Full History/Taste Sync
        item(key = "yt_account_group") {
            YouTubeMusicAccountCard(
                signedIn = ytSignedIn,
                accountEmail = ytAccountEmail,
                syncing = ytSyncing,
                syncStatus = ytSyncStatus,
                onSignIn = onSignInYouTubeMusic,
                onSyncNow = onSyncYouTubeMusic,
                onSignOut = onSignOutYouTubeMusic,
            )
        }

        // Sound Section
        item(key = "sound_group") {
            SettingsCardGroup(title = "SOUND & STUDIO VOICE DSP") {
                SettingsNavRow(
                    title = "Parametric Equaliser",
                    subtitle = if (eqEnabled && !eqActiveProfile.isFlat) eqActiveProfile.name else "Off · True bypass",
                    icon = Icons.Rounded.Equalizer,
                    onClick = onOpenEqualiser,
                    testTag = "settings_eq_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Studio Voice & Audio Enhancer",
                    subtitle = "Vocal clarity presence, clean sub-bass, spatial width & soft limiter",
                    checked = settings.studioAudioEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(studioAudioEnabled = v) } },
                )
                if (settings.studioAudioEnabled) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StudioSliderRow(
                            label = "Vocal Clarity",
                            valueLabel = "+${"%.1f".format(settings.vocalClarityDb)} dB",
                            value = settings.vocalClarityDb,
                            range = 0f..6f,
                            useSecondaryAccent = false,
                            onValueChange = { v -> onUpdateSettings { it.copy(vocalClarityDb = v) } },
                        )
                        StudioSliderRow(
                            label = "Stereo Soundstage",
                            valueLabel = "${(settings.stereoWidth * 100).toInt()}%",
                            value = settings.stereoWidth,
                            range = 0f..1f,
                            useSecondaryAccent = false,
                            onValueChange = { v -> onUpdateSettings { it.copy(stereoWidth = v) } },
                        )
                        StudioSliderRow(
                            label = "Bass Presence",
                            valueLabel = "+${"%.1f".format(settings.bassDepthDb)} dB",
                            value = settings.bassDepthDb,
                            range = 0f..6f,
                            useSecondaryAccent = true,
                            onValueChange = { v -> onUpdateSettings { it.copy(bassDepthDb = v) } },
                        )
                    }
                }
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Data saver",
                    subtitle = "Prefer lighter audio bitrates on mobile data",
                    checked = settings.dataSaver,
                    useSecondaryAccent = true,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(dataSaver = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Crossfade", style = AurisType.TrackTitle)
                        Text(
                            text = if (settings.crossfadeSeconds == 0) "Off" else "${settings.crossfadeSeconds}s",
                            style = AurisType.MonoData.copy(
                                color = if (AurisColors.IsGlowy) AurisColors.GlowSecondary else AurisColors.Accent,
                            ),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    NeonSlider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSeconds = v.toInt()) } },
                        valueRange = 0f..12f,
                        useSecondaryAccent = true,
                        tickCount = 12,
                    )
                }
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsNavRow(
                    title = "Background playback protection",
                    subtitle = "Open App Battery settings -> set 'No restrictions' on MIUI/Xiaomi so music never auto-stops",
                    icon = Icons.Rounded.BatteryChargingFull,
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    },
                    testTag = "settings_background_battery_row",
                )
            }
        }

        // Now Playing & Lyrics Section
        item(key = "now_playing_group") {
            SettingsCardGroup(title = "NOW PLAYING & LYRICS") {
                SettingsToggleRow(
                    title = "Timed lyrics",
                    subtitle = "Fetch synced lyrics from LRCLIB, LyricsPlus, KuGou & YT Music",
                    checked = settings.timedLyricsEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(timedLyricsEnabled = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Romanise lyrics",
                    subtitle = "Show on-device Latin script beneath non-Latin verses",
                    checked = settings.romaniseLyrics,
                    useSecondaryAccent = true,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(romaniseLyrics = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Lyrics stage", style = AurisType.TrackTitle)
                    Spacer(Modifier.height(10.dp))
                    GlassSegments(
                        options = listOf("Verse", "Constellations", "Line"),
                        selectedIndex = settings.lyricsStyle.ordinal,
                        onSelect = { idx ->
                            onUpdateSettings { it.copy(lyricsStyle = LyricsStyle.entries[idx]) }
                        },
                    )
                }
                HorizontalDivider(color = AurisColors.Hairline)
                ArtworkTreatmentPickerRow(
                    selected = settings.artworkTreatment,
                    onSelect = { t -> onUpdateSettings { it.copy(artworkTreatment = t) } },
                )
            }
        }

        // Feel Section
        item(key = "feel_group") {
            SettingsCardGroup(title = "THEME, FONT & GLASS") {
                ThemePickerRow(
                    selectedThemeId = settings.themeId,
                    onSelectTheme = { id -> onUpdateSettings { it.copy(themeId = id) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                FontStylePickerRow(
                    selectedFontId = settings.fontStyleId,
                    onSelectFont = { id -> onUpdateSettings { it.copy(fontStyleId = id) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                CustomWallpaperRow(
                    wallpaperPath = settings.wallpaperPath,
                    wallpaperDim = settings.wallpaperDim,
                    autoMatchTheme = settings.autoMatchWallpaperTheme,
                    onPickWallpaper = onPickWallpaper,
                    onClearWallpaper = onClearWallpaper,
                    onToggleAutoMatchTheme = onToggleAutoMatchWallpaperTheme,
                    onDimChange = { dim -> onUpdateSettings { it.copy(wallpaperDim = dim) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Liquid Glass",
                    subtitle = "Luminous specular rims & translucent glass capsules",
                    checked = settings.liquidGlass,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(liquidGlass = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Haptics",
                    subtitle = "Tactile ticks on the ClockDial and glass controls",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Full screen",
                    subtitle = "Hide system status bar for an uninterrupted canvas",
                    checked = settings.fullScreen,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(fullScreen = v) } },
                )
            }
        }

        // Library & Data Section
        item(key = "data_group") {
            SettingsCardGroup(title = "LIBRARY & PRIVACY") {
                SettingsNavRow(
                    title = "Music Link Bridge",
                    subtitle = if (settings.spotifyLinks.isEmpty()) {
                        "Paste or share Spotify, YT Music, JioSaavn, Amazon Music & Gaana links"
                    } else {
                        "${settings.spotifyLinks.size} connected ${if (settings.spotifyLinks.size == 1) "playlist" else "playlists"} · Spotify & more"
                    },
                    icon = Icons.Rounded.Link,
                    onClick = onOpenSpotifyBridge,
                    testTag = "settings_spotify_bridge_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsNavRow(
                    title = "Local music folders",
                    subtitle = "Choose which device folders appear in On this phone",
                    icon = Icons.Rounded.FolderOpen,
                    onClick = onOpenMusicFolders,
                )
                HorizontalDivider(color = AurisColors.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassPillButton(
                        text = "Clear History",
                        onClick = {
                            onClearHistory()
                            Toast.makeText(context, "Listening history cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        text = "Clear Searches",
                        onClick = {
                            onClearSearches()
                            Toast.makeText(context, "Recent searches cleared", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Live Remote Config & In-App GitHub Updates Section
        item(key = "updates_group") {
            LiveUpdatesCard(
                githubRepo = settings.githubRepo,
                remoteConfig = remoteConfig,
                checkingUpdate = checkingUpdate,
                updateStatusText = updateStatusText,
                onSaveRepo = { repo ->
                    onUpdateSettings { it.copy(githubRepo = repo.trim()) }
                    onCheckUpdates()
                },
                onCheckUpdates = onCheckUpdates,
                onOpenDownload = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )
        }

        // Dynamic Labs Section (visible only when at least one remote module is enabled)
        if (eclipseRemoteConfig.enabledModules.isNotEmpty()) {
            item(key = "eclipse_labs_group") {
                SettingsCardGroup(title = "LABS") {
                    SettingsNavRow(
                        title = "Labs",
                        subtitle = "Explore experimental modules",
                        icon = Icons.Rounded.Science,
                        onClick = onOpenLabs,
                        testTag = "settings_labs_row",
                    )
                }
            }
        }

        // About Section
        item(key = "about_group") {
            SettingsCardGroup(title = "ABOUT AKARI") {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "AKARI · Version ${BuildConfig.VERSION_NAME}", style = AurisType.TrackTitle)
                    Text(
                        text = "Created by Rahul Debnath · @debnathrahul18182112-lab",
                        style = AurisType.CapsuleCaps.copy(color = AurisColors.Accent),
                    )
                    Text(
                        text = "AKARI · Original-artist multi-platform music, Studio Voice Clarity DSP, YouTube Music Taste Sync, Auto-Matching Custom Wallpaper & Glowy Themes, and seamless in-place GitHub APK updates. Zero tracking, zero ads.",
                        style = AurisType.EditorialBody,
                    )
                }
            }
        }

        item(key = "colophon") {
            AurisColophon()
        }
    }
}

@Composable
fun EqualiserScreen(
    enabled: Boolean,
    selectedId: String,
    activeProfile: EqProfile,
    tunings: List<EqProfile>,
    headphones: List<EqProfile>,
    imported: List<EqProfile>,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectProfile: (String) -> Unit,
    onImportText: (String, String) -> EqProfile?,
    onDeleteImported: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "AutoEq Profile"
        if (raw != null) {
            val result = onImportText(name, raw)
            if (result != null) {
                Toast.makeText(context, "Imported ${result.name}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Unrecognised AutoEq / Wavelet file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val defaultFeatured = remember(headphones, search) {
        headphones.filter {
            it.brand.equals("Default", ignoreCase = true) && (
                search.isBlank() ||
                    it.name.contains(search, true) ||
                    (it.note?.contains(search, true) == true)
                )
        }
    }

    val filteredHeadphones = remember(headphones, search) {
        headphones.filter {
            !it.brand.equals("Default", ignoreCase = true) && (
                search.isBlank() ||
                    it.name.contains(search, true) ||
                    (it.brand?.contains(search, true) == true)
                )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("equaliser_list"),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "eq_header") {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "PARAMETRIC BIQUAD DSP", style = AurisType.MicroCaps)
                Text(text = "Equaliser", style = AurisType.RoomScript)
            }
        }

        // Live Frequency Response Curve + Power Toggle
        item(key = "eq_curve") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aurisGlass(RoundedCornerShape(22.dp))
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (enabled && !activeProfile.isFlat) activeProfile.name else "Bypassed (Flat)",
                            style = AurisType.SectionEditorial.copy(fontSize = 22.sp),
                        )
                        val headroom = if (enabled) activeProfile.peakBoostDb() else 0.0
                        Text(
                            text = if (enabled && !activeProfile.isFlat) {
                                "${activeProfile.filters.size} biquads · -${"%.1f".format(headroom)} dB headroom"
                            } else {
                                "Zero-cost bit-transparent bypass"
                            },
                            style = AurisType.MonoData,
                        )
                    }
                    PillToggle(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        testTag = "eq_power_toggle",
                    )
                }

                Spacer(Modifier.height(16.dp))

                EqResponseGraph(
                    profile = if (enabled) activeProfile else com.example.model.EqTunings.FLAT,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("20Hz", "100Hz", "500Hz", "2kHz", "8kHz", "20kHz").forEach { freq ->
                        Text(text = freq, style = AurisType.MonoData.copy(fontSize = 9.sp))
                    }
                }
            }
        }

        // Quick Actions: Reset to Default Featured + Import AutoEq / Wavelet
        item(key = "eq_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = "Default Featured",
                    filled = selectedId == EqualiserStore.DEFAULT_FEATURED_ID && enabled,
                    onClick = { onSelectProfile(EqualiserStore.DEFAULT_FEATURED_ID) },
                    testTag = "eq_default_featured_button",
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = "Import (.txt)",
                    leadingIcon = Icons.Rounded.UploadFile,
                    onClick = { importLauncher.launch(arrayOf("text/plain", "*/*")) },
                    testTag = "eq_import_button",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Imported Profiles
        if (imported.isNotEmpty()) {
            item(key = "eq_imported_header") {
                EditorialSectionHeader(title = "Imported", strapline = "YOUR FILES")
            }
            items(imported, key = { it.id }) { profile ->
                EqProfileRow(
                    profile = profile,
                    selected = profile.id == selectedId && enabled,
                    onClick = { onSelectProfile(profile.id) },
                    onDelete = { onDeleteImported(profile.id) },
                )
            }
        }

        // Acoustic Tunings (7 presets)
        item(key = "eq_tunings_header") {
            EditorialSectionHeader(title = "Tunings", strapline = "CURATED STUDIO CURVES")
        }
        items(tunings, key = { it.id }) { profile ->
            EqProfileRow(
                profile = profile,
                selected = if (profile.isFlat) !enabled else (profile.id == selectedId && enabled),
                onClick = { onSelectProfile(profile.id) },
            )
        }

        // Default Featured Headphones & Devices (pinned BEFORE Apple & other brands!)
        if (defaultFeatured.isNotEmpty()) {
            item(key = "eq_default_featured_header") {
                EditorialSectionHeader(
                    title = "Default Featured",
                    strapline = "RECOMMENDED FOR ANY HEADPHONES · BEFORE BRAND LIST",
                )
            }
            items(defaultFeatured, key = { it.id }) { profile ->
                EqProfileRow(
                    profile = profile,
                    selected = profile.id == selectedId && enabled,
                    featured = true,
                    onClick = { onSelectProfile(profile.id) },
                )
            }
        }

        // Brand AutoEq Headphones (Apple, Sony, Sennheiser, etc.) + Filter Search
        item(key = "eq_hp_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(
                    title = "Headphones",
                    strapline = "APPLE, SONY, SENNHEISER & AUTOEQ · ${filteredHeadphones.size}",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(48.dp)
                        .aurisGlass(CircleShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = AurisColors.InkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text("Filter Default, Apple, Sony, Sennheiser…", style = AurisType.TrackSubtitle)
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = AurisType.TrackTitle,
                            cursorBrush = SolidColor(AurisColors.Ink),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        items(filteredHeadphones, key = { it.id }) { profile ->
            EqProfileRow(
                profile = profile,
                selected = profile.id == selectedId && enabled,
                onClick = { onSelectProfile(profile.id) },
            )
        }

        item(key = "eq_bottom_spacer") {
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun EqResponseGraph(profile: EqProfile, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val maxDb = 12.0

        // Hairline grid (-6, 0, +6 dB)
        listOf(-6.0, 0.0, 6.0).forEach { db ->
            val y = (midY - (db / maxDb) * (h * 0.44)).toFloat()
            drawLine(
                color = if (db == 0.0) AurisColors.HairlineStrong else AurisColors.Hairline,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
            )
        }

        val samples = 120
        val logMin = log10(20.0)
        val logMax = log10(20000.0)
        val linePath = Path()
        val fillPath = Path()

        for (i in 0..samples) {
            val frac = i.toFloat() / samples
            val freq = 10.0.pow(logMin + (logMax - logMin) * frac)
            val db = profile.responseDb(freq).coerceIn(-maxDb, maxDb)
            val x = frac * w
            val y = (midY - (db / maxDb) * (h * 0.44)).toFloat()
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(AurisColors.Accent.copy(alpha = 0.28f), AurisColors.Accent.copy(alpha = 0.03f))),
        )
        drawPath(
            path = linePath,
            color = AurisColors.Accent,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun EqProfileRow(
    profile: EqProfile,
    selected: Boolean,
    featured: Boolean = false,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                when {
                    selected -> Modifier
                        .background(AurisColors.Accent.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .border(1.dp, AurisColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    featured -> Modifier
                        .background(AurisColors.SurfaceElevated.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(16.dp))
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val title = if (!profile.brand.isNullOrBlank()) "${profile.brand} · ${profile.name}" else profile.name
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(
                    color = if (selected) AurisColors.Accent else AurisColors.Ink,
                ),
            )
            val sub = profile.note ?: profile.by?.let { "Measured by $it · ${profile.filters.size} bands" } ?: ""
            if (sub.isNotBlank()) {
                Text(text = sub, style = AurisType.TrackSubtitle)
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = AurisColors.Accent,
                modifier = Modifier.size(20.dp),
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete profile",
                    tint = AurisColors.InkTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun MusicFoldersScreen(
    folders: List<FolderSummary>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "LOCAL AUDIO", style = AurisType.MicroCaps)
                Text(text = "Folders", style = AurisType.RoomScript)
            }
        }
        if (!hasPermission) {
            item {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Allow audio library permission to choose local folders.", style = AurisType.EditorialBody)
                    GlassPillButton(text = "Allow Access", filled = true, onClick = onRequestPermission)
                }
            }
        } else if (folders.isEmpty()) {
            item {
                Text(
                    text = "No audio folders detected on this device.",
                    style = AurisType.EditorialBody,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            items(folders, key = { it.path }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .aurisGlass(RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(text = folder.displayName, style = AurisType.TrackTitle)
                        Text(
                            text = "${folder.path} · ${folder.trackCount} songs",
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    PillToggle(
                        checked = folder.included,
                        onCheckedChange = { onToggleFolder(folder.path) },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun SettingsCardGroup(
    title: String,
    pinkLead: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = title,
            style = AurisType.MicroCaps,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aurisGlass(
                    shape = RoundedCornerShape(22.dp),
                    neonBorder = AurisColors.IsGlowy,
                    pinkLead = pinkLead,
                ),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    useSecondaryAccent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = AurisType.TrackTitle)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = AurisType.TrackSubtitle)
        }
        PillToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            useSecondaryAccent = useSecondaryAccent,
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AurisColors.Ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = AurisType.TrackTitle)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = AurisType.TrackSubtitle)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtworkTreatmentPickerRow(
    selected: ArtworkTreatment,
    onSelect: (ArtworkTreatment) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text(text = "Default artwork treatment", style = AurisType.TrackTitle)
            Text(
                text = if (selected == ArtworkTreatment.ORIGINAL) {
                    "Original · Stabilized crisp album covers (Recommended)"
                } else {
                    "${selected.label} · GPU-stabilized editorial filter"
                },
                style = AurisType.TrackSubtitle,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArtworkTreatment.entries.forEach { t ->
                val isSelected = t == selected
                Box(
                    modifier = Modifier
                        .testTag("artwork_treatment_${t.name.lowercase()}")
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.background(AurisColors.Accent, CircleShape)
                            else Modifier
                                .background(AurisColors.SurfaceElevated.copy(alpha = 0.65f), CircleShape)
                                .border(0.75.dp, AurisColors.HairlineStrong, CircleShape),
                        )
                        .clickable { onSelect(t) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = t.label,
                        style = AurisType.CapsuleCaps.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp,
                            color = if (isSelected) AurisColors.Void else AurisColors.Ink,
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemePickerRow(
    selectedThemeId: String,
    onSelectTheme: (String) -> Unit,
) {
    val active = AurisPaletteTheme.byId(selectedThemeId)
    val classicThemes = remember { AurisPaletteTheme.entries.filterNot { it.isGlowy } }
    val glowyThemes = remember { AurisPaletteTheme.entries.filter { it.isGlowy } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Colour & Glowy Themes", style = AurisType.TrackTitle)
                Text(text = "${active.label} · ${active.tagline}", style = AurisType.TrackSubtitle)
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(active.palette.canvas)
                    .border(2.dp, active.palette.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(active.palette.accent, active.palette.glowSecondary),
                            ),
                        ),
                )
            }
        }

        // New Glowy Themes section
        Text(
            text = "GLOWY THEMES · LUMINOUS HALO",
            style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            glowyThemes.forEach { entry ->
                ThemePillChip(
                    entry = entry,
                    isSelected = entry.id == active.id,
                    onClick = { onSelectTheme(entry.id) },
                )
            }
        }

        // Classic Themes section
        Text(
            text = "CLASSIC PALETTES",
            style = AurisType.MicroCaps,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            classicThemes.forEach { entry ->
                ThemePillChip(
                    entry = entry,
                    isSelected = entry.id == active.id,
                    onClick = { onSelectTheme(entry.id) },
                )
            }
        }
    }
}

@Composable
private fun ThemePillChip(
    entry: AurisPaletteTheme,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .testTag("theme_pill_${entry.id}")
            .clip(CircleShape)
            .background(
                when {
                    isSelected && entry.isGlowy -> Brush.horizontalGradient(
                        listOf(
                            entry.palette.accent.copy(alpha = 0.30f),
                            entry.palette.glowSecondary.copy(alpha = 0.24f),
                        ),
                    )
                    isSelected -> SolidColor(entry.palette.accent.copy(alpha = 0.22f))
                    entry.isGlowy -> Brush.horizontalGradient(
                        listOf(
                            entry.palette.canvas.copy(alpha = 0.90f),
                            entry.palette.accent.copy(alpha = 0.14f),
                        ),
                    )
                    else -> SolidColor(AurisColors.SurfaceElevated.copy(alpha = 0.65f))
                },
            )
            .border(
                width = if (isSelected) 1.5.dp else if (entry.isGlowy) 1.dp else 0.75.dp,
                color = if (isSelected) entry.palette.accent else if (entry.isGlowy) entry.palette.accent.copy(alpha = 0.55f) else AurisColors.HairlineStrong,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(entry.palette.canvas)
                .border(1.5.dp, entry.palette.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(if (entry.isGlowy) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(entry.palette.accent, entry.palette.glowSecondary),
                        ),
                    ),
            )
        }
        Text(
            text = entry.label,
            style = AurisType.CapsuleCaps.copy(
                fontSize = 11.sp,
                color = if (isSelected) AurisColors.Ink else AurisColors.InkSecondary,
            ),
        )
    }
}

@Composable
private fun FontStylePickerRow(
    selectedFontId: String,
    onSelectFont: (String) -> Unit,
) {
    val active = AurisFontStyle.byId(selectedFontId)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text(text = "Font Style", style = AurisType.TrackTitle)
            Text(text = active.tagline, style = AurisType.TrackSubtitle)
        }
        GlassSegments(
            options = AurisFontStyle.entries.map { it.label },
            selectedIndex = active.ordinal,
            onSelect = { idx -> onSelectFont(AurisFontStyle.entries[idx].id) },
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    useSecondaryAccent: Boolean = false,
    onValueChange: (Float) -> Unit,
) {
    val labelTint = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.GlowSecondary else AurisColors.Accent
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = AurisType.TrackSubtitle.copy(color = AurisColors.Ink))
            Text(text = valueLabel, style = AurisType.MonoData.copy(color = labelTint))
        }
        NeonSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            useSecondaryAccent = useSecondaryAccent,
        )
    }
}

@Composable
private fun CustomWallpaperRow(
    wallpaperPath: String,
    wallpaperDim: Float,
    autoMatchTheme: Boolean,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onToggleAutoMatchTheme: (Boolean) -> Unit,
    onDimChange: (Float) -> Unit,
) {
    val file = remember(wallpaperPath) {
        if (wallpaperPath.isNotBlank()) File(wallpaperPath).takeIf { it.exists() } else null
    }
    val hasWallpaper = file != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(text = "Custom App Wallpaper", style = AurisType.TrackTitle)
            Text(
                text = if (hasWallpaper) {
                    "Gallery wallpaper active · auto-adapts glow theme to photo"
                } else {
                    "Pick any photo from your phone gallery as AKARI app backdrop"
                },
                style = AurisType.TrackSubtitle,
            )
        }
        if (file != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, AurisColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
            ) {
                AsyncImage(
                    model = file,
                    contentDescription = "Selected custom wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AurisColors.Void.copy(alpha = wallpaperDim)),
                )
                Text(
                    text = "LIVE PREVIEW · ${(wallpaperDim * 100).toInt()}% TINT",
                    style = AurisType.MicroCaps.copy(color = AurisColors.Ink),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassPillButton(
                text = if (hasWallpaper) "Change Photo" else "Choose Wallpaper",
                leadingIcon = Icons.Rounded.Wallpaper,
                filled = !hasWallpaper,
                onClick = onPickWallpaper,
                testTag = "settings_pick_wallpaper_button",
                modifier = Modifier.weight(1f),
            )
            if (hasWallpaper) {
                GlassPillButton(
                    text = "Remove",
                    onClick = onClearWallpaper,
                    testTag = "settings_remove_wallpaper_button",
                    modifier = Modifier.weight(0.75f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text = "Auto-match theme to wallpaper", style = AurisType.TrackSubtitle.copy(color = AurisColors.Ink))
                Text(
                    text = "Automatically switch colour & glow theme when wallpaper changes",
                    style = AurisType.TrackSubtitle,
                )
            }
            PillToggle(
                checked = autoMatchTheme,
                onCheckedChange = onToggleAutoMatchTheme,
                testTag = "settings_auto_match_wallpaper_theme_toggle",
            )
        }
        if (hasWallpaper) {
            StudioSliderRow(
                label = "Wallpaper Tint & Dim",
                valueLabel = "${(wallpaperDim * 100).toInt()}%",
                value = wallpaperDim,
                range = 0.20f..0.85f,
                onValueChange = onDimChange,
            )
        }
    }
}

@Composable
private fun LiveUpdatesCard(
    githubRepo: String,
    remoteConfig: RemoteConfigPayload?,
    checkingUpdate: Boolean,
    updateStatusText: String?,
    onSaveRepo: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenDownload: (String) -> Unit,
) {
    var repoDraft by remember(githubRepo) { mutableStateOf(githubRepo) }
    val resolvedDownloadUrl = remoteConfig?.downloadUrl?.ifBlank {
        "https://github.com/${repoDraft.ifBlank { BuildConfig.GITHUB_REPO }}/releases/latest"
    } ?: "https://github.com/${repoDraft.ifBlank { BuildConfig.GITHUB_REPO }}/releases/latest"

    SettingsCardGroup(title = "LIVE UPDATES & REMOTE CONFIG") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = "GitHub Live Sync & In-App Updater", style = AurisType.TrackTitle)
                Text(
                    text = "Updates notices, featured drops & checks new GitHub APK releases automatically without reinstalling.",
                    style = AurisType.TrackSubtitle,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AurisColors.SurfaceElevated.copy(alpha = 0.72f))
                    .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = repoDraft,
                    onValueChange = { repoDraft = it },
                    singleLine = true,
                    textStyle = AurisType.MonoData.copy(color = AurisColors.Ink, fontSize = 12.sp),
                    cursorBrush = SolidColor(AurisColors.Accent),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_github_repo_input"),
                )
            }

            if (!updateStatusText.isNullOrBlank()) {
                Text(
                    text = updateStatusText,
                    style = AurisType.MonoData.copy(
                        color = if (remoteConfig?.hasUpdate == true) AurisColors.Accent else AurisColors.InkSecondary,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = if (checkingUpdate) "Checking…" else "Check Updates",
                    leadingIcon = Icons.Rounded.Refresh,
                    filled = remoteConfig?.hasUpdate != true,
                    onClick = {
                        if (repoDraft.trim() != githubRepo) {
                            onSaveRepo(repoDraft.trim())
                        } else {
                            onCheckUpdates()
                        }
                    },
                    testTag = "settings_check_updates_button",
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = if (remoteConfig?.hasUpdate == true) "Download v${remoteConfig.latestVersion}" else "GitHub Link",
                    leadingIcon = Icons.Rounded.OpenInNew,
                    filled = remoteConfig?.hasUpdate == true,
                    onClick = { onOpenDownload(resolvedDownloadUrl) },
                    testTag = "settings_github_link_button",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun YouTubeMusicAccountCard(
    signedIn: Boolean,
    accountEmail: String?,
    syncing: Boolean,
    syncStatus: String?,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    SettingsCardGroup(title = "YOUTUBE MUSIC ACCOUNT & TASTE SYNC") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            signedIn && !accountEmail.isNullOrBlank() -> accountEmail
                            signedIn -> "YouTube Music Connected"
                            else -> "Personalize AKARI with YouTube Music"
                        },
                        style = AurisType.TrackTitle,
                    )
                    Text(
                        text = if (signedIn) {
                            "Personalized Home feed, Listening History & Liked Songs sync active. Session encrypted on-device."
                        } else {
                            "Choose your phone's Google account to import Listening History, Liked Songs & personalized Home recommendations."
                        },
                        style = AurisType.TrackSubtitle,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (signedIn) AurisColors.Accent.copy(alpha = 0.20f)
                            else AurisColors.SurfaceElevated,
                        )
                        .border(
                            0.75.dp,
                            if (signedIn) AurisColors.Accent.copy(alpha = 0.65f) else AurisColors.HairlineStrong,
                            CircleShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (signedIn) "CONNECTED" else "GUEST",
                        style = AurisType.MicroCaps.copy(
                            color = if (signedIn) AurisColors.Accent else AurisColors.InkSecondary,
                            fontSize = 9.sp,
                        ),
                    )
                }
            }

            if (!syncStatus.isNullOrBlank()) {
                Text(
                    text = syncStatus,
                    style = AurisType.MonoData.copy(
                        color = if (signedIn) AurisColors.Accent else AurisColors.InkSecondary,
                    ),
                )
            }

            if (signedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassPillButton(
                        text = if (syncing) "Syncing…" else "Sync History Now",
                        leadingIcon = Icons.Rounded.Sync,
                        filled = true,
                        onClick = { if (!syncing) onSyncNow() },
                        testTag = "settings_yt_sync_button",
                        modifier = Modifier.weight(1.25f),
                    )
                    GlassPillButton(
                        text = "Sign Out",
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        filled = false,
                        onClick = onSignOut,
                        testTag = "settings_yt_signout_button",
                        modifier = Modifier.weight(0.85f),
                    )
                }
            } else {
                GlassPillButton(
                    text = "Sign in with YouTube Music",
                    leadingIcon = Icons.AutoMirrored.Rounded.Login,
                    filled = true,
                    onClick = onSignIn,
                    testTag = "settings_yt_signin_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}



