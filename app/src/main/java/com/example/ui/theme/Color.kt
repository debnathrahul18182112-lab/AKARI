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
    val canvasBottom: Color = canvas,
)

enum class AurisPaletteTheme(
    val id: String,
    val label: String,
    val tagline: String,
    val isGlowy: Boolean = false,
    val palette: AurisPalette,
) {
    // v2.7.0 Default Signature Theme: Neon Midnight (deep midnight navy + electric cyan & hot pink glassmorphism)
    NEON_MIDNIGHT(
        id = "neon_midnight",
        label = "Neon Midnight",
        tagline = "Midnight navy, electric cyan & hot pink glass",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF090D24),
            canvasBottom = Color(0xFF11163A),
            primary = Color(0xFFF6FAFF),
            secondary = Color(0xFFA8B9E0),
            tertiary = Color(0xFF6B7EB0),
            faint = Color(0xFF283566),
            surface = Color(0xFF0F1638),
            surfaceRaised = Color(0xFF17204D),
            hairline = Color(0x382EE6D6),
            edge = Color(0x882EE6D6),
            glassTint = Color(0x8810183D),
            accent = Color(0xFF2EE6D6),
            glowSecondary = Color(0xFFFF4FD8),
        ),
    ),
    AURORA(
        id = "aurora",
        label = "Aurora",
        tagline = "Iridescent teal & mint glow",
        palette = AurisPalette(
            canvas = Color(0xFF0B1F2E),
            canvasBottom = Color(0xFF0E2A3D),
            primary = Color(0xFFF0FBFF),
            secondary = Color(0xFF9BCAD8),
            tertiary = Color(0xFF5D92A6),
            faint = Color(0xFF284F63),
            surface = Color(0xFF112D40),
            surfaceRaised = Color(0xFF183D54),
            hairline = Color(0x267EE8FA),
            edge = Color(0x477EE8FA),
            glassTint = Color(0x660B2436),
            accent = Color(0xFF2EE6D6),
            glowSecondary = Color(0xFF38BDF8),
        ),
    ),
    SAKURA(
        id = "sakura",
        label = "Sakura",
        tagline = "Plum twilight & rose pink",
        palette = AurisPalette(
            canvas = Color(0xFF24132B),
            canvasBottom = Color(0xFF31193B),
            primary = Color(0xFFFFF2F8),
            secondary = Color(0xFFD8B0CC),
            tertiary = Color(0xFF9A6F90),
            faint = Color(0xFF543352),
            surface = Color(0xFF331B3D),
            surfaceRaised = Color(0xFF452552),
            hairline = Color(0x26FF9ECF),
            edge = Color(0x47FF9ECF),
            glassTint = Color(0x662B1433),
            accent = Color(0xFFFF6B9D),
            glowSecondary = Color(0xFFC084FC),
        ),
    ),
    SUNSET(
        id = "sunset",
        label = "Sunset",
        tagline = "Warm crimson & coral dusk",
        palette = AurisPalette(
            canvas = Color(0xFF2A1418),
            canvasBottom = Color(0xFF3A1B21),
            primary = Color(0xFFFFF4EE),
            secondary = Color(0xFFE0B4A6),
            tertiary = Color(0xFFA67468),
            faint = Color(0xFF5C3530),
            surface = Color(0xFF3C1C22),
            surfaceRaised = Color(0xFF52272F),
            hairline = Color(0x26FFAD85),
            edge = Color(0x47FFAD85),
            glassTint = Color(0x6633151B),
            accent = Color(0xFFFF7A45),
            glowSecondary = Color(0xFFFF3D6E),
        ),
    ),
    VIOLET(
        id = "violet",
        label = "Violet",
        tagline = "Synthwave indigo & orchid",
        palette = AurisPalette(
            canvas = Color(0xFF161238),
            canvasBottom = Color(0xFF221B54),
            primary = Color(0xFFF5F3FF),
            secondary = Color(0xFFB7B2EA),
            tertiary = Color(0xFF7B74BA),
            faint = Color(0xFF3D3678),
            surface = Color(0xFF211B52),
            surfaceRaised = Color(0xFF2F276E),
            hairline = Color(0x26C99BFF),
            edge = Color(0x47C99BFF),
            glassTint = Color(0x661B1545),
            accent = Color(0xFFC05CFF),
            glowSecondary = Color(0xFF60A5FA),
        ),
    ),
    OCEAN(
        id = "ocean",
        label = "Ocean",
        tagline = "Sapphire lagoon & sky aqua",
        palette = AurisPalette(
            canvas = Color(0xFF0D2149),
            canvasBottom = Color(0xFF132E63),
            primary = Color(0xFFF0F8FF),
            secondary = Color(0xFF9EC3EB),
            tertiary = Color(0xFF628BC0),
            faint = Color(0xFF2A4C7D),
            surface = Color(0xFF143066),
            surfaceRaised = Color(0xFF1C4182),
            hairline = Color(0x267DD3FC),
            edge = Color(0x477DD3FC),
            glassTint = Color(0x660F2754),
            accent = Color(0xFF38BDF8),
            glowSecondary = Color(0xFF2DD4BF),
        ),
    ),
    // Glowy luminous themes with ambient dual-orb halos & neon rim bloom
    NEON_GLOW(
        id = "neon_glow",
        label = "Neon Glow",
        tagline = "Electric cyan & ultraviolet halo",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF050B18),
            canvasBottom = Color(0xFF0B152C),
            primary = Color(0xFFF2FDFF),
            secondary = Color(0xFF9CE8FF),
            tertiary = Color(0xFF53A8C8),
            faint = Color(0xFF1C3F59),
            surface = Color(0xFF0A172B),
            surfaceRaised = Color(0xFF102542),
            hairline = Color(0x3D00F5FF),
            edge = Color(0x8000F5FF),
            glassTint = Color(0x73061629),
            accent = Color(0xFF00F5FF),
            glowSecondary = Color(0xFF8B5CF6),
        ),
    ),
    HYPER_PINK(
        id = "hyper_pink",
        label = "Hyper Pink",
        tagline = "Luminous magenta & neon violet",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF12061A),
            canvasBottom = Color(0xFF1E0B2B),
            primary = Color(0xFFFFF2FA),
            secondary = Color(0xFFFFAFDC),
            tertiary = Color(0xFFB5669A),
            faint = Color(0xFF4A1D42),
            surface = Color(0xFF1E0B2B),
            surfaceRaised = Color(0xFF2E1242),
            hairline = Color(0x3DFF2E9F),
            edge = Color(0x80FF2E9F),
            glassTint = Color(0x731C0829),
            accent = Color(0xFFFF2E9F),
            glowSecondary = Color(0xFF9B5CFF),
        ),
    ),
    EMERALD_GLOW(
        id = "emerald_glow",
        label = "Emerald Glow",
        tagline = "Bioluminescent mint & cyber jade",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF041411),
            canvasBottom = Color(0xFF07211C),
            primary = Color(0xFFF0FFF9),
            secondary = Color(0xFF9AF5D4),
            tertiary = Color(0xFF4CA88B),
            faint = Color(0xFF184A3C),
            surface = Color(0xFF08241E),
            surfaceRaised = Color(0xFF0E362D),
            hairline = Color(0x3D00FFA3),
            edge = Color(0x8000FFA3),
            glassTint = Color(0x7305211B),
            accent = Color(0xFF00FFA3),
            glowSecondary = Color(0xFF00D4FF),
        ),
    ),
    SOLAR_HALO(
        id = "solar_halo",
        label = "Solar Halo",
        tagline = "Molten gold & amber radiance",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF170D05),
            canvasBottom = Color(0xFF241508),
            primary = Color(0xFFFFFAF0),
            secondary = Color(0xFFFFD494),
            tertiary = Color(0xFFB88446),
            faint = Color(0xFF4F3114),
            surface = Color(0xFF261608),
            surfaceRaised = Color(0xFF38210C),
            hairline = Color(0x3DFFC83D),
            edge = Color(0x80FFC83D),
            glassTint = Color(0x73241306),
            accent = Color(0xFFFFC83D),
            glowSecondary = Color(0xFFFF5E3A),
        ),
    ),
    COSMIC_AURA(
        id = "cosmic_aura",
        label = "Cosmic Aura",
        tagline = "Ultraviolet prism & neon lilac",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF0B071E),
            canvasBottom = Color(0xFF150E36),
            primary = Color(0xFFF8F4FF),
            secondary = Color(0xFFDAB8FF),
            tertiary = Color(0xFF8C6BB8),
            faint = Color(0xFF36215E),
            surface = Color(0xFF140D33),
            surfaceRaised = Color(0xFF20164D),
            hairline = Color(0x3DD966FF),
            edge = Color(0x80D966FF),
            glassTint = Color(0x73120A30),
            accent = Color(0xFFD966FF),
            glowSecondary = Color(0xFF38BDF8),
        ),
    );

    companion object {
        fun byId(id: String?): AurisPaletteTheme = entries.firstOrNull { it.id == id } ?: NEON_MIDNIGHT
    }
}

/**
 * Reactive palette tokens for AKARI. Reading any property inside a Composable
 * subscribes to [theme], so switching themes updates the entire app immediately.
 */
object AurisColors {
    var theme by mutableStateOf(AurisPaletteTheme.NEON_MIDNIGHT)
    var remoteAccentOverride by mutableStateOf<Color?>(null)
    var hasCustomWallpaper by mutableStateOf(false)

    val IsGlowy: Boolean get() = theme.isGlowy
    val IsNeonMidnight: Boolean get() = theme == AurisPaletteTheme.NEON_MIDNIGHT
    val Void: Color get() = theme.palette.canvas
    val VoidBottom: Color get() = theme.palette.canvasBottom
    val ScreenCanvas: Color get() = if (hasCustomWallpaper || IsGlowy) Color.Transparent else theme.palette.canvas
    val Surface: Color get() = theme.palette.surface
    val SurfaceElevated: Color get() = theme.palette.surfaceRaised
    val SurfaceCard: Color get() = theme.palette.surfaceRaised

    val Ink: Color get() = theme.palette.primary
    val InkSecondary: Color get() = theme.palette.secondary
    val InkTertiary: Color get() = theme.palette.tertiary
    val InkDim: Color get() = theme.palette.faint

    val Hairline: Color get() = theme.palette.hairline
    val HairlineStrong: Color get() = theme.palette.edge

    val GlassFill: Color get() = theme.palette.glassTint
    val GlassFillSubtle: Color get() = theme.palette.hairline
    val GlassFillDark: Color get() = theme.palette.surface.copy(alpha = 0.88f)
    val GlassRim: Color get() = theme.palette.edge

    // Theme-matched vibrant signal accent (optionally live-updated via akari-remote.json)
    val Accent: Color get() = remoteAccentOverride ?: theme.palette.accent
    val GlowSecondary: Color get() = theme.palette.glowSecondary
    val NeedleRed: Color get() = remoteAccentOverride ?: theme.palette.accent
}
