package com.example.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AurisColors

/**
 * AKARI Phase 1 Card & Surface modifier:
 * - Standard cards (`elevated = false`): translucent `Color.White.copy(alpha = 0.08f)` with `16.dp` corners
 *   and crisp `1.dp` border (`#1F1F24` on AMOLED Black).
 * - Dialogs, menus, and bottom bars (`elevated = true`): cleanly opaque `#141012` / `#121216` (`AurisColors.SurfaceElevated`).
 */
@Composable
fun Modifier.softSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
): Modifier {
    val fillColor = if (elevated) AurisColors.SurfaceElevated else AurisColors.Surface

    val rimBrush = if (accentBorder) {
        Brush.linearGradient(
            listOf(
                AurisColors.Accent.copy(alpha = 0.90f),
                AurisColors.GlowSecondary.copy(alpha = 0.65f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                AurisColors.Hairline,
                AurisColors.Hairline,
            ),
        )
    }

    return this
        .clip(shape)
        .background(color = fillColor, shape = shape)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Reusable container composable for translucent cards and opaque overlays.
 */
@Composable
fun SoftSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.softSurface(
            shape = shape,
            elevated = elevated,
            accentBorder = accentBorder,
            elevation = elevation,
        ),
        content = content,
    )
}

/**
 * Unified surface container alias for AKARI Phase 1 cards (translucent `White @ 8%` for cards,
 * opaque `#141012` / `#121216` for elevated menus & overlays).
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape = RoundedCornerShape(16.dp),
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
    neonBorder: Boolean = false,
    @Suppress("UNUSED_PARAMETER") pinkLead: Boolean = false,
): Modifier = softSurface(
    shape = shape,
    elevated = !frosted && !darkBackdrop,
    accentBorder = neonBorder,
)
