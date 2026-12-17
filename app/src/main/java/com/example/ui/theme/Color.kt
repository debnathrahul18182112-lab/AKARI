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
    val surfaceRaised: Color,
    val hairline: Color,
    val edge: Color,
    val glassTint: Color,
    val accent: Color,
    val glowSecondary: Color = accent,
    val softHighlight: Color = Color(0x26FFFFFF),
    val softShadow: Color = Color(0xFF000000),
    val primaryContainer: Color = accent.copy(alpha = 0.22f),
    val onPrimaryContainer: Color = Color.White,
    val isLight: Boolean = false,
)

enum class AurisPaletteTheme(
    val id: String,
    val label: String,
    val tagline: String,
    val isGlowy: Boolean = false,
    val palette: AurisPalette,
) {
    // Phase 1 Default: Crimson (#D9122F, #4F0611 -> #1F0109 -> #000000)
    CRIMSON(
        id = "crimson",
        label = "Crimson",
        tagline = "Deep crimson glow over midnight velvet",
        palette = AurisPalette(
            canvasTop = Color(0xFF4F0611),
            canvasMid = Color(0xFF1F0109),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF140206),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFB8AEB0),
            tertiary = Color(0xFF8C8083),
            faint = Color(0xFF2B1C20),
            surface = Color(0x14FFFFFF), // Color.White.copy(alpha = 0.08f)
            surfaceRaised = Color(0xFF141012),
            hairline = Color(0x22FFFFFF),
            edge = Color(0x2EFFFFFF),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFFD9122F),
            glowSecondary = Color(0xFFFF4D67),
            softHighlight = Color(0x2EFFFFFF),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF3D0914),
            onPrimaryContainer = Color(0xFFFFD9DF),
        ),
    ),

    // Preset 2: Blue (#2563EB, #0A1F4F -> #040D24 -> #000000)
    BLUE(
        id = "blue",
        label = "Blue",
        tagline = "Cobalt deep sea gradient with electric blue accents",
        palette = AurisPalette(
            canvasTop = Color(0xFF0A1F4F),
            canvasMid = Color(0xFF040D24),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF050B18),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFB0BAC8),
            tertiary = Color(0xFF7D8A9C),
            faint = Color(0xFF1B2740),
            surface = Color(0x14FFFFFF),
            surfaceRaised = Color(0xFF10141C),
            hairline = Color(0x22FFFFFF),
            edge = Color(0x2EFFFFFF),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFF2563EB),
            glowSecondary = Color(0xFF60A5FA),
            softHighlight = Color(0x2EFFFFFF),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF132859),
            onPrimaryContainer = Color(0xFFDBEAFE),
        ),
    ),

    // Preset 3: Purple (#9333EA, #2D0A4F -> #140424 -> #000000)
    PURPLE(
        id = "purple",
        label = "Purple",
        tagline = "Royal ultraviolet depth with luminous violet accents",
        palette = AurisPalette(
            canvasTop = Color(0xFF2D0A4F),
            canvasMid = Color(0xFF140424),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF11051E),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFBEB0C8),
            tertiary = Color(0xFF8C7E98),
            faint = Color(0xFF2C1D3A),
            surface = Color(0x14FFFFFF),
            surfaceRaised = Color(0xFF15101A),
            hairline = Color(0x22FFFFFF),
            edge = Color(0x2EFFFFFF),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFF9333EA),
            glowSecondary = Color(0xFFC084FC),
            softHighlight = Color(0x2EFFFFFF),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF2F124D),
            onPrimaryContainer = Color(0xFFF3E8FF),
        ),
    ),

    // Preset 4: Green (#16A34A, #073B1E -> #031A0D -> #000000)
    GREEN(
        id = "green",
        label = "Green",
        tagline = "Emerald forest canopy with crisp mint highlights",
        palette = AurisPalette(
            canvasTop = Color(0xFF073B1E),
            canvasMid = Color(0xFF031A0D),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF04140B),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFB0C0B5),
            tertiary = Color(0xFF7D9184),
            faint = Color(0xFF183022),
            surface = Color(0x14FFFFFF),
            surfaceRaised = Color(0xFF0E1612),
            hairline = Color(0x22FFFFFF),
            edge = Color(0x2EFFFFFF),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFF16A34A),
            glowSecondary = Color(0xFF4ADE80),
            softHighlight = Color(0x2EFFFFFF),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF0B3A1E),
            onPrimaryContainer = Color(0xFFDCFCE7),
        ),
    ),

    // Preset 5: Orange (#EA580C, #4A1D05 -> #210C02 -> #000000)
    ORANGE(
        id = "orange",
        label = "Orange",
        tagline = "Warm burnt amber horizon with vibrant tangerine",
        palette = AurisPalette(
            canvasTop = Color(0xFF4A1D05),
            canvasMid = Color(0xFF210C02),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF170902),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFC4B3A9),
            tertiary = Color(0xFF948176),
            faint = Color(0xFF362116),
            surface = Color(0x14FFFFFF),
            surfaceRaised = Color(0xFF17120F),
            hairline = Color(0x22FFFFFF),
            edge = Color(0x2EFFFFFF),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFFEA580C),
            glowSecondary = Color(0xFFFB923C),
            softHighlight = Color(0x2EFFFFFF),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF471C06),
            onPrimaryContainer = Color(0xFFFFEDD5),
        ),
    ),

    // Preset 6: AMOLED Black (pure #000000 flat background with subtle 1dp #1F1F24 borders)
    AMOLED_BLACK(
        id = "amoled_black",
        label = "AMOLED Black",
        tagline = "True pitch black with crisp #1F1F24 hairline borders",
        palette = AurisPalette(
            canvasTop = Color(0xFF000000),
            canvasMid = Color(0xFF000000),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF000000),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFB8AEB0),
            tertiary = Color(0xFF7D787C),
            faint = Color(0xFF1F1F24),
            surface = Color(0x14FFFFFF),
            surfaceRaised = Color(0xFF121216),
            hairline = Color(0xFF1F1F24),
            edge = Color(0xFF1F1F24),
            glassTint = Color(0x14FFFFFF),
            accent = Color(0xFFD9122F),
            glowSecondary = Color(0xFFFFFFFF),
            softHighlight = Color(0xFF1F1F24),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF28080F),
            onPrimaryContainer = Color(0xFFFFFFFF),
        ),
    ),

    // Preset 7: AMOLED Ghost (pure #000000, #0A0A0C / #121216 cards, 1dp #1F2937 borders, white & ice-blue #93C5FD accents)
    AMOLED_GHOST(
        id = "amoled_ghost",
        label = "AMOLED Ghost",
        tagline = "Pure OLED black with #1F2937 borders and ice-blue accents",
        palette = AurisPalette(
            canvasTop = Color(0xFF000000),
            canvasMid = Color(0xFF000000),
            canvasBottom = Color(0xFF000000),
            canvas = Color(0xFF000000),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFCBD5E1),
            tertiary = Color(0xFF94A3B8),
            faint = Color(0xFF1F2937),
            surface = Color(0xFF0A0A0C),
            surfaceRaised = Color(0xFF121216),
            hairline = Color(0xFF1F2937),
            edge = Color(0xFF1F2937),
            glassTint = Color(0xFF0A0A0C),
            accent = Color(0xFF93C5FD),
            glowSecondary = Color(0xFFFFFFFF),
            softHighlight = Color(0xFF1F2937),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF121826),
            onPrimaryContainer = Color(0xFFDBEAFE),
        ),
    ),

    // Preset 8: Obsidian Blue (#0B0F17 background, #131A26 cards, #3B82F6 accent)
    OBSIDIAN_BLUE(
        id = "obsidian_blue",
        label = "Obsidian Blue",
        tagline = "Deep obsidian slate with crisp #3B82F6 blue accents",
        palette = AurisPalette(
            canvasTop = Color(0xFF0B0F17),
            canvasMid = Color(0xFF080C13),
            canvasBottom = Color(0xFF05080D),
            canvas = Color(0xFF0B0F17),
            primary = Color(0xFFFFFFFF),
            secondary = Color(0xFFB6C2D6),
            tertiary = Color(0xFF7D8DA6),
            faint = Color(0xFF1D2738),
            surface = Color(0xFF131A26),
            surfaceRaised = Color(0xFF172030),
            hairline = Color(0xFF232E42),
            edge = Color(0xFF2C3952),
            glassTint = Color(0xFF131A26),
            accent = Color(0xFF3B82F6),
            glowSecondary = Color(0xFF60A5FA),
            softHighlight = Color(0x2E93C5FD),
            softShadow = Color(0xFF000000),
            primaryContainer = Color(0xFF172554),
            onPrimaryContainer = Color(0xFFDBEAFE),
        ),
    );

    companion object {
        val coreThemes: List<AurisPaletteTheme> = listOf(
            CRIMSON,
            BLUE,
            PURPLE,
            GREEN,
            ORANGE,
            AMOLED_BLACK,
            AMOLED_GHOST,
            OBSIDIAN_BLUE,
        )

        fun byId(id: String?): AurisPaletteTheme = when (id) {
            BLUE.id -> BLUE
            PURPLE.id -> PURPLE
            GREEN.id -> GREEN
            ORANGE.id -> ORANGE
            AMOLED_BLACK.id -> AMOLED_BLACK
            AMOLED_GHOST.id -> AMOLED_GHOST
            OBSIDIAN_BLUE.id -> OBSIDIAN_BLUE
            else -> CRIMSON
        }
    }
}

/**
 * Built-in clean abstract/gradient wallpaper presets for AKARI Phase 1.
 */
enum class AurisWallpaperPreset(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val accentOrb: Color,
) {
    NONE(
        id = "none",
        label = "Theme Gradient",
        colors = listOf(Color(0xFF4F0611), Color(0xFF1F0109), Color(0xFF000000)),
        accentOrb = Color(0xFFD9122F),
    ),
    CRIMSON_SILK(
        id = "crimson_silk",
        label = "Crimson Silk",
        colors = listOf(Color(0xFF5A0716), Color(0xFF26030C), Color(0xFF050204)),
        accentOrb = Color(0xFFE11D48),
    ),
    DEEP_OCEAN(
        id = "deep_ocean",
        label = "Deep Ocean",
        colors = listOf(Color(0xFF0B2559), Color(0xFF071330), Color(0xFF02040A)),
        accentOrb = Color(0xFF3B82F6),
    ),
    AURORA_VIOLET(
        id = "aurora_violet",
        label = "Aurora Violet",
        colors = listOf(Color(0xFF3B0E63), Color(0xFF18052E), Color(0xFF040208)),
        accentOrb = Color(0xFFA855F7),
    ),
    EMERALD_MIST(
        id = "emerald_mist",
        label = "Emerald Mist",
        colors = listOf(Color(0xFF094726), Color(0xFF042012), Color(0xFF010603)),
        accentOrb = Color(0xFF22C55E),
    ),
    SOLAR_DUSK(
        id = "solar_dusk",
        label = "Solar Dusk",
        colors = listOf(Color(0xFF5C2306), Color(0xFF260E03), Color(0xFF060301)),
        accentOrb = Color(0xFFF97316),
    );

    companion object {
        fun byId(id: String?): AurisWallpaperPreset = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Reactive palette tokens for AKARI. Reading any property inside a Composable
 * subscribes to [theme] and [animatedPalette], so switching themes animates smoothly.
 */
object AurisColors {
    var theme by mutableStateOf(AurisPaletteTheme.CRIMSON)
    var animatedPalette by mutableStateOf<AurisPalette?>(null)
    var remoteAccentOverride by mutableStateOf<Color?>(null)
    var hasCustomWallpaper by mutableStateOf(false)

    private val activePalette: AurisPalette get() = animatedPalette ?: theme.palette

    val IsLight: Boolean get() = false
    val IsGlowy: Boolean get() = false
    val IsNeonMidnight: Boolean get() = false
    val IsCoreSolidTheme: Boolean get() = true

    val CanvasTop: Color get() = activePalette.canvasTop
    val CanvasMid: Color get() = activePalette.canvasMid
    val Void: Color get() = activePalette.canvas
    val VoidBottom: Color get() = activePalette.canvasBottom

    val BackgroundGradientColors: List<Color>
        get() = listOf(activePalette.canvasTop, activePalette.canvasMid, activePalette.canvasBottom)

    val BackgroundBrush: Brush
        get() = Brush.verticalGradient(BackgroundGradientColors)

    // Root renders the active gradient/wallpaper behind screens so cards float seamlessly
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
    val GlassFillSubtle: Color get() = activePalette.surfaceRaised
    val GlassFillDark: Color get() = activePalette.surfaceRaised
    val GlassRim: Color get() = activePalette.edge

    val WarningAmber: Color = Color(0xFFF59E0B)
    val WarningContainer: Color = Color(0xFF261D0A)
    val SlateMuted: Color = Color(0xFF94A3B8)

    val Accent: Color get() = remoteAccentOverride ?: activePalette.accent
    val GlowSecondary: Color get() = activePalette.glowSecondary
    val NeedleRed: Color get() = remoteAccentOverride ?: activePalette.accent
}
