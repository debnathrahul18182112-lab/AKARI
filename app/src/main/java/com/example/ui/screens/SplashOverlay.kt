package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(
    durationMs: Long,
    onFinished: () -> Unit,
) {
    val safeDurationMs = durationMs.coerceIn(600L, 2500L)
    val density = LocalDensity.current.density
    val glowAccent = MaterialTheme.colorScheme.primary

    val iconScale = remember { Animatable(0.72f) }
    val iconRotationY = remember { Animatable(-14f) }
    val iconAlpha = remember { Animatable(0f) }
    val glowPulse = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(18f) }
    val exitAlpha = remember { Animatable(1f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(safeDurationMs) {
        val exitDurationMs = (safeDurationMs * 0.24f).roundToInt().coerceIn(180, 420)
        val holdDurationMs = (safeDurationMs - exitDurationMs).coerceAtLeast(360L)
        val textDelayMs = 120L.coerceAtMost(holdDurationMs / 2L)

        coroutineScope {
            launch {
                iconAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            }
            launch {
                iconScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            launch {
                iconRotationY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow,
                    ),
                )
            }
            launch {
                glowPulse.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = (holdDurationMs * 0.65f).roundToInt().coerceAtLeast(240),
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            launch {
                delay(textDelayMs)
                launch {
                    textAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    textOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    )
                }
            }
            launch {
                delay(holdDurationMs)
                coroutineScope {
                    launch {
                        exitAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = exitDurationMs, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        exitScale.animateTo(
                            targetValue = 1.06f,
                            animationSpec = tween(durationMillis = exitDurationMs, easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        }
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = exitAlpha.value
                scaleX = exitScale.value
                scaleY = exitScale.value
            }
            .background(AurisColors.BackgroundBrush)
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pulseScale = 0.86f + 0.18f * glowPulse.value
                            scaleX = pulseScale
                            scaleY = pulseScale
                            alpha = 0.30f * glowPulse.value
                        },
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowAccent.copy(alpha = 0.55f), Color.Transparent),
                        ),
                    )
                }

                val context = LocalContext.current
                val launcherBitmap = remember(context) {
                    runCatching {
                        BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)?.asImageBitmap()
                    }.getOrNull()
                }
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            alpha = iconAlpha.value
                            scaleX = iconScale.value
                            scaleY = iconScale.value
                            rotationY = iconRotationY.value
                            cameraDistance = 12f * density
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black, RoundedCornerShape(24.dp))
                        .border(1.dp, AurisColors.Hairline, RoundedCornerShape(24.dp)),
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

            Spacer(Modifier.height(14.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value * density
                },
            ) {
                Text(
                    text = "Alya Beat",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    letterSpacing = 3.sp,
                    color = AurisColors.Ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pure Music, Zero Noise",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = 0.4.sp,
                    color = AurisColors.InkSecondary,
                )
            }
        }
    }
}
