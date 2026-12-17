package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AurisSettings
import com.example.ui.design.GlassPillButton
import com.example.ui.design.NeonSlider
import com.example.ui.design.PillToggle
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import com.example.ui.theme.AurisWallpaperPreset
import java.io.File

/**
 * Renders AKARI's built-in original abstract/gradient wallpaper presets with soft ambient glow
 * and a dark readability scrim underneath foreground content.
 */
@Composable
fun WallpaperBackdropLayer(
    presetId: String,
    modifier: Modifier = Modifier,
) {
    val preset = AurisWallpaperPreset.byId(presetId)
    if (preset == AurisWallpaperPreset.NONE) return

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = Brush.verticalGradient(preset.colors))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(preset.accentOrb.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.16f),
                    radius = size.maxDimension * 0.56f,
                ),
                center = Offset(size.width * 0.82f, size.height * 0.16f),
                radius = size.maxDimension * 0.56f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(preset.accentOrb.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.78f),
                    radius = size.maxDimension * 0.48f,
                ),
                center = Offset(size.width * 0.14f, size.height * 0.78f),
                radius = size.maxDimension * 0.48f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.26f)),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeScreen(
    settings: AurisSettings,
    onBack: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectWallpaperPreset: (String) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onToggleAutoMatchWallpaperTheme: (Boolean) -> Unit,
    onChangeWallpaperDim: (Float) -> Unit,
) {
    BackHandler(onBack = onBack)

    val activeTheme = AurisPaletteTheme.byId(settings.themeId)
    val customWallpaperFile = remember(settings.wallpaperPath) {
        if (settings.wallpaperPath.isNotBlank()) File(settings.wallpaperPath).takeIf { it.exists() } else null
    }
    val hasCustomWallpaper = customWallpaperFile != null
    val activePreset = AurisWallpaperPreset.byId(settings.wallpaperPresetId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.BackgroundBrush),
    ) {
        if (!hasCustomWallpaper && activePreset != AurisWallpaperPreset.NONE) {
            WallpaperBackdropLayer(presetId = activePreset.id)
        } else if (customWallpaperFile != null) {
            AsyncImage(
                model = customWallpaperFile,
                contentDescription = "Active wallpaper backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDim.coerceIn(0.35f, 0.88f))),
            )
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = AurisColors.Ink,
                            navigationIconContentColor = AurisColors.Ink,
                        ),
                        title = {
                            Text(
                                text = "Theme",
                                style = AurisType.SectionEditorial.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("theme_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        },
                    )
                    HorizontalDivider(color = AurisColors.Hairline)
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("theme_screen_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // COLOR SECTION
                item(key = "color_section") {
                    ThemeSectionCard(
                        title = "Color",
                        subtitle = "${activeTheme.label} · ${activeTheme.tagline}",
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            AurisPaletteTheme.coreThemes.chunked(3).forEach { rowThemes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowThemes.forEach { preset ->
                                        ThemeColorSwatchTile(
                                            preset = preset,
                                            selected = preset.id == activeTheme.id,
                                            onClick = { onSelectTheme(preset.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowThemes.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // WALLPAPERS SECTION
                item(key = "wallpapers_section") {
                    val presetOptions = AurisWallpaperPreset.entries
                    val tiles: List<WallpaperGridItem> = buildList {
                        presetOptions.forEach { preset ->
                            add(WallpaperGridItem.Preset(preset))
                        }
                        add(WallpaperGridItem.Custom(customWallpaperFile))
                    }

                    ThemeSectionCard(
                        title = "Wallpapers",
                        subtitle = when {
                            hasCustomWallpaper -> "Custom photo active"
                            activePreset != AurisWallpaperPreset.NONE -> activePreset.label
                            else -> "Default theme gradient"
                        },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            tiles.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        when (item) {
                                            is WallpaperGridItem.Preset -> {
                                                val selected = !hasCustomWallpaper && activePreset == item.preset
                                                WallpaperPresetTile(
                                                    preset = item.preset,
                                                    themePalette = activeTheme,
                                                    selected = selected,
                                                    onClick = { onSelectWallpaperPreset(item.preset.id) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            is WallpaperGridItem.Custom -> {
                                                CustomWallpaperTile(
                                                    file = item.file,
                                                    selected = hasCustomWallpaper,
                                                    onClick = onPickCustomWallpaper,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            if (hasCustomWallpaper) {
                                HorizontalDivider(
                                    color = AurisColors.Hairline,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Readability Scrim",
                                            style = AurisType.TrackTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${(settings.wallpaperDim * 100).toInt()}%",
                                            style = AurisType.MonoData.copy(color = AurisColors.Accent),
                                        )
                                    }
                                    NeonSlider(
                                        value = settings.wallpaperDim,
                                        onValueChange = onChangeWallpaperDim,
                                        valueRange = 0.25f..0.88f,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 12.dp),
                                        ) {
                                            Text(
                                                text = "Auto-match color",
                                                style = AurisType.TrackTitle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "Adapt theme accent to custom wallpaper",
                                                style = AurisType.TrackSubtitle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        PillToggle(
                                            checked = settings.autoMatchWallpaperTheme,
                                            onCheckedChange = onToggleAutoMatchWallpaperTheme,
                                            testTag = "theme_auto_match_toggle",
                                        )
                                    }
                                    GlassPillButton(
                                        text = "Remove Custom Wallpaper",
                                        leadingIcon = Icons.Rounded.DeleteOutline,
                                        onClick = onClearCustomWallpaper,
                                        testTag = "theme_remove_wallpaper_button",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_space") {
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private sealed interface WallpaperGridItem {
    data class Preset(val preset: AurisWallpaperPreset) : WallpaperGridItem
    data class Custom(val file: File?) : WallpaperGridItem
}

@Composable
private fun ThemeSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AurisColors.Surface, shape)
            .border(1.dp, AurisColors.Hairline, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = AurisType.SectionEditorial.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        content()
    }
}

@Composable
private fun ThemeColorSwatchTile(
    preset: AurisPaletteTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = preset == AurisPaletteTheme.AMOLED_BLACK || preset == AurisPaletteTheme.AMOLED_GHOST
    val isGhost = preset == AurisPaletteTheme.AMOLED_GHOST
    val ringColor by animateColorAsState(
        targetValue = when {
            selected && isGhost -> Color.White
            selected -> Color.White
            isGhost -> Color(0xFF1F2937)
            else -> AurisColors.HairlineStrong
        },
        animationSpec = tween(220),
        label = "swatch_ring",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("theme_swatch_${preset.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    brush = when {
                        isGhost -> Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF121216)))
                        isAmoled -> Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0C0C10)))
                        else -> Brush.verticalGradient(
                            listOf(preset.palette.accent, preset.palette.canvasTop),
                        )
                    },
                    shape = CircleShape,
                )
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = ringColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "${preset.label} selected",
                    tint = if (isGhost) Color(0xFF93C5FD) else Color.White,
                    modifier = Modifier.size(24.dp),
                )
            } else if (isGhost) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color.White, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF93C5FD), CircleShape),
                    )
                }
            } else if (isAmoled) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(preset.palette.accent, CircleShape),
                )
            }
        }
        Text(
            text = preset.label,
            style = AurisType.TrackSubtitle.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) AurisColors.Ink else AurisColors.InkSecondary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WallpaperPresetTile(
    preset: AurisWallpaperPreset,
    themePalette: AurisPaletteTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val colors = if (preset == AurisWallpaperPreset.NONE) {
        listOf(themePalette.palette.canvasTop, themePalette.palette.canvasMid, themePalette.palette.canvasBottom)
    } else {
        preset.colors
    }
    val orb = if (preset == AurisWallpaperPreset.NONE) {
        themePalette.palette.accent
    } else {
        preset.accentOrb
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 112.dp)
            .aspectRatio(0.80f)
            .clip(shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else AurisColors.Hairline,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .testTag("wallpaper_preset_${preset.id}"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = Brush.verticalGradient(colors))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.22f),
                    radius = size.maxDimension * 0.52f,
                ),
                center = Offset(size.width * 0.78f, size.height * 0.22f),
                radius = size.maxDimension * 0.52f,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Active",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                text = preset.label,
                style = AurisType.TrackSubtitle.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CustomWallpaperTile(
    file: File?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 112.dp)
            .aspectRatio(0.80f)
            .clip(shape)
            .background(AurisColors.SurfaceElevated, shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else AurisColors.HairlineStrong,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .testTag("theme_custom_wallpaper_tile"),
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "Custom wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = "Choose custom wallpaper",
                    tint = AurisColors.Ink,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Active",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Custom",
                style = AurisType.TrackSubtitle.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
