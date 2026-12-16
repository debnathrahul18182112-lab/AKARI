package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalLiquidGlass = staticCompositionLocalOf { true }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

private val TransitionSpec = tween<Color>(durationMillis = 320)

@Composable
fun AurisTheme(
    themeId: String = AurisPaletteTheme.OBSIDIAN_BLUE.id,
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

    val p = activeTheme.palette
    val isAmoled = activeTheme == AurisPaletteTheme.AMOLED_GHOST
    val isLight = p.isLight
    val targetAccent = AurisColors.remoteAccentOverride ?: p.accent

    val background by animateColorAsState(p.canvas, TransitionSpec, label = "theme_bg")
    val canvasBottom by animateColorAsState(p.canvasBottom, TransitionSpec, label = "theme_bg_bottom")
    val surface by animateColorAsState(p.surface, TransitionSpec, label = "theme_surface")
    val surfaceHigh by animateColorAsState(p.surfaceRaised, TransitionSpec, label = "theme_surface_high")
    val softHighlight by animateColorAsState(p.softHighlight, TransitionSpec, label = "theme_soft_hi")
    val softShadow by animateColorAsState(p.softShadow, TransitionSpec, label = "theme_soft_sh")
    val primary by animateColorAsState(targetAccent, TransitionSpec, label = "theme_primary")
    val onPrimary by animateColorAsState(
        if (isAmoled) Color(0xFF000000) else Color(0xFFFFFFFF),
        TransitionSpec,
        label = "theme_on_primary",
    )
    val secondary by animateColorAsState(p.glowSecondary, TransitionSpec, label = "theme_secondary")
    val onSecondary by animateColorAsState(
        if (isLight) Color(0xFFFFFFFF) else Color(0xFF0B0F17),
        TransitionSpec,
        label = "theme_on_secondary",
    )
    val onBackground by animateColorAsState(p.primary, TransitionSpec, label = "theme_on_bg")
    val onSurface by animateColorAsState(p.primary, TransitionSpec, label = "theme_on_surface")
    val onSurfaceVariant by animateColorAsState(p.secondary, TransitionSpec, label = "theme_on_surface_variant")
    val tertiaryText by animateColorAsState(p.tertiary, TransitionSpec, label = "theme_tertiary")
    val faint by animateColorAsState(p.faint, TransitionSpec, label = "theme_faint")
    val outline by animateColorAsState(p.hairline, TransitionSpec, label = "theme_outline")
    val outlineVariant by animateColorAsState(p.edge, TransitionSpec, label = "theme_outline_variant")
    val primaryContainer by animateColorAsState(
        when {
            isLight -> Color(0xFFDBEAFE)
            isAmoled -> Color(0xFF162032)
            else -> Color(0xFF172554)
        },
        TransitionSpec,
        label = "theme_primary_container",
    )
    val onPrimaryContainer by animateColorAsState(
        if (isLight) Color(0xFF1E3A8A) else Color(0xFFDBEAFE),
        TransitionSpec,
        label = "theme_on_primary_container",
    )
    val secondaryContainer by animateColorAsState(p.surfaceRaised, TransitionSpec, label = "theme_secondary_container")
    val onSecondaryContainer by animateColorAsState(p.primary, TransitionSpec, label = "theme_on_secondary_container")
    // Strict No-Red Rule: amber & slate-blue only
    val errorColor by animateColorAsState(AurisColors.WarningAmber, TransitionSpec, label = "theme_error")
    val onErrorColor by animateColorAsState(Color(0xFF0B0F17), TransitionSpec, label = "theme_on_error")
    val errorContainer by animateColorAsState(
        if (isLight) Color(0xFFFEF3C7) else Color(0xFF261D0A),
        TransitionSpec,
        label = "theme_error_container",
    )
    val onErrorContainer by animateColorAsState(
        if (isLight) Color(0xFF92400E) else AurisColors.WarningAmber,
        TransitionSpec,
        label = "theme_on_error_container",
    )
    val scrimColor by animateColorAsState(
        if (isLight) Color(0x880F172A) else Color(0xCC000000),
        TransitionSpec,
        label = "theme_scrim",
    )

    AurisColors.animatedPalette = AurisPalette(
        canvas = background,
        canvasBottom = canvasBottom,
        primary = onBackground,
        secondary = onSurfaceVariant,
        tertiary = tertiaryText,
        faint = faint,
        surface = surface,
        surfaceRaised = surfaceHigh,
        hairline = outline,
        edge = outlineVariant,
        glassTint = surface,
        accent = primary,
        glowSecondary = secondary,
        softHighlight = softHighlight,
        softShadow = softShadow,
        isLight = isLight,
    )

    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = surfaceHigh,
            onTertiaryContainer = onSurface,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHigh,
            outline = outline,
            outlineVariant = outlineVariant,
            error = errorColor,
            onError = onErrorColor,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            scrim = scrimColor,
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = surfaceHigh,
            onTertiaryContainer = onSurface,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHigh,
            outline = outline,
            outlineVariant = outlineVariant,
            error = errorColor,
            onError = onErrorColor,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            scrim = scrimColor,
        )
    }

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
