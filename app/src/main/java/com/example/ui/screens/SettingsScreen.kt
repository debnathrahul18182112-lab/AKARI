package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AurisSettings
import com.example.model.ArtworkTreatment
import com.example.model.EqProfile
import com.example.model.FolderSummary
import com.example.model.LyricsStyle
import com.example.ui.design.AurisColophon
import com.example.ui.design.GlassPillButton
import com.example.ui.design.GlassSegments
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
    onBack: () -> Unit,
    onOpenEqualiser: () -> Unit,
    onOpenMusicFolders: () -> Unit,
    onOpenSpotifyBridge: () -> Unit,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearches: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void)
            .statusBarsPadding()
            .testTag("settings_list"),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "settings_header") {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "AURIS · PREFERENCES", style = AurisType.MicroCaps)
                Text(text = "Settings", style = AurisType.RoomScript)
            }
        }

        // Sound Section
        item(key = "sound_group") {
            SettingsCardGroup(title = "SOUND") {
                SettingsNavRow(
                    title = "Parametric Equaliser",
                    subtitle = if (eqEnabled && !eqActiveProfile.isFlat) eqActiveProfile.name else "Off · True bypass",
                    icon = Icons.Rounded.Equalizer,
                    onClick = onOpenEqualiser,
                    testTag = "settings_eq_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Data saver",
                    subtitle = "Prefer lighter audio bitrates on mobile data",
                    checked = settings.dataSaver,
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
                            style = AurisType.MonoData,
                        )
                    }
                    Slider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSeconds = v.toInt()) } },
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = AurisColors.Accent,
                            activeTrackColor = AurisColors.Accent,
                            inactiveTrackColor = AurisColors.InkDim,
                        ),
                    )
                }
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
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Default artwork treatment", style = AurisType.TrackTitle)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ArtworkTreatment.entries.forEach { t ->
                            val selected = t == settings.artworkTreatment
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .then(
                                        if (selected) Modifier.background(AurisColors.Accent, CircleShape)
                                        else Modifier.border(0.75.dp, AurisColors.HairlineStrong, CircleShape),
                                    )
                                    .clickable { onUpdateSettings { it.copy(artworkTreatment = t) } }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = t.label.take(4).uppercase(),
                                    style = AurisType.MicroCaps.copy(
                                        fontSize = 8.sp,
                                        letterSpacing = 0.6.sp,
                                        color = if (selected) AurisColors.Void else AurisColors.Ink,
                                    ),
                                )
                            }
                        }
                    }
                }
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

        // About Section
        item(key = "about_group") {
            SettingsCardGroup(title = "ABOUT AURIS") {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Auris · Version 2.0.0", style = AurisType.TrackTitle)
                    Text(
                        text = "Created by Rahul Debnath",
                        style = AurisType.CapsuleCaps.copy(color = AurisColors.Accent),
                    )
                    Text(
                        text = "Package com.rahul.auris · Multi-source free streaming (YouTube Music, JioSaavn 320 kbps, Spotify/Amazon/Gaana link bridge). Zero tracking, zero ads.",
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

    val filteredHeadphones = remember(headphones, search) {
        if (search.isBlank()) headphones
        else headphones.filter {
            it.name.contains(search, true) || (it.brand?.contains(search, true) == true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.Void)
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
                            text = if (enabled) activeProfile.name else "Bypassed (Flat)",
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

        // Import AutoEq / Wavelet button
        item(key = "eq_import") {
            GlassPillButton(
                text = "Import AutoEq / Wavelet (.txt)",
                leadingIcon = Icons.Rounded.UploadFile,
                onClick = { importLauncher.launch(arrayOf("text/plain", "*/*")) },
                testTag = "eq_import_button",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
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
            EditorialSectionHeader(title = "Tunings", strapline = "CURATED CURVES")
        }
        items(tunings, key = { it.id }) { profile ->
            EqProfileRow(
                profile = profile,
                selected = profile.id == selectedId && (enabled || profile.isFlat),
                onClick = { onSelectProfile(profile.id) },
            )
        }

        // 39 AutoEq Headphones + Filter Search
        item(key = "eq_hp_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(title = "Headphones", strapline = "AUTOEQ CORRECTIONS · ${headphones.size}")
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
                            Text("Filter Sony, Sennheiser, Apple, Focal…", style = AurisType.TrackSubtitle)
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
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val title = if (!profile.brand.isNullOrBlank()) "${profile.brand} ${profile.name}" else profile.name
            Text(text = title, style = AurisType.TrackTitle)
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
            .background(AurisColors.Void)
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
                .aurisGlass(RoundedCornerShape(20.dp)),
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
        PillToggle(checked = checked, onCheckedChange = onCheckedChange)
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
private fun ThemePickerRow(
    selectedThemeId: String,
    onSelectTheme: (String) -> Unit,
) {
    val active = AurisPaletteTheme.byId(selectedThemeId)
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
                Text(text = "Colour Theme", style = AurisType.TrackTitle)
                Text(text = "${active.label} · ${active.tagline}", style = AurisType.TrackSubtitle)
            }
            // Live colour preview dot
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(active.palette.canvas)
                    .border(2.dp, active.palette.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(active.palette.accent),
                )
            }
        }

        // Circular swatch row + pill labels
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AurisPaletteTheme.entries.forEach { entry ->
                val isSelected = entry.id == active.id
                Row(
                    modifier = Modifier
                        .testTag("theme_pill_${entry.id}")
                        .clip(CircleShape)
                        .background(
                            if (isSelected) entry.palette.accent.copy(alpha = 0.22f)
                            else AurisColors.SurfaceElevated.copy(alpha = 0.65f),
                        )
                        .border(
                            width = if (isSelected) 1.4.dp else 0.75.dp,
                            color = if (isSelected) entry.palette.accent else AurisColors.HairlineStrong,
                            shape = CircleShape,
                        )
                        .clickable { onSelectTheme(entry.id) }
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
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(entry.palette.accent),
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
        }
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

