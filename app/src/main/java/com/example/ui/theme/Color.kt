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
)

enum class AurisPaletteTheme(
    val id: String,
    val label: String,
    val tagline: String,
    val palette: AurisPalette,
) {
    AURORA(
        id = "aurora",
        label = "Aurora",
        tagline = "Iridescent teal & mint glow",
        palette = AurisPalette(
            canvas = Color(0xFF0B1F2E),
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
        ),
    ),
    SAKURA(
        id = "sakura",
        label = "Sakura",
        tagline = "Plum twilight & rose pink",
        palette = AurisPalette(
            canvas = Color(0xFF24132B),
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
        ),
    ),
    SUNSET(
        id = "sunset",
        label = "Sunset",
        tagline = "Warm crimson & coral dusk",
        palette = AurisPalette(
            canvas = Color(0xFF2A1418),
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
        ),
    ),
    VIOLET(
        id = "violet",
        label = "Violet",
        tagline = "Synthwave indigo & orchid",
        palette = AurisPalette(
            canvas = Color(0xFF161238),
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
        ),
    ),
    OCEAN(
        id = "ocean",
        label = "Ocean",
        tagline = "Sapphire lagoon & sky aqua",
        palette = AurisPalette(
            canvas = Color(0xFF0D2149),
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
        ),
    );

    companion object {
        fun byId(id: String?): AurisPaletteTheme = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

/**
 * Reactive palette tokens for Auris. Reading any property inside a Composable
 * subscribes to [theme], so switching themes updates the entire app immediately.
 */
object AurisColors {
    var theme by mutableStateOf(AurisPaletteTheme.AURORA)

    val Void: Color get() = theme.palette.canvas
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

    // Theme-matched vibrant signal accent (used on ClockDial hand, badges, highlights)
    val Accent: Color get() = theme.palette.accent
    val NeedleRed: Color get() = theme.palette.accent
}
