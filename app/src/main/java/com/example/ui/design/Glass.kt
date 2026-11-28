package com.example.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AurisColors
import com.example.ui.theme.LocalLiquidGlass

/**
 * Liquid Glass surface: translucent theme-tinted glass with a subtle diagonal specular
 * sheen and crisp luminous accent-kissed hairline rim. Automatically illuminates with
 * dual-accent neon rim bloom when any Glowy Theme is active.
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape,
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
): Modifier {
    val liquid = LocalLiquidGlass.current
    val glowy = AurisColors.IsGlowy
    val surfaceTop = AurisColors.SurfaceElevated
    val surfaceBase = AurisColors.Surface
    val canvasDeep = AurisColors.Void
    val accent = AurisColors.Accent
    val secondaryGlow = AurisColors.GlowSecondary

    val fillBrush = when {
        !liquid -> Brush.verticalGradient(
            listOf(
                if (darkBackdrop) surfaceTop.copy(alpha = 0.94f) else surfaceTop.copy(alpha = 0.88f),
                if (darkBackdrop) surfaceBase.copy(alpha = 0.96f) else surfaceBase.copy(alpha = 0.90f),
            ),
        )
        glowy -> Brush.linearGradient(
            listOf(
                accent.copy(alpha = if (frosted) 0.22f else 0.14f),
                surfaceTop.copy(alpha = 0.78f),
                surfaceBase.copy(alpha = 0.84f),
                secondaryGlow.copy(alpha = 0.12f),
            ),
        )
        frosted -> Brush.linearGradient(
            listOf(
                surfaceTop.copy(alpha = 0.86f),
                accent.copy(alpha = 0.14f),
                surfaceBase.copy(alpha = 0.84f),
            ),
        )
        darkBackdrop -> Brush.verticalGradient(
            listOf(
                surfaceTop.copy(alpha = 0.82f),
                surfaceBase.copy(alpha = 0.88f),
                canvasDeep.copy(alpha = 0.90f),
            ),
        )
        else -> Brush.linearGradient(
            listOf(
                surfaceTop.copy(alpha = 0.56f),
                accent.copy(alpha = 0.10f),
                surfaceBase.copy(alpha = 0.64f),
            ),
        )
    }

    val rimBrush = when {
        glowy && liquid -> Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.78f),
                Color(0x55FFFFFF),
                secondaryGlow.copy(alpha = 0.58f),
                accent.copy(alpha = 0.30f),
            ),
        )
        liquid -> Brush.verticalGradient(
            listOf(
                if (frosted) accent.copy(alpha = 0.45f) else Color(0x4AFFFFFF),
                accent.copy(alpha = 0.16f),
                AurisColors.Hairline,
            ),
        )
        else -> Brush.verticalGradient(
            listOf(AurisColors.HairlineStrong, AurisColors.Hairline),
        )
    }

    val rimWidth = if (glowy && liquid) 1.15.dp else 0.75.dp

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(rimWidth, rimBrush, shape)
}
