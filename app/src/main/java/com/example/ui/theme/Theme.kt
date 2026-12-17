package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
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
    themeId: String = AurisPaletteTheme.ALYA_OBSIDIAN.id,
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

    val p = AlyaFrostSakuraPalette
    val targetAccent = AurisColors.remoteAccentOverride ?: p.accent

    val canvasTop by animateColorAsState(p.canvasTop, TransitionSpec, label = "theme_bg_top")
    val canvasMid by animateColorAsState(p.canvasMid, TransitionSpec, label = "theme_bg_mid")
    val canvasBottom by animateColorAsState(p.canvasBottom, TransitionSpec, label = "theme_bg_bottom")
    val background by animateColorAsState(p.canvas, TransitionSpec, label = "theme_bg")
    val cardSurface by animateColorAsState(p.surface, TransitionSpec, label = "theme_card_surface")
    val pillVariantSurface by animateColorAsState(p.surfaceVariant, TransitionSpec, label = "theme_variant_surface")
    val opaqueSheetSurface by animateColorAsState(p.surfaceRaised, TransitionSpec, label = "theme_opaque_surface")
    val softHighlight by animateColorAsState(p.softHighlight, TransitionSpec, label = "theme_soft_hi")
    val softShadow by animateColorAsState(p.softShadow, TransitionSpec, label = "theme_soft_sh")
    val primary by animateColorAsState(targetAccent, TransitionSpec, label = "theme_primary")
    val secondary by animateColorAsState(p.glowSecondary, TransitionSpec, label = "theme_secondary")
    val onBackground by animateColorAsState(p.primary, TransitionSpec, label = "theme_on_bg")
    val onSurface by animateColorAsState(p.primary, TransitionSpec, label = "theme_on_surface")
    val onSurfaceVariant by animateColorAsState(p.secondary, TransitionSpec, label = "theme_on_surface_variant")
    val tertiaryText by animateColorAsState(p.tertiary, TransitionSpec, label = "theme_tertiary")
    val faint by animateColorAsState(p.faint, TransitionSpec, label = "theme_faint")
    val outline by animateColorAsState(p.hairline, TransitionSpec, label = "theme_outline")
    val outlineVariant by animateColorAsState(p.edge, TransitionSpec, label = "theme_outline_variant")
    val primaryContainer by animateColorAsState(p.primaryContainer, TransitionSpec, label = "theme_primary_container")
    val onPrimaryContainer by animateColorAsState(p.onPrimaryContainer, TransitionSpec, label = "theme_on_primary_container")
    val errorColor by animateColorAsState(AurisColors.WarningAmber, TransitionSpec, label = "theme_error")
    val errorContainer by animateColorAsState(AurisColors.WarningContainer, TransitionSpec, label = "theme_error_container")
    val scrimColor by animateColorAsState(Color(0xCC050508), TransitionSpec, label = "theme_scrim")

    AurisColors.animatedPalette = AurisPalette(
        canvasTop = canvasTop,
        canvasMid = canvasMid,
        canvasBottom = canvasBottom,
        canvas = background,
        primary = onBackground,
        secondary = onSurfaceVariant,
        tertiary = tertiaryText,
        faint = faint,
        surface = cardSurface,
        surfaceVariant = pillVariantSurface,
        surfaceRaised = opaqueSheetSurface,
        hairline = outline,
        edge = outlineVariant,
        glassTint = cardSurface,
        accent = primary,
        glowSecondary = secondary,
        softHighlight = softHighlight,
        softShadow = softShadow,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        isLight = false,
    )

    val colorScheme = darkColorScheme(
        primary = primary,
        onPrimary = AurisColors.OnAlyaAccent,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = AurisColors.OnAlyaAccent,
        secondaryContainer = pillVariantSurface,
        onSecondaryContainer = onSurface,
        tertiary = AurisColors.AlyaFrostBlue,
        onTertiary = AurisColors.OnAlyaAccent,
        tertiaryContainer = pillVariantSurface,
        onTertiaryContainer = onSurface,
        background = background,
        onBackground = onBackground,
        surface = opaqueSheetSurface,
        onSurface = onSurface,
        surfaceVariant = pillVariantSurface,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = background,
        surfaceContainerLow = opaqueSheetSurface,
        surfaceContainer = opaqueSheetSurface,
        surfaceContainerHigh = opaqueSheetSurface,
        surfaceContainerHighest = opaqueSheetSurface,
        outline = outline,
        outlineVariant = outlineVariant,
        error = errorColor,
        onError = AurisColors.OnAlyaAccent,
        errorContainer = errorContainer,
        onErrorContainer = AurisColors.WarningAmber,
        scrim = scrimColor,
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
