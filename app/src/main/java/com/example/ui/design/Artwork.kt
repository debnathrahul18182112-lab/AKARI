package com.example.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.ArtworkTreatment
import com.example.ui.theme.AurisColors
import kotlin.math.abs

private val grayscaleColorFilter: ColorFilter by lazy {
    val matrix = ColorMatrix().apply { setToSaturation(0f) }
    ColorFilter.colorMatrix(matrix)
}

private val highContrastMonoFilter: ColorFilter by lazy {
    // Crisp high-contrast monochrome without unstable device-specific RuntimeShader artifacts
    val matrix = ColorMatrix(
        floatArrayOf(
            0.36f, 0.70f, 0.14f, 0f, -22f,
            0.36f, 0.70f, 0.14f, 0f, -22f,
            0.36f, 0.70f, 0.14f, 0f, -22f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    ColorFilter.colorMatrix(matrix)
}

/**
 * Stabilized album/track artwork composable.
 *
 * - Normalizes `http://` URLs to `https://` for reliable Android TLS loading.
 * - Renders a smooth generative architectural backdrop while loading or if a cover URL fails,
 *   preventing blank/black squares or layout flicker.
 * - Uses GPU-safe ColorMatrix filters and deterministic Compose overlays for editorial artwork
 *   treatments so scrolling never glitches on MIUI/HyperOS or Android 13–15 GPUs.
 */
@Composable
fun AurisArtwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    monochrome: Boolean = false,
    treatment: ArtworkTreatment = ArtworkTreatment.ORIGINAL,
    fallbackRes: Int? = null,
    seed: String = url ?: contentDescription ?: "akari",
) {
    val effectiveTreatment = if (monochrome && treatment == ArtworkTreatment.ORIGINAL) {
        ArtworkTreatment.MONOCHROME
    } else {
        treatment
    }

    val safeUrl = remember(url) {
        url?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replace("http://", "https://")
    }

    val colorFilter = when (effectiveTreatment) {
        ArtworkTreatment.ORIGINAL -> null
        ArtworkTreatment.MONOCHROME -> grayscaleColorFilter
        ArtworkTreatment.HALFTONE,
        ArtworkTreatment.ASCII,
        ArtworkTreatment.DITHER -> highContrastMonoFilter
    }

    // 0 = loading, 1 = loaded, 2 = error
    var loadState by remember(safeUrl) { mutableIntStateOf(0) }
    val context = LocalContext.current
    val imageRequest = remember(safeUrl, context) {
        if (safeUrl == null) null
        else ImageRequest.Builder(context)
            .data(safeUrl)
            .crossfade(180)
            .build()
    }

    Box(
        modifier = modifier.background(AurisColors.SurfaceElevated),
    ) {
        // Always keep stable art underneath while loading or if network image fails
        if (imageRequest == null || loadState != 1) {
            if (fallbackRes != null) {
                Image(
                    painter = painterResource(fallbackRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                GenerativeMonochromeArt(seed = seed, modifier = Modifier.fillMaxSize())
            }
        }

        if (imageRequest != null && loadState != 2) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                onSuccess = { loadState = 1 },
                onError = { loadState = 2 },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Deterministic, GPU-safe pattern overlay for non-Original editorial treatments
        if (effectiveTreatment == ArtworkTreatment.HALFTONE ||
            effectiveTreatment == ArtworkTreatment.ASCII ||
            effectiveTreatment == ArtworkTreatment.DITHER
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = when (effectiveTreatment) {
                    ArtworkTreatment.HALFTONE -> 12f
                    ArtworkTreatment.ASCII -> 16f
                    ArtworkTreatment.DITHER -> 7f
                    else -> 12f
                }
                val dotAlpha = when (effectiveTreatment) {
                    ArtworkTreatment.HALFTONE -> 0x36000000
                    ArtworkTreatment.ASCII -> 0x2E000000
                    ArtworkTreatment.DITHER -> 0x26000000
                    else -> 0x28000000
                }
                val dotColor = Color(dotAlpha)
                val radius = step * 0.23f
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(x, y),
                        )
                        x += step
                    }
                    y += step
                }
            }
        }
    }
}

/**
 * Architectural monochrome placeholder art when a local track or mood tile has no cover URL.
 */
@Composable
fun GenerativeMonochromeArt(
    seed: String,
    modifier: Modifier = Modifier,
) {
    val hash = remember(seed) { abs(seed.hashCode()) }
    val bg = AurisColors.Surface
    val accentGlow = AurisColors.Accent.copy(alpha = 0.28f)
    val secondaryGlow = AurisColors.GlowSecondary.copy(alpha = 0.16f)
    val ringColor = AurisColors.Hairline
    Canvas(modifier = modifier.background(bg)) {
        val cx = size.width * (0.28f + (hash % 44) / 100f)
        val cy = size.height * (0.28f + ((hash / 17) % 44) / 100f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accentGlow, secondaryGlow, Color.Transparent),
                center = Offset(cx, cy),
                radius = size.maxDimension * 0.85f,
            ),
        )
        for (i in 1..3) {
            drawCircle(
                color = ringColor,
                radius = size.minDimension * (0.18f * i),
                center = Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f),
            )
        }
    }
}
