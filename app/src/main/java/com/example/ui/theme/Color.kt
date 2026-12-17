package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class AurisPalette(
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val canvas: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val faint: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceRaised: Color,
    val hairline: Color,
    val edge: Color,
    val glassTint: Color,
    val accent: Color,
    val glowSecondary: Color = accent,
    val softHighlight: Color = Color(0x14FFFFFF),
    val softShadow: Color = Color(0xFF000000),
    val primaryContainer: Color = Color(0xFF231D38),
    val onPrimaryContainer: Color = Color(0xFFF3E8FF),
    val isLight: Boolean = false,
)

/**
 * Unified Alya Twilight Frost design system palette (v4.S.E).
 */
val AlyaFrostSakuraPalette = AurisPalette(
    canvasTop = Color(0xFF131A33),
    canvasMid = Color(0xFF1C2447),
    canvasBottom = Color(0xFF11162B),
    canvas = Color(0xFF131A33),
    primary = Color(0xFFFFFFFF),
    secondary = Color(0xFFE6ECFF).copy(alpha = 0.72f),
    tertiary = Color(0xFFE6ECFF).copy(alpha = 0.50f),
    faint = Color(0xFF253059),
    surface = Color(0xFF1D264A),
    surfaceVariant = Color(0xFF253059),
    surfaceRaised = Color(0xFF18203D),
    hairline = Color.White.copy(alpha = 0.12f),
    edge = Color.White.copy(alpha = 0.18f),
    glassTint = Color(0xFF1D264A),
    accent = Color(0xFFE9B8FF),
    glowSecondary = Color(0xFFF9A8D4),
    softHighlight = Color.White.copy(alpha = 0.12f),
    softShadow = Color(0xFF0A0E1E),
    primaryContainer = Color(0xFF27224C),
    onPrimaryContainer = Color(0xFFF5E6FF),
    isLight = false,
)

enum class AurisPaletteTheme(
    val id: String,
    val label: String,
    val tagline: String,
    val isGlowy: Boolean = false,
    val palette: AurisPalette,
) {
    ALYA_OBSIDIAN(
        id = "alya_obsidian",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    AMOLED_GHOST(
        id = "amoled_ghost",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    CRIMSON(
        id = "crimson",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    BLUE(
        id = "blue",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    PURPLE(
        id = "purple",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    GREEN(
        id = "green",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    ORANGE(
        id = "orange",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    AMOLED_BLACK(
        id = "amoled_black",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    ),
    OBSIDIAN_BLUE(
        id = "obsidian_blue",
        label = "Alya Frost-Sakura Obsidian",
        tagline = "Unified obsidian night with Frost-Sakura lavender & sakura highlights",
        palette = AlyaFrostSakuraPalette,
    );

    companion object {
        val coreThemes: List<AurisPaletteTheme> = listOf(ALYA_OBSIDIAN)

        fun byId(@Suppress("UNUSED_PARAMETER") id: String?): AurisPaletteTheme = ALYA_OBSIDIAN
    }
}

/**
 * Legacy preset enum preserved for SettingsStore/BackupRestoreHelper serialization compatibility.
 */
enum class AurisWallpaperPreset(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val accentOrb: Color,
) {
    NONE(
        id = "none",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    ),
    CRIMSON_SILK(
        id = "crimson_silk",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    ),
    DEEP_OCEAN(
        id = "deep_ocean",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    ),
    AURORA_VIOLET(
        id = "aurora_violet",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    ),
    EMERALD_MIST(
        id = "emerald_mist",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    ),
    SOLAR_DUSK(
        id = "solar_dusk",
        label = "Twilight Frost",
        colors = listOf(Color(0xFF131A33), Color(0xFF1C2447), Color(0xFF11162B)),
        accentOrb = Color(0xFFE9B8FF),
    );

    companion object {
        fun byId(@Suppress("UNUSED_PARAMETER") id: String?): AurisWallpaperPreset = NONE
    }
}

/**
 * Reactive palette tokens for Alya Beat (Frost-Sakura Obsidian Design System).
 */
object AurisColors {
    // Canonical Alya Twilight Frost Tokens
    val Background: Color = Color(0xFF131A33)
    val SurfaceCardToken: Color = Color(0xFF1D264A)
    val SurfaceVariant: Color = Color(0xFF253059)
    val OpaqueSheet: Color = Color(0xFF18203D)
    val BorderSubtle: Color = Color.White.copy(alpha = 0.12f)
    val TextPrimary: Color = Color(0xFFFFFFFF)
    val TextSecondary: Color = Color(0xFFE6ECFF).copy(alpha = 0.72f)
    val AlyaAccentSolid: Color = Color(0xFFE9B8FF)
    val OnAlyaAccent: Color = Color(0xFF11162B)
    val AlyaFrostBlue: Color = Color(0xFFBAE6FD)
    val AlyaLavender: Color = Color(0xFFC4B5FD)
    val AlyaSakura: Color = Color(0xFFF9A8D4)

    val AlyaCanvasGradient: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF131A33),
            Color(0xFF1C2447),
            Color(0xFF231F44),
            Color(0xFF11162B),
        ),
    )

    val AlyaAccentGradient: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFC4B5FD),
            Color(0xFFF9A8D4),
            Color(0xFFBAE6FD),
        ),
    )

    val AlyaHeroCardGradient: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE2C6FF),
            Color(0xFFCFE0FF),
            Color(0xFFFBC7E6),
        ),
    )

    var theme by mutableStateOf(AurisPaletteTheme.ALYA_OBSIDIAN)
    var animatedPalette by mutableStateOf<AurisPalette?>(AlyaFrostSakuraPalette)
    var remoteAccentOverride by mutableStateOf<Color?>(null)
    var hasCustomWallpaper by mutableStateOf(false)

    private val activePalette: AurisPalette get() = animatedPalette ?: AlyaFrostSakuraPalette

    val IsLight: Boolean get() = false
    val IsGlowy: Boolean get() = false
    val IsNeonMidnight: Boolean get() = false
    val IsCoreSolidTheme: Boolean get() = true

    val CanvasTop: Color get() = activePalette.canvasTop
    val CanvasMid: Color get() = activePalette.canvasMid
    val Void: Color get() = activePalette.canvas
    val VoidBottom: Color get() = activePalette.canvasBottom

    val BackgroundGradientColors: List<Color>
        get() = listOf(
            Color(0xFF131A33),
            Color(0xFF1C2447),
            Color(0xFF231F44),
            Color(0xFF11162B),
        )

    val BackgroundBrush: Brush
        get() = AlyaCanvasGradient

    val ScreenCanvas: Color get() = Color.Transparent

    val Surface: Color get() = activePalette.surface
    val SurfaceElevated: Color get() = activePalette.surfaceRaised
    val SurfaceCard: Color get() = activePalette.surface
    val SoftHighlight: Color get() = activePalette.softHighlight
    val SoftShadow: Color get() = activePalette.softShadow

    val Ink: Color get() = activePalette.primary
    val InkSecondary: Color get() = activePalette.secondary
    val InkTertiary: Color get() = activePalette.tertiary
    val InkDim: Color get() = activePalette.faint

    val Hairline: Color get() = activePalette.hairline
    val HairlineStrong: Color get() = activePalette.edge

    val GlassFill: Color get() = activePalette.surface
    val GlassFillSubtle: Color get() = activePalette.surfaceVariant
    val GlassFillDark: Color get() = activePalette.surfaceRaised
    val GlassRim: Color get() = activePalette.edge

    val WarningAmber: Color = Color(0xFFF59E0B)
    val WarningContainer: Color = Color(0xFF261D0A)
    val SlateMuted: Color = Color(0xFF94A3B8)

    val Accent: Color get() = remoteAccentOverride ?: activePalette.accent
    val GlowSecondary: Color get() = activePalette.glowSecondary
    val NeedleRed: Color get() = remoteAccentOverride ?: activePalette.accent
}
