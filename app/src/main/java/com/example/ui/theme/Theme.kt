package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalLiquidGlass = staticCompositionLocalOf { true }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun AurisTheme(
    themeId: String = "neon_midnight",
    fontStyleId: String = "modern",
    liquidGlass: Boolean = true,
    reduceMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val activeTheme = AurisPaletteTheme.byId(themeId)
    val activeFont = AurisFontStyle.byId(fontStyleId)
    if (AurisColors.theme != activeTheme) {
        AurisColors.theme = activeTheme
    }
    if (AurisType.fontStyle != activeFont) {
        AurisType.fontStyle = activeFont
    }

    val colorScheme = darkColorScheme(
        primary = AurisColors.Accent,
        onPrimary = AurisColors.Void,
        secondary = AurisColors.InkSecondary,
        onSecondary = AurisColors.Void,
        tertiary = AurisColors.Accent,
        onTertiary = AurisColors.Void,
        background = AurisColors.Void,
        onBackground = AurisColors.Ink,
        surface = AurisColors.Surface,
        onSurface = AurisColors.Ink,
        surfaceVariant = AurisColors.SurfaceElevated,
        onSurfaceVariant = AurisColors.InkSecondary,
        outline = AurisColors.Hairline,
        outlineVariant = AurisColors.HairlineStrong,
        error = AurisColors.Accent,
        onError = AurisColors.Void,
    )

    CompositionLocalProvider(
        LocalLiquidGlass provides liquidGlass,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = aurisMaterialTypography(),
            content = content,
        )
    }
}
