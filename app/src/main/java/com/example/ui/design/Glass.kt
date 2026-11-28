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
 * sheen and crisp luminous accent-kissed hairline rim. Falls back to clean matte glass
 * when the user switches to Simple Glass in Settings.
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape,
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
): Modifier {
    val liquid = LocalLiquidGlass.current
    val surfaceTop = AurisColors.SurfaceElevated
    val surfaceBase = AurisColors.Surface
    val canvasDeep = AurisColors.Void
    val accent = AurisColors.Accent

    val fillBrush = when {
        !liquid -> Brush.verticalGradient(
            listOf(
                if (darkBackdrop) surfaceTop.copy(alpha = 0.94f) else surfaceTop.copy(alpha = 0.88f),
                if (darkBackdrop) surfaceBase.copy(alpha = 0.96f) else surfaceBase.copy(alpha = 0.90f),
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

    val rimBrush = if (liquid) {
        Brush.verticalGradient(
            listOf(
                if (frosted) accent.copy(alpha = 0.45f) else Color(0x4AFFFFFF),
                accent.copy(alpha = 0.16f),
                AurisColors.Hairline,
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(AurisColors.HairlineStrong, AurisColors.Hairline),
        )
    }

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(0.75.dp, rimBrush, shape)
}
