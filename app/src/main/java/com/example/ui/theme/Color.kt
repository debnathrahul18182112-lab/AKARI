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
    // Build 1 Default Theme: Obsidian Blue (100% solid dark navy + electric blue accent)
    OBSIDIAN_BLUE(
        id = "obsidian_blue",
        label = "Obsidian Blue",
        tagline = "Obsidian navy surfaces with crisp blue highlights",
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
        ),
    ),

    // Build 1 Second Theme: AMOLED Ghost (true pitch black + ice-blue & crisp white)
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
        ),
    ),

    // Legacy / wallpaper-matched palettes (zero red/crimson anywhere)
    NEON_MIDNIGHT(
        id = "neon_midnight",
        label = "Neon Midnight",
        tagline = "Midnight navy, electric cyan & violet",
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
            glassTint = Color(0xFF0F1638),
            accent = Color(0xFF2EE6D6),
            glowSecondary = Color(0xFF9B5CFF),
        ),
    ),
    AURORA(
        id = "aurora",
        label = "Aurora",
        tagline = "Iridescent teal & sky glow",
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
            glassTint = Color(0xFF112D40),
            accent = Color(0xFF2EE6D6),
            glowSecondary = Color(0xFF38BDF8),
        ),
    ),
    SAKURA(
        id = "sakura",
        label = "Sakura",
        tagline = "Plum twilight & orchid",
        palette = AurisPalette(
            canvas = Color(0xFF1B132B),
            canvasBottom = Color(0xFF24193B),
            primary = Color(0xFFF5F2FF),
            secondary = Color(0xFFC8B0D8),
            tertiary = Color(0xFF8D6F9A),
            faint = Color(0xFF473354),
            surface = Color(0xFF251B3D),
            surfaceRaised = Color(0xFF332552),
            hairline = Color(0x26C084FC),
            edge = Color(0x47C084FC),
            glassTint = Color(0xFF251B3D),
            accent = Color(0xFFC084FC),
            glowSecondary = Color(0xFF60A5FA),
        ),
    ),
    SUNSET(
        id = "sunset",
        label = "Amber Dusk",
        tagline = "Warm amber & golden twilight",
        palette = AurisPalette(
            canvas = Color(0xFF17130B),
            canvasBottom = Color(0xFF211B0F),
            primary = Color(0xFFFFFAF0),
            secondary = Color(0xFFD6C4A6),
            tertiary = Color(0xFF9E8B68),
            faint = Color(0xFF4D4028),
            surface = Color(0xFF241D11),
            surfaceRaised = Color(0xFF332918),
            hairline = Color(0xFF4D4028),
            edge = Color(0xFF4D4028),
            glassTint = Color(0xFF241D11),
            accent = Color(0xFFF59E0B),
            glowSecondary = Color(0xFFFBBF24),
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
            glassTint = Color(0xFF211B52),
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
            glassTint = Color(0xFF143066),
            accent = Color(0xFF38BDF8),
            glowSecondary = Color(0xFF2DD4BF),
        ),
    ),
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
            glassTint = Color(0xFF0A172B),
            accent = Color(0xFF00F5FF),
            glowSecondary = Color(0xFF8B5CF6),
        ),
    ),
    HYPER_PINK(
        id = "hyper_pink",
        label = "Hyper Violet",
        tagline = "Luminous iris & neon indigo",
        isGlowy = true,
        palette = AurisPalette(
            canvas = Color(0xFF0D081F),
            canvasBottom = Color(0xFF170F33),
            primary = Color(0xFFF5F3FF),
            secondary = Color(0xFFC4B5FD),
            tertiary = Color(0xFF8B5CF6),
            faint = Color(0xFF312259),
            surface = Color(0xFF161030),
            surfaceRaised = Color(0xFF211847),
            hairline = Color(0x3D8B5CF6),
            edge = Color(0x808B5CF6),
            glassTint = Color(0xFF161030),
            accent = Color(0xFFA78BFA),
            glowSecondary = Color(0xFF60A5FA),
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
            glassTint = Color(0xFF08241E),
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
            glassTint = Color(0xFF261608),
            accent = Color(0xFFFFC83D),
            glowSecondary = Color(0xFFF59E0B),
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
            glassTint = Color(0xFF140D33),
            accent = Color(0xFFD966FF),
            glowSecondary = Color(0xFF38BDF8),
        ),
    );

    companion object {
        val coreThemes: List<AurisPaletteTheme> = listOf(OBSIDIAN_BLUE, AMOLED_GHOST)

        fun byId(id: String?): AurisPaletteTheme = when (id) {
            AMOLED_GHOST.id -> AMOLED_GHOST
            OBSIDIAN_BLUE.id -> OBSIDIAN_BLUE
            else -> entries.firstOrNull { it.id == id } ?: OBSIDIAN_BLUE
        }
    }
}

/**
 * Reactive palette tokens for AKARI. Reading any property inside a Composable
 * subscribes to [theme] and [animatedPalette], so switching themes animates smoothly.
 */
object AurisColors {
    var theme by mutableStateOf(AurisPaletteTheme.OBSIDIAN_BLUE)
    var animatedPalette by mutableStateOf<AurisPalette?>(null)
    var remoteAccentOverride by mutableStateOf<Color?>(null)
    var hasCustomWallpaper by mutableStateOf(false)

    private val activePalette: AurisPalette get() = animatedPalette ?: theme.palette

    val IsGlowy: Boolean get() = theme.isGlowy
    val IsNeonMidnight: Boolean get() = theme == AurisPaletteTheme.NEON_MIDNIGHT
    val IsCoreSolidTheme: Boolean
        get() = theme == AurisPaletteTheme.OBSIDIAN_BLUE || theme == AurisPaletteTheme.AMOLED_GHOST

    val Void: Color get() = activePalette.canvas
    val VoidBottom: Color get() = activePalette.canvasBottom
    val ScreenCanvas: Color get() = if (hasCustomWallpaper || IsGlowy) Color.Transparent else activePalette.canvas
    val Surface: Color get() = activePalette.surface
    val SurfaceElevated: Color get() = activePalette.surfaceRaised
    val SurfaceCard: Color get() = activePalette.surfaceRaised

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
    val WarningContainer: Color = Color(0xFF261D0A)
    val SlateMuted: Color = Color(0xFF64748B)

    // Theme-matched vibrant signal accent
    val Accent: Color get() = remoteAccentOverride ?: activePalette.accent
    val GlowSecondary: Color get() = activePalette.glowSecondary
    val NeedleRed: Color get() = remoteAccentOverride ?: activePalette.accent
}
