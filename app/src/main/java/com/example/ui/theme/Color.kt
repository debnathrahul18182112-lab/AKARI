package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

@Immutable
data class AurisPalette(
    val canvas: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val faint: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val hairline: Color,
    val edge: Color,
    val glassTint: Color,
    val accent: Color,
    val glowSecondary: Color = accent,
    val softHighlight: Color = Color(0xFF1E293B),
    val softShadow: Color = Color(0xFF06090F),
    val canvasBottom: Color = canvas,
    val isLight: Boolean = false,
)

enum class AurisPaletteTheme(
    val id: String,
    val label: String,
    val tagline: String,
    val isGlowy: Boolean = false,
    val palette: AurisPalette,
) {
    // v3.0.0 Theme 1 (Default): Obsidian Blue (Tactile Soft-3D navy + electric blue)
    OBSIDIAN_BLUE(
        id = "obsidian_blue",
        label = "Obsidian Blue",
        tagline = "Tactile obsidian navy with electric blue highlights",
        isGlowy = false,
        palette = AurisPalette(
            canvas = Color(0xFF0B0F17),
            canvasBottom = Color(0xFF0B0F17),
            primary = Color(0xFFF1F5F9),
            secondary = Color(0xFF94A3B8),
            tertiary = Color(0xFF64748B),
            faint = Color(0xFF223047),
            surface = Color(0xFF131A26),
            surfaceRaised = Color(0xFF1A2333),
            hairline = Color(0xFF223047),
            edge = Color(0xFF223047),
            glassTint = Color(0xFF131A26),
            accent = Color(0xFF3B82F6),
            glowSecondary = Color(0xFF60A5FA),
            softHighlight = Color(0xFF1E293B),
            softShadow = Color(0xFF06090F),
            isLight = false,
        ),
    ),

    // v3.0.0 Theme 2: AMOLED Ghost (true pitch black + ice-blue & crisp white)
    AMOLED_GHOST(
        id = "amoled_ghost",
        label = "AMOLED Ghost",
        tagline = "True pitch black with ice-blue & crisp white contrast",
        isGlowy = false,
        palette = AurisPalette(
            canvas = Color(0xFF000000),
            canvasBottom = Color(0xFF000000),
            primary = Color(0xFFF8FAFC),
            secondary = Color(0xFF94A3B8),
            tertiary = Color(0xFF64748B),
            faint = Color(0xFF1F2937),
            surface = Color(0xFF0A0A0C),
            surfaceRaised = Color(0xFF121216),
            hairline = Color(0xFF1F2937),
            edge = Color(0xFF1F2937),
            glassTint = Color(0xFF0A0A0C),
            accent = Color(0xFF93C5FD),
            glowSecondary = Color(0xFFF8FAFC),
            softHighlight = Color(0xFF1F2937),
            softShadow = Color(0xFF000000),
            isLight = false,
        ),
    ),

    // v3.0.0 Theme 3: Ice Mist (Light Tactile Soft-3D / Neumorphic Frost)
    ICE_MIST(
        id = "ice_mist",
        label = "Ice Mist",
        tagline = "Light tactile ice-mist surfaces with deep navy ink",
        isGlowy = false,
        palette = AurisPalette(
            canvas = Color(0xFFE8F3FF),
            canvasBottom = Color(0xFFE8F3FF),
            primary = Color(0xFF0F172A),
            secondary = Color(0xFF64748B),
            tertiary = Color(0xFF64748B),
            faint = Color(0xFFCBD5E1),
            surface = Color(0xFFF4F9FF),
            surfaceRaised = Color(0xFFFFFFFF),
            hairline = Color(0xFFC8DCF2),
            edge = Color(0xFFC8DCF2),
            glassTint = Color(0xFFF4F9FF),
            accent = Color(0xFF3B82F6),
            glowSecondary = Color(0xFF60A5FA),
            softHighlight = Color(0xFFFFFFFF),
            softShadow = Color(0xFFC8DCF2),
            isLight = true,
        ),
    );

    companion object {
        val coreThemes: List<AurisPaletteTheme> = listOf(OBSIDIAN_BLUE, AMOLED_GHOST, ICE_MIST)

        fun byId(id: String?): AurisPaletteTheme = when (id) {
            AMOLED_GHOST.id -> AMOLED_GHOST
            ICE_MIST.id -> ICE_MIST
            else -> OBSIDIAN_BLUE
        }
    }
}

/**
 * Reactive palette tokens for AKARI v3.0.0. Reading any property inside a Composable
 * subscribes to [theme] and [animatedPalette], so switching themes animates smoothly.
 */
object AurisColors {
    var theme by mutableStateOf(AurisPaletteTheme.OBSIDIAN_BLUE)
    var animatedPalette by mutableStateOf<AurisPalette?>(null)
    var remoteAccentOverride by mutableStateOf<Color?>(null)
    var hasCustomWallpaper by mutableStateOf(false)

    private val activePalette: AurisPalette get() = animatedPalette ?: theme.palette

    val IsLight: Boolean get() = activePalette.isLight
    val IsGlowy: Boolean get() = false
    val IsNeonMidnight: Boolean get() = false
    val IsCoreSolidTheme: Boolean get() = true

    val Void: Color get() = activePalette.canvas
    val VoidBottom: Color get() = activePalette.canvasBottom
    val ScreenCanvas: Color get() = if (hasCustomWallpaper) Color.Transparent else activePalette.canvas
    val Surface: Color get() = activePalette.surface
    val SurfaceElevated: Color get() = activePalette.surfaceRaised
    val SurfaceCard: Color get() = activePalette.surfaceRaised
    val SoftHighlight: Color get() = activePalette.softHighlight
    val SoftShadow: Color get() = activePalette.softShadow

    val Ink: Color get() = activePalette.primary
    val InkSecondary: Color get() = activePalette.secondary
    val InkTertiary: Color get() = activePalette.tertiary
    val InkDim: Color get() = activePalette.faint

    val Hairline: Color get() = activePalette.hairline
    val HairlineStrong: Color get() = activePalette.edge

    val GlassFill: Color get() = activePalette.surface
    val GlassFillSubtle: Color get() = activePalette.surfaceRaised
    val GlassFillDark: Color get() = activePalette.surface
    val GlassRim: Color get() = activePalette.edge

    // Strict No-Red status tokens (amber + muted slate-blue)
    val WarningAmber: Color = Color(0xFFF59E0B)
    val WarningContainer: Color
        get() = if (activePalette.isLight) Color(0xFFFEF3C7) else Color(0xFF261D0A)
    val SlateMuted: Color = Color(0xFF64748B)

    // Theme-matched vibrant electric blue signal accent
    val Accent: Color get() = remoteAccentOverride ?: activePalette.accent
    val GlowSecondary: Color get() = activePalette.glowSecondary
    val NeedleRed: Color get() = remoteAccentOverride ?: activePalette.accent
}
