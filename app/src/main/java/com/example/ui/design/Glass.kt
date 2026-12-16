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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AurisColors
import com.example.ui.theme.LocalLiquidGlass

/**
 * Elevated solid opaque surface container with subtle 1dp crisp border.
 * Keeps Build 1 Obsidian Blue (#131A26 / #223047) and AMOLED Ghost (#0A0A0C / #1F2937)
 * 100% opaque (alpha = 1f) with zero background bleed-through.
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
    val solidTheme = AurisColors.IsCoreSolidTheme || !liquid
    val surfaceTop = AurisColors.SurfaceElevated
    val surfaceBase = AurisColors.Surface
    val accent = AurisColors.Accent
    val secondaryGlow = AurisColors.GlowSecondary
    val primaryEdge = if (pinkLead) secondaryGlow else accent
    val secondaryEdge = if (pinkLead) accent else secondaryGlow

    val fillBrush: Brush = when {
        solidTheme -> SolidColor(
            if (frosted || darkBackdrop) surfaceBase.copy(alpha = 1f)
            else surfaceTop.copy(alpha = 1f),
        )
        glowy -> Brush.verticalGradient(
            listOf(
                surfaceTop.copy(alpha = 1f),
                surfaceBase.copy(alpha = 1f),
            ),
        )
        else -> SolidColor(surfaceBase.copy(alpha = 1f))
    }

    val rimBrush: Brush = when {
        solidTheme -> SolidColor(AurisColors.Hairline)
        (glowy || neonBorder) && liquid -> Brush.linearGradient(
            listOf(
                primaryEdge.copy(alpha = if (neonBorder) 0.85f else 0.65f),
                AurisColors.HairlineStrong,
                secondaryEdge.copy(alpha = if (neonBorder) 0.80f else 0.60f),
            ),
        )
        else -> SolidColor(AurisColors.HairlineStrong)
    }

    val rimWidth: Dp = if (solidTheme) 1.dp else if (neonBorder && liquid) 1.25.dp else 1.dp

    val glowModifier = if (!solidTheme && (neonBorder || glowy) && liquid) {
        this.drawBehind {
            val spread = if (neonBorder) 8.dp.toPx() else 4.dp.toPx()
            val alpha = if (neonBorder) 0.20f else 0.10f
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
