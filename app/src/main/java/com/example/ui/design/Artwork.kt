package com.example.ui.design

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ArtworkTreatment
import com.example.ui.theme.AurisColors
import kotlin.math.abs

private const val MONOCHROME_GRAIN_AGSL = """
uniform shader contents;
uniform float2 resolution;
float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}
half4 main(float2 coord) {
    half4 c = contents.eval(coord);
    float l = dot(float3(c.rgb), float3(0.299, 0.587, 0.114));
    l = smoothstep(0.06, 0.94, l);
    float g = (hash(floor(coord * 0.75)) - 0.5) * 0.09;
    float v = clamp(l + g, 0.0, 1.0);
    return half4(v, v, v, c.a);
}
"""

private const val HALFTONE_AGSL = """
uniform shader contents;
uniform float2 resolution;
half4 main(float2 coord) {
    float cell = 8.0;
    float2 idx = floor(coord / cell);
    float2 center = (idx + 0.5) * cell;
    half4 c = contents.eval(center);
    float l = dot(float3(c.rgb), float3(0.299, 0.587, 0.114));
    float d = length((coord - center) / cell);
    float r = sqrt(clamp(l, 0.0, 1.0)) * 0.54;
    float v = 1.0 - smoothstep(r - 0.08, r + 0.08, d);
    return half4(v, v, v, c.a);
}
"""

private const val DITHER_AGSL = """
uniform shader contents;
uniform float2 resolution;
half4 main(float2 coord) {
    float2 px = floor(coord / 2.5);
    half4 c = contents.eval(px * 2.5 + 1.25);
    float l = dot(float3(c.rgb), float3(0.299, 0.587, 0.114));
    int x = int(mod(px.x, 4.0));
    int y = int(mod(px.y, 4.0));
    int idx = x + y * 4;
    float b = 0.5;
    if (idx == 0) b = 0.0625; else if (idx == 1) b = 0.5625; else if (idx == 2) b = 0.1875; else if (idx == 3) b = 0.6875;
    else if (idx == 4) b = 0.8125; else if (idx == 5) b = 0.3125; else if (idx == 6) b = 0.9375; else if (idx == 7) b = 0.4375;
    else if (idx == 8) b = 0.2500; else if (idx == 9) b = 0.7500; else if (idx == 10) b = 0.1250; else if (idx == 11) b = 0.6250;
    else if (idx == 12) b = 0.9999; else if (idx == 13) b = 0.4999; else if (idx == 14) b = 0.8750; else b = 0.3750;
    float v = l > b ? 0.96 : 0.04;
    return half4(v, v, v, c.a);
}
"""

private const val ASCII_BLOCK_AGSL = """
uniform shader contents;
uniform float2 resolution;
half4 main(float2 coord) {
    float cell = 10.0;
    float2 idx = floor(coord / cell);
    float2 uv = fract(coord / cell);
    half4 c = contents.eval((idx + 0.5) * cell);
    float l = dot(float3(c.rgb), float3(0.299, 0.587, 0.114));
    float2 d = abs(uv - 0.5);
    float glyph = 0.0;
    if (l > 0.78) glyph = step(max(d.x, d.y), 0.38);
    else if (l > 0.56) glyph = max(step(d.x, 0.10) * step(d.y, 0.38), step(d.y, 0.10) * step(d.x, 0.38));
    else if (l > 0.36) glyph = step(d.y, 0.09) * step(d.x, 0.32);
    else if (l > 0.18) glyph = step(length(d), 0.14);
    float v = glyph * mix(0.35, 1.0, l);
    return half4(v, v, v, c.a);
}
"""

private val grayscaleColorFilter: ColorFilter by lazy {
    val matrix = ColorMatrix().apply { setToSaturation(0f) }
    ColorFilter.colorMatrix(matrix)
}

@Composable
fun AurisArtwork(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    monochrome: Boolean = false,
    treatment: ArtworkTreatment = ArtworkTreatment.ORIGINAL,
    fallbackRes: Int? = null,
    seed: String = url ?: contentDescription ?: "auris",
) {
    val effectiveTreatment = if (monochrome && treatment == ArtworkTreatment.ORIGINAL) {
        ArtworkTreatment.MONOCHROME
    } else {
        treatment
    }

    val shaderEffect = remember(effectiveTreatment) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@remember null
        val src = when (effectiveTreatment) {
            ArtworkTreatment.ORIGINAL -> return@remember null
            ArtworkTreatment.MONOCHROME -> MONOCHROME_GRAIN_AGSL
            ArtworkTreatment.HALFTONE -> HALFTONE_AGSL
            ArtworkTreatment.ASCII -> ASCII_BLOCK_AGSL
            ArtworkTreatment.DITHER -> DITHER_AGSL
        }
        runCatching {
            val shader = RuntimeShader(src)
            shader.setFloatUniform("resolution", 800f, 800f)
            RenderEffect.createRuntimeShaderEffect(shader, "contents").asComposeRenderEffect()
        }.getOrNull()
    }

    val fallbackColorFilter = if (shaderEffect == null && effectiveTreatment != ArtworkTreatment.ORIGINAL) {
        grayscaleColorFilter
    } else {
        null
    }

    Box(
        modifier = modifier
            .background(AurisColors.SurfaceElevated)
            .graphicsLayer {
                if (shaderEffect != null) {
                    renderEffect = shaderEffect
                }
            },
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = fallbackColorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (fallbackRes != null) {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = fallbackColorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            GenerativeMonochromeArt(seed = seed, modifier = Modifier.fillMaxSize())
        }

        // Subtle Compose pattern overlay on API < 33 for halftone/ASCII/dither treatments
        if (shaderEffect == null && effectiveTreatment != ArtworkTreatment.ORIGINAL &&
            effectiveTreatment != ArtworkTreatment.MONOCHROME
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = when (effectiveTreatment) {
                    ArtworkTreatment.HALFTONE -> 14f
                    ArtworkTreatment.ASCII -> 18f
                    ArtworkTreatment.DITHER -> 8f
                    else -> 14f
                }
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(
                            color = Color(0x28000000),
                            radius = step * 0.24f,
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
    val accentGlow = AurisColors.Accent.copy(alpha = 0.26f)
    Canvas(modifier = modifier.background(bg)) {
        val cx = size.width * (0.28f + (hash % 44) / 100f)
        val cy = size.height * (0.28f + ((hash / 17) % 44) / 100f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(accentGlow, Color(0x16FFFFFF), Color.Transparent),
                center = Offset(cx, cy),
                radius = size.maxDimension * 0.85f,
            ),
        )
        // Subtle architectural rings
        for (i in 1..3) {
            drawCircle(
                color = Color(0x18FFFFFF),
                radius = size.minDimension * (0.18f * i),
                center = Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f),
            )
        }
    }
}
