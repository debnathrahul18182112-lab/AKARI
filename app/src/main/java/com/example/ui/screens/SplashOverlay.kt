package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AurisColors
import com.example.ui.theme.PlusJakartaSans
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(
    durationMs: Long = 2150L,
    onFinished: () -> Unit,
) {
    val safeDurationMs = durationMs.coerceIn(1400L, 2600L)
    val timeScale = safeDurationMs / 2150f
    val density = LocalDensity.current.density
    val context = LocalContext.current

    val auroraAlpha = remember { Animatable(0f) }
    val auroraScale = remember { Animatable(0.6f) }
    val pulseRing1 = remember { Animatable(0f) }
    val pulseRing2 = remember { Animatable(0f) }
    val pulseRing3 = remember { Animatable(0f) }

    val iconAlpha = remember { Animatable(0f) }
    val iconScale = remember { Animatable(0.45f) }
    val haloAlpha = remember { Animatable(0f) }
    val equalizerReveal = remember { Animatable(0f) }

    val titleChars = remember { "ALYA BEAT".toList() }
    val charProgress = remember { List(titleChars.size) { Animatable(0f) } }
    val subtitleAlpha = remember { Animatable(0f) }
    val subtitleOffsetY = remember { Animatable(14f) }

    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_loop")
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo_rotation",
    )
    val eqPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_phase",
    )

    LaunchedEffect(safeDurationMs) {
        fun ms(baseMs: Long): Int = (baseMs * timeScale).roundToInt().coerceAtLeast(80)

        coroutineScope {
            // Stage 1 (0–450ms): Expanding aurora glow + 3 staggered concentric pulse rings
            launch {
                auroraAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = ms(450L), easing = FastOutSlowInEasing),
                )
            }
            launch {
                auroraScale.animateTo(
                    targetValue = 1.08f,
                    animationSpec = tween(durationMillis = ms(720L), easing = FastOutSlowInEasing),
                )
            }
            launch {
                pulseRing1.animateTo(1f, tween(durationMillis = ms(1100L), easing = FastOutSlowInEasing))
            }
            launch {
                delay(ms(140L).toLong())
                pulseRing2.animateTo(1f, tween(durationMillis = ms(1100L), easing = FastOutSlowInEasing))
            }
            launch {
                delay(ms(280L).toLong())
                pulseRing3.animateTo(1f, tween(durationMillis = ms(1100L), easing = FastOutSlowInEasing))
            }

            // Stage 2 (150–900ms): Icon spring overshoot (0.45 -> 1.08 -> 1.0), sweep halo & equalizer reveal
            launch {
                delay(ms(150L).toLong())
                launch {
                    iconAlpha.animateTo(1f, tween(durationMillis = ms(260L), easing = FastOutSlowInEasing))
                }
                launch {
                    haloAlpha.animateTo(1f, tween(durationMillis = ms(480L), easing = FastOutSlowInEasing))
                }
                launch {
                    iconScale.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = ms(720L)
                            0.45f at 0
                            1.08f at ms(340L)
                            0.985f at ms(520L)
                            1.0f at ms(720L)
                        },
                    )
                }
                launch {
                    delay(ms(220L).toLong())
                    equalizerReveal.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }

            // Stage 3 (350–1250ms): Staggered letter-by-letter reveal for ALYA BEAT + subtitle
            launch {
                delay(ms(350L).toLong())
                charProgress.forEachIndexed { index, anim ->
                    launch {
                        delay((index * 42L * timeScale).roundToInt().toLong())
                        anim.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = ms(320L), easing = FastOutSlowInEasing),
                        )
                    }
                }
                delay(ms(420L).toLong())
                launch {
                    subtitleAlpha.animateTo(1f, tween(durationMillis = ms(380L), easing = FastOutSlowInEasing))
                }
                launch {
                    subtitleOffsetY.animateTo(0f, tween(durationMillis = ms(380L), easing = FastOutSlowInEasing))
                }
            }

            // Stage 4 (~1750–2150ms): Zoom-through dissolve into app content
            launch {
                val exitStartMs = ms(1750L).toLong()
                val exitDurMs = (safeDurationMs - exitStartMs).toInt().coerceAtLeast(280)
                delay(exitStartMs)
                coroutineScope {
                    launch {
                        exitScale.animateTo(
                            targetValue = 1.12f,
                            animationSpec = tween(durationMillis = exitDurMs, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        exitAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = exitDurMs, easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        }
        onFinished()
    }

    val launcherBitmap = remember(context) {
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)?.asImageBitmap()
        }.getOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1F1738),
                        Color(0xFF0B0C12),
                        Color(0xFF050508),
                    ),
                ),
            )
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        // Stage 1: Aurora ambient glow + 3 staggered concentric pulse rings
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = auroraScale.value
                    scaleY = auroraScale.value
                },
        ) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val minDim = minOf(size.width, size.height)

            // Aurora frost-sakura multi-color ambient glow
            if (auroraAlpha.value > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFC4B5FD).copy(alpha = 0.24f * auroraAlpha.value),
                            Color(0xFFF9A8D4).copy(alpha = 0.14f * auroraAlpha.value),
                            Color(0xFFBAE6FD).copy(alpha = 0.07f * auroraAlpha.value),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = minDim * 0.62f,
                    ),
                    radius = minDim * 0.62f,
                    center = center,
                )
            }

            // 3 staggered concentric pulse rings
            val rings = listOf(
                pulseRing1.value to Color(0xFFBAE6FD),
                pulseRing2.value to Color(0xFFC4B5FD),
                pulseRing3.value to Color(0xFFF9A8D4),
            )
            rings.forEach { (progress, ringColor) ->
                if (progress > 0f && progress < 1f) {
                    val radius = (58.dp.toPx()) + progress * (138.dp.toPx())
                    val ringAlpha = (1f - progress) * 0.42f
                    drawCircle(
                        color = ringColor.copy(alpha = ringAlpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (1.6f - progress * 0.7f).dp.toPx()),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp),
        ) {
            // Stage 2: Icon with spring overshoot + rotating sweep-gradient halo ring
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(134.dp)
                        .graphicsLayer {
                            alpha = haloAlpha.value * 0.85f
                            scaleX = iconScale.value
                            scaleY = iconScale.value
                        },
                ) {
                    val strokePx = 2.4.dp.toPx()
                    rotate(degrees = haloRotation) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFFBAE6FD).copy(alpha = 0.15f),
                                    Color(0xFFC4B5FD),
                                    Color(0xFFF9A8D4),
                                    Color(0xFFBAE6FD),
                                    Color(0xFFBAE6FD).copy(alpha = 0.15f),
                                ),
                            ),
                            radius = size.minDimension / 2f - strokePx,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(108.dp)
                        .graphicsLayer {
                            alpha = iconAlpha.value
                            scaleX = iconScale.value
                            scaleY = iconScale.value
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF0B0C12), RoundedCornerShape(28.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (launcherBitmap != null) {
                        Image(
                            bitmap = launcherBitmap,
                            contentDescription = "Alya Beat icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 7-bar animated equalizer bouncing gently underneath the icon
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(26.dp)
                    .graphicsLayer {
                        alpha = equalizerReveal.value
                        scaleY = 0.6f + 0.4f * equalizerReveal.value
                    },
            ) {
                val barCount = 7
                val barWidth = 4.5.dp.toPx()
                val gap = (size.width - barCount * barWidth) / (barCount - 1)
                val barColors = listOf(
                    Color(0xFFBAE6FD),
                    Color(0xFFC4B5FD),
                    Color(0xFFF9A8D4),
                    Color(0xFFE9B8FF),
                    Color(0xFFF9A8D4),
                    Color(0xFFC4B5FD),
                    Color(0xFFBAE6FD),
                )
                for (i in 0 until barCount) {
                    val phaseOffset = i * 0.72f
                    val wave = ((sin(eqPhase + phaseOffset) + 1f) * 0.5f)
                    val envelope = 0.55f + 0.45f * (1f - kotlin.math.abs(i - 3) / 3.5f)
                    val barHeight = (6.dp.toPx() + wave * (18.dp.toPx()) * envelope)
                        .coerceIn(5.dp.toPx(), size.height)
                    val x = i * (barWidth + gap)
                    val top = (size.height - barHeight) / 2f
                    drawRoundRect(
                        color = barColors[i],
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Stage 3: Letter-by-letter staggered reveal for ALYA BEAT
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                titleChars.forEachIndexed { index, ch ->
                    val progress = charProgress[index].value
                    Text(
                        text = ch.toString(),
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        letterSpacing = 4.sp,
                        color = Color.White,
                        modifier = Modifier.graphicsLayer {
                            alpha = progress
                            translationY = (1f - progress) * 16f * density
                        },
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "PURE MUSIC, ZERO NOISE",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                color = AurisColors.TextSecondary,
                modifier = Modifier.graphicsLayer {
                    alpha = subtitleAlpha.value
                    translationY = subtitleOffsetY.value * density
                },
            )
        }
    }
}
