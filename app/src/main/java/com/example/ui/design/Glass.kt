package com.example.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AurisColors
import com.example.ui.theme.LocalLiquidGlass

/**
 * Liquid Glass surface: translucent theme-tinted frosted glass with a luminous
 * specular sheen and crisp cyan-to-magenta neon gradient border when Glowy / Neon Midnight
 * themes are active.
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape,
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
    neonBorder: Boolean = false,
    pinkLead: Boolean = false,
): Modifier {
    val liquid = LocalLiquidGlass.current
    val glowy = AurisColors.IsGlowy
    val surfaceTop = AurisColors.SurfaceElevated
    val surfaceBase = AurisColors.Surface
    val canvasDeep = AurisColors.Void
    val accent = AurisColors.Accent
    val secondaryGlow = AurisColors.GlowSecondary
    val primaryEdge = if (pinkLead) secondaryGlow else accent
    val secondaryEdge = if (pinkLead) accent else secondaryGlow

    val fillBrush = when {
        !liquid -> Brush.verticalGradient(
            listOf(
                if (darkBackdrop) surfaceTop.copy(alpha = 0.94f) else surfaceTop.copy(alpha = 0.88f),
                if (darkBackdrop) surfaceBase.copy(alpha = 0.96f) else surfaceBase.copy(alpha = 0.90f),
            ),
        )
        glowy -> Brush.linearGradient(
            listOf(
                primaryEdge.copy(alpha = if (frosted) 0.22f else 0.12f),
                surfaceTop.copy(alpha = if (darkBackdrop) 0.82f else 0.72f),
                surfaceBase.copy(alpha = if (darkBackdrop) 0.88f else 0.78f),
                secondaryEdge.copy(alpha = if (frosted) 0.16f else 0.10f),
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
        (glowy || neonBorder) && liquid -> Brush.linearGradient(
            listOf(
                primaryEdge.copy(alpha = if (neonBorder) 0.92f else 0.76f),
                Color(0x66FFFFFF),
                secondaryEdge.copy(alpha = if (neonBorder) 0.88f else 0.68f),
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

    val rimWidth: Dp = when {
        neonBorder && liquid -> 1.35.dp
        glowy && liquid -> 1.05.dp
        else -> 0.75.dp
    }

    val glowModifier = if ((neonBorder || glowy) && liquid) {
        this.drawBehind {
            val spread = if (neonBorder) 8.dp.toPx() else 4.dp.toPx()
            val alpha = if (neonBorder) 0.22f else 0.10f
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(
                        primaryEdge.copy(alpha = alpha),
                        secondaryEdge.copy(alpha = alpha * 0.9f),
                    ),
                ),
                topLeft = Offset(-spread / 2f, -spread / 2f),
                size = Size(size.width + spread, size.height + spread),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            )
        }
    } else {
        this
    }

    return glowModifier
        .clip(shape)
        .background(fillBrush, shape)
        .border(rimWidth, rimBrush, shape)
}
