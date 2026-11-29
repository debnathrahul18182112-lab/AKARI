package com.example.ui.design

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisType
import com.example.ui.theme.LocalHapticsEnabled
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Signature Auris four-point celestial cross of light emblem.
 */
@Composable
fun LightCross(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = AurisColors.Ink,
    glow: Boolean = true,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.48f

        if (glow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.1f,
                ),
                radius = r * 1.1f,
                center = Offset(cx, cy),
            )
        }

        val flare = Path().apply {
            val pinch = r * 0.13f
            moveTo(cx, cy - r)
            quadraticTo(cx + pinch * 0.4f, cy - pinch * 0.4f, cx + r, cy)
            quadraticTo(cx + pinch * 0.4f, cy + pinch * 0.4f, cx, cy + r)
            quadraticTo(cx - pinch * 0.4f, cy + pinch * 0.4f, cx - r, cy)
            quadraticTo(cx - pinch * 0.4f, cy - pinch * 0.4f, cx, cy - r)
            close()
        }
        drawPath(flare, color = tint)
    }
}

/**
 * Crossed Keys architectural emblem for the Library room.
 */
@Composable
fun CrossedKeysEmblem(modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
        val tint = AurisColors.Ink.copy(alpha = 0.86f)

        // Left-to-right key shaft
        drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.78f, h * 0.78f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.20f, h * 0.20f), style = stroke)
        drawLine(tint, Offset(w * 0.70f, h * 0.70f), Offset(w * 0.62f, h * 0.78f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.76f), Offset(w * 0.68f, h * 0.84f), strokeWidth = 2.2f, cap = StrokeCap.Round)

        // Right-to-left key shaft
        drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.22f, h * 0.78f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.80f, h * 0.20f), style = stroke)
        drawLine(tint, Offset(w * 0.30f, h * 0.70f), Offset(w * 0.38f, h * 0.78f), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.32f, h * 0.84f), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
    tint: Color = AurisColors.Ink,
    testTag: String? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, AurisMotion.snappy(), label = "circle_scale")

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .aurisGlass(CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    filled: Boolean = false,
    testTag: String? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, AurisMotion.snappy(), label = "pill_scale")

    Row(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (filled) {
                    Modifier
                        .clip(CircleShape)
                        .background(AurisColors.Accent, CircleShape)
                } else {
                    Modifier.aurisGlass(CircleShape)
                },
            )
            .clickable(interactionSource = interaction, indication = null) {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (filled) AurisColors.Void else AurisColors.Ink,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = AurisType.CapsuleCaps.copy(
                color = if (filled) AurisColors.Void else AurisColors.Ink,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun PillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 2.dp, AurisMotion.snappy(), label = "toggle")
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(if (checked) AurisColors.Accent else AurisColors.SurfaceElevated)
                .border(0.75.dp, if (checked) AurisColors.Accent else AurisColors.HairlineStrong, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) AurisColors.Void else AurisColors.Ink),
            )
        }
    }
}

@Composable
fun GlassSegments(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .aurisGlass(CircleShape)
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = AurisMotion.snappy(),
            label = "segment_pill",
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(AurisColors.Accent.copy(alpha = 0.24f))
                .border(0.75.dp, AurisColors.Accent.copy(alpha = 0.55f), CircleShape),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSelect(idx)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label.uppercase(),
                        style = AurisType.MicroCaps.copy(
                            color = if (idx == selectedIndex) AurisColors.Ink else AurisColors.InkSecondary,
                            letterSpacing = 1.2.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Signature Auris Frosted Glass Folder Card:
 * Grey translucent frosted glass sleeve with full-colour album covers peeking out the top.
 */
@Composable
fun FolderCard(
    title: String,
    subtitle: String,
    previewUrls: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lean by animateFloatAsState(if (pressed) 1f else 0f, AurisMotion.snappy(), label = "folder_lean")

    Column(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .width(156.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Back tab folder silhouette
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(120.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AurisColors.Surface)
                    .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(18.dp)),
            )

            // Peeking full-colour song sleeves
            val covers = if (previewUrls.isNotEmpty()) previewUrls.take(3) else listOf("", "")
            covers.forEachIndexed { idx, url ->
                val spreadX = when (idx) {
                    0 -> (-18f - lean * 6f).dp
                    1 -> (16f + lean * 6f).dp
                    else -> 0.dp
                }
                val angle = when (idx) {
                    0 -> -7f - lean * 3f
                    1 -> 7f + lean * 3f
                    else -> 0f
                }
                val liftY = when (idx) {
                    2 -> (-32f - lean * 8f).dp
                    else -> (-24f - lean * 6f).dp
                }
                AurisArtwork(
                    url = url.ifBlank { null },
                    contentDescription = null,
                    seed = "$title-$idx",
                    modifier = Modifier
                        .offset(x = spreadX, y = liftY)
                        .rotate(angle)
                        .size(86.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(0.75.dp, Color(0x36FFFFFF), RoundedCornerShape(12.dp)),
                )
            }

            // Frosted grey glass front pocket
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .aurisGlass(RoundedCornerShape(18.dp), frosted = true)
                    .padding(14.dp),
            ) {
                LightCross(
                    size = 14.dp,
                    tint = AurisColors.Ink.copy(alpha = 0.72f),
                    glow = false,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = title.uppercase(),
                        style = AurisType.CapsuleCaps.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = AurisType.TrackSubtitle.copy(fontSize = 10.sp, color = Color(0xCCFFFFFF)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Signature Semicircular Watch-Dial Seekbar with the single #FF3B30 red hand.
 */
@Composable
fun ClockDial(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    var lastTickBucket by remember { mutableStateOf(-1) }

    val progress = draggingFraction ?: (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = AurisMotion.dial(),
        label = "clock_dial_hand",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .testTag("clock_dial_seekbar")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val frac = computeArcFraction(offset, size.width.toFloat(), size.height.toFloat())
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSeek((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            draggingFraction = computeArcFraction(offset, size.width.toFloat(), size.height.toFloat())
                        },
                        onDragEnd = {
                            draggingFraction?.let { f -> onSeek((f * safeDuration).toLong()) }
                            draggingFraction = null
                        },
                        onDragCancel = { draggingFraction = null },
                        onHorizontalDrag = { change, _ ->
                            val frac = computeArcFraction(change.position, size.width.toFloat(), size.height.toFloat())
                            draggingFraction = frac
                            val bucket = (frac * 36f).roundToInt()
                            if (bucket != lastTickBucket) {
                                lastTickBucket = bucket
                                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.92f
                val radius = (size.width * 0.43f).coerceAtMost(size.height * 0.84f)
                val tickCount = 48

                for (i in 0..tickCount) {
                    val f = i.toFloat() / tickCount
                    val angleRad = PI + f * PI // left (PI) to right (2*PI)
                    val isMajor = i % 6 == 0
                    val innerR = radius - if (isMajor) 14.dp.toPx() else 8.dp.toPx()
                    val outerR = radius
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()
                    val passed = f <= animatedProgress
                    val color = when {
                        passed && isMajor -> AurisColors.Ink
                        passed -> AurisColors.Ink.copy(alpha = 0.62f)
                        isMajor -> AurisColors.InkTertiary
                        else -> AurisColors.InkDim
                    }
                    drawLine(
                        color = color,
                        start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                        end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                        strokeWidth = if (isMajor) 2.2f else 1.2f,
                        cap = StrokeCap.Round,
                    )
                }

                // The single red accent in the entire app: the watch needle
                val handAngle = PI + animatedProgress * PI
                val handCos = cos(handAngle).toFloat()
                val handSin = sin(handAngle).toFloat()
                val handInner = radius - 26.dp.toPx()
                val handOuter = radius + 4.dp.toPx()
                drawLine(
                    color = AurisColors.NeedleRed,
                    start = Offset(cx + handCos * handInner, cy + handSin * handInner),
                    end = Offset(cx + handCos * handOuter, cy + handSin * handOuter),
                    strokeWidth = 3.6f,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = AurisColors.NeedleRed,
                    radius = 4.dp.toPx(),
                    center = Offset(cx + handCos * handOuter, cy + handSin * handOuter),
                )
            }
        }

        val shownPos = draggingFraction?.let { (it * safeDuration).toLong() } ?: positionMs
        val remaining = (durationMs - shownPos).coerceAtLeast(0L)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = formatTimeMs(shownPos), style = AurisType.MonoData)
            Text(text = "-${formatTimeMs(remaining)}", style = AurisType.MonoData)
        }
    }
}

private fun computeArcFraction(offset: Offset, width: Float, height: Float): Float {
    val cx = width / 2f
    val cy = height * 0.92f
    val dx = offset.x - cx
    val dy = (offset.y - cy).coerceAtMost(-1f)
    val angle = atan2(dy.toDouble(), dx.toDouble()) // -PI (left) to 0 (right)
    return ((angle + PI) / PI).toFloat().coerceIn(0f, 1f)
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%d:%02d".format(m, s)
}

/**
 * Editorial Colophon page footer with Earth horizon at night.
 */
@Composable
fun AurisColophon(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 48.dp, bottom = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.img_earth_colophon),
                contentDescription = "Earth horizon at night",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.75f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(AurisColors.Void, Color.Transparent, AurisColors.Void),
                        ),
                    ),
            )
        }
        Spacer(Modifier.height(12.dp))
        LightCross(size = 18.dp, tint = AurisColors.Accent)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "AKARI",
            style = AurisType.WordmarkScript.copy(fontSize = 30.sp, lineHeight = 34.sp),
        )
        Text(
            text = "BY RAHUL DEBNATH · EDITION ${com.example.BuildConfig.VERSION_NAME}",
            style = AurisType.MicroCaps.copy(color = AurisColors.InkTertiary),
            textAlign = TextAlign.Center,
        )
    }
}
