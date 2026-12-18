package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure Compose Liquid Glass primitives for Alya Beat Special Edition (v4.1.1):
 * - Crisp Deep Midnight Slate (#0E172E at 88%-92% alpha) surface fills
 * - Diagonal luminous frost-cyan (#7DD3FC at 16%-22% alpha) specular rim border
 * - High-opacity (94%+) midnight-slate dock variant with zero text bleed-through
 * - Solid #0E162B opaque modal sheet top-rim highlight
 */
object LiquidGlassTokens {
    val FillBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0E172E).copy(alpha = 0.88f),
            Color(0xFF0B1328).copy(alpha = 0.90f),
            Color(0xFF060B1A).copy(alpha = 0.92f),
        ),
    )

    val DockOpaqueBaseBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0E172E).copy(alpha = 0.94f),
            Color(0xFF09132B).copy(alpha = 0.96f),
            Color(0xFF040711).copy(alpha = 0.98f),
        ),
    )

    val DockTopSpecularBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.14f),
            Color.Transparent,
            Color.Transparent,
        ),
    )

    val SpecularRimBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.16f),
            Color(0xFF7DD3FC).copy(alpha = 0.16f),
        ),
    )

    val DockRimBrush: Brush = SpecularRimBrush

    val ActiveRimBrush: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.56f),
            Color.White.copy(alpha = 0.36f),
            Color(0xFF38BDF8).copy(alpha = 0.38f),
        ),
    )

    val LavenderBadgeFill: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0x3E7DD3FC),
            Color(0x2838BDF8),
            Color(0x18BAE6FD),
        ),
    )

    val LavenderBadgeRim: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.24f),
            Color(0xFF38BDF8).copy(alpha = 0.18f),
        ),
    )

    val OpaqueSheetTopRimBrush: Brush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF7DD3FC).copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.14f),
            Color.Transparent,
        ),
    )

    val SpecularBorderStroke: BorderStroke = BorderStroke(1.dp, SpecularRimBrush)
}

fun Modifier.liquidGlass(
    shape: Shape = CircleShape,
    borderWidth: Dp = 1.dp,
    highOpacityDock: Boolean = false,
    activeRim: Boolean = false,
): Modifier {
    val rim = if (activeRim) LiquidGlassTokens.ActiveRimBrush else LiquidGlassTokens.SpecularRimBrush
    return if (highOpacityDock) {
        this
            .clip(shape)
            .background(brush = LiquidGlassTokens.DockOpaqueBaseBrush, shape = shape)
            .background(brush = LiquidGlassTokens.DockTopSpecularBrush, shape = shape)
            .border(width = borderWidth, brush = rim, shape = shape)
    } else {
        this
            .clip(shape)
            .background(brush = LiquidGlassTokens.FillBrush, shape = shape)
            .border(width = borderWidth, brush = rim, shape = shape)
    }
}

fun Modifier.opaqueSheetRim(
    shape: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    borderWidth: Dp = 1.dp,
): Modifier = this
    .clip(shape)
    .background(color = AurisColors.OpaqueSheet, shape = shape)
    .border(width = borderWidth, brush = LiquidGlassTokens.OpaqueSheetTopRimBrush, shape = shape)

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    highOpacityDock: Boolean = false,
    activeRim: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        border = if (activeRim) BorderStroke(1.dp, LiquidGlassTokens.ActiveRimBrush) else LiquidGlassTokens.SpecularBorderStroke,
    ) {
        Box(
            modifier = Modifier.then(
                if (highOpacityDock) {
                    Modifier
                        .background(brush = LiquidGlassTokens.DockOpaqueBaseBrush, shape = shape)
                        .background(brush = LiquidGlassTokens.DockTopSpecularBrush, shape = shape)
                } else {
                    Modifier.background(brush = LiquidGlassTokens.FillBrush, shape = shape)
                },
            ),
            content = content,
        )
    }
}
