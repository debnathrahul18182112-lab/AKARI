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
 * Liquid Glass surface: translucent obsidian glass with a subtle diagonal specular
 * sheen and crisp top-left luminous hairline rim. Falls back to clean matte smoked glass
 * when the user switches to Simple Glass in Settings.
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape,
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
): Modifier {
    val liquid = LocalLiquidGlass.current
    val fillBrush = when {
        !liquid -> Brush.verticalGradient(
            listOf(
                if (darkBackdrop) Color(0xE0141414) else Color(0xCC222222),
                if (darkBackdrop) Color(0xE80A0A0A) else Color(0xCC161616),
            ),
        )
        frosted -> Brush.linearGradient(
            listOf(
                Color(0x42FFFFFF),
                Color(0x26D8D8D8),
                Color(0x34FFFFFF),
            ),
        )
        darkBackdrop -> Brush.verticalGradient(
            listOf(
                Color(0xB8181818),
                Color(0xCC0C0C0C),
                Color(0xD8080808),
            ),
        )
        else -> Brush.linearGradient(
            listOf(
                Color(0x30FFFFFF),
                Color(0x16FFFFFF),
                Color(0x24FFFFFF),
            ),
        )
    }

    val rimBrush = if (liquid) {
        Brush.verticalGradient(
            listOf(
                if (frosted) Color(0x66FFFFFF) else Color(0x47FFFFFF),
                Color(0x1AFFFFFF),
                Color(0x0DFFFFFF),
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
