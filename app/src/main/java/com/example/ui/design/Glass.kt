package com.example.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AurisColors

/**
 * AKARI v3.0.0 Tactile Soft-3D Surface modifier.
 *
 * Renders 100% solid opaque surfaces with:
 * - Soft bottom-right depth elevation shadow ([AurisColors.SoftShadow])
 * - Crisp 1dp top-left specular bevel highlight ([AurisColors.SoftHighlight]) blending into subtle shadow/hairline
 * - Zero background bleed-through across Obsidian Blue, AMOLED Ghost, and Ice Mist
 */
@Composable
fun Modifier.softSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    elevation: Dp = if (elevated) 6.dp else 4.dp,
    borderWidth: Dp = 1.dp,
): Modifier {
    val fillColor = (if (elevated) AurisColors.SurfaceElevated else AurisColors.Surface).copy(alpha = 1f)
    val topHighlight = AurisColors.SoftHighlight
    val bottomShadow = AurisColors.SoftShadow
    val shadowTint = if (AurisColors.IsLight) bottomShadow.copy(alpha = 0.72f) else bottomShadow.copy(alpha = 0.85f)

    val rimBrush = if (accentBorder) {
        Brush.linearGradient(
            listOf(
                AurisColors.Accent.copy(alpha = 0.85f),
                AurisColors.GlowSecondary.copy(alpha = 0.65f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                topHighlight,
                AurisColors.Hairline,
                bottomShadow,
            ),
        )
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowTint,
            spotColor = shadowTint,
        )
        .clip(shape)
        .background(color = fillColor, shape = shape)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Reusable Tactile Soft-3D container composable for cards, pill docks, and sheets.
 */
@Composable
fun SoftSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentBorder: Boolean = false,
    elevation: Dp = if (elevated) 6.dp else 4.dp,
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
 * Solid Tactile Soft-3D surface container alias keeping existing callers consistent
 * with AKARI v3.0.0's 100% opaque surface constitution.
 */
@Composable
fun Modifier.aurisGlass(
    shape: Shape,
    frosted: Boolean = false,
    darkBackdrop: Boolean = true,
    neonBorder: Boolean = false,
    @Suppress("UNUSED_PARAMETER") pinkLead: Boolean = false,
): Modifier = softSurface(
    shape = shape,
    elevated = !frosted && !darkBackdrop,
    accentBorder = neonBorder,
)
