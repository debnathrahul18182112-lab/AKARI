package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val AurisColorScheme = darkColorScheme(
    primary = AurisColors.Ink,
    onPrimary = AurisColors.Void,
    secondary = AurisColors.InkSecondary,
    onSecondary = AurisColors.Void,
    tertiary = AurisColors.NeedleRed,
    onTertiary = AurisColors.Ink,
    background = AurisColors.Void,
    onBackground = AurisColors.Ink,
    surface = AurisColors.Surface,
    onSurface = AurisColors.Ink,
    surfaceVariant = AurisColors.SurfaceElevated,
    onSurfaceVariant = AurisColors.InkSecondary,
    outline = AurisColors.Hairline,
    outlineVariant = AurisColors.HairlineStrong,
    error = AurisColors.NeedleRed,
    onError = AurisColors.Ink,
)

val LocalLiquidGlass = staticCompositionLocalOf { true }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun AurisTheme(
    liquidGlass: Boolean = true,
    reduceMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalLiquidGlass provides liquidGlass,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = AurisColorScheme,
            typography = AurisMaterialTypography,
            content = content,
        )
    }
}
