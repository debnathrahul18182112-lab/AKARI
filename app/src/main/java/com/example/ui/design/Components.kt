package com.example.ui.design

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
 * Crossed Keys architectural emblem for the Library room (luminous cyan-tinted in Glowy themes).
 */
@Composable
fun CrossedKeysEmblem(modifier: Modifier = Modifier, size: Dp = 52.dp) {
    val glowy = AurisColors.IsGlowy
    val tint = if (glowy) AurisColors.Accent.copy(alpha = 0.92f) else AurisColors.Ink.copy(alpha = 0.86f)
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = 2.4f, cap = StrokeCap.Round)

        if (glowy) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AurisColors.Accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w / 2f, h / 2f),
                    radius = w * 0.56f,
                ),
                radius = w * 0.56f,
                center = Offset(w / 2f, h / 2f),
            )
        }

        // Left-to-right key shaft
        drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.78f, h * 0.78f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.20f, h * 0.20f), style = stroke)
        drawLine(tint, Offset(w * 0.70f, h * 0.70f), Offset(w * 0.62f, h * 0.78f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.76f), Offset(w * 0.68f, h * 0.84f), strokeWidth = 2.4f, cap = StrokeCap.Round)

        // Right-to-left key shaft
        drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.22f, h * 0.78f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.80f, h * 0.20f), style = stroke)
        drawLine(tint, Offset(w * 0.30f, h * 0.70f), Offset(w * 0.38f, h * 0.78f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.32f, h * 0.84f), strokeWidth = 2.4f, cap = StrokeCap.Round)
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
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(interactionSource = interaction, indication = null) {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .softSurface(CircleShape, elevated = true),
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
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    filled: Boolean = false,
    neonGradient: Boolean = false,
    neonBorder: Boolean = false,
    pinkLead: Boolean = false,
    testTag: String? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, AurisMotion.snappy(), label = "pill_scale")
    val accent = AurisColors.Accent
    val secondary = AurisColors.GlowSecondary
    val useGradientFill = neonGradient || (filled && AurisColors.IsGlowy)
    val startColor = if (pinkLead) secondary else accent
    val endColor = if (pinkLead) accent else secondary

    Row(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                when {
                    useGradientFill -> Modifier
                        .drawBehind {
                            val spread = 8.dp.toPx()
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(startColor.copy(alpha = 0.28f), endColor.copy(alpha = 0.28f)),
                                ),
                                topLeft = Offset(-spread / 2f, -spread / 2f),
                                size = Size(size.width + spread, size.height + spread),
                                cornerRadius = CornerRadius(size.height, size.height),
                            )
                        }
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(startColor, endColor)), CircleShape)
                        .border(1.dp, Color(0x66FFFFFF), CircleShape)
                    filled -> Modifier
                        .clip(CircleShape)
                        .background(AurisColors.Accent, CircleShape)
                    else -> Modifier.aurisGlass(CircleShape, neonBorder = neonBorder, pinkLead = pinkLead)
                },
            )
            .clickable(interactionSource = interaction, indication = null) {
                if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val contentColor = if (filled || useGradientFill) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = AurisType.CapsuleCaps.copy(color = contentColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    useSecondaryAccent: Boolean = false,
    testTag: String? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 2.dp, AurisMotion.snappy(), label = "toggle")
    val activeColor = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.GlowSecondary else AurisColors.Accent
    val glowColor = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.Accent else AurisColors.GlowSecondary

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
                .then(
                    if (checked && AurisColors.IsGlowy) {
                        Modifier.drawBehind {
                            drawRoundRect(
                                color = activeColor.copy(alpha = 0.28f),
                                topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                                size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                                cornerRadius = CornerRadius(size.height, size.height),
                            )
                        }
                    } else Modifier,
                )
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(activeColor, if (AurisColors.IsGlowy) glowColor.copy(alpha = 0.85f) else activeColor),
                            ),
                        )
                    } else {
                        Modifier.background(AurisColors.SurfaceElevated)
                    },
                )
                .border(
                    width = if (checked) 1.dp else 0.75.dp,
                    color = if (checked) activeColor.copy(alpha = 0.90f) else AurisColors.HairlineStrong,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink),
            )
        }
    }
}

/**
 * Custom Neon Midnight glowing gradient slider with optional tick marks (Settings DSP & Crossfade).
 */
@Composable
fun NeonSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    useSecondaryAccent: Boolean = false,
    tickCount: Int = 0,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val primary = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.GlowSecondary else AurisColors.Accent
    val secondary = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.Accent else AurisColors.GlowSecondary
    val inactiveColor = AurisColors.InkDim.copy(alpha = 0.75f)

    fun updateFromX(x: Float, width: Float) {
        if (width <= 0f) return
        val frac = (x / width).coerceIn(0f, 1f)
        val raw = valueRange.start + frac * span
        val snapped = if (tickCount > 0) {
            val step = span / tickCount
            valueRange.start + ((raw - valueRange.start) / step).roundToInt() * step
        } else {
            raw
        }
        onValueChange(snapped.coerceIn(valueRange.start, valueRange.endInclusive))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(valueRange, tickCount) {
                detectTapGestures { offset -> updateFromX(offset.x, size.width.toFloat()) }
            }
            .pointerInput(valueRange, tickCount) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateFromX(change.position.x, size.width.toFloat())
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height / 2f
            val trackH = 6.dp.toPx()
            val thumbX = pad + trackW * fraction

            // Inactive track pill
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(pad, cy - trackH / 2f),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            )

            // Optional graduated ticks along track
            if (tickCount > 1) {
                for (i in 0..tickCount) {
                    val tx = pad + trackW * (i.toFloat() / tickCount)
                    drawLine(
                        color = if (tx <= thumbX) Color.White.copy(alpha = 0.55f) else AurisColors.InkTertiary.copy(alpha = 0.45f),
                        start = Offset(tx, cy - 6.dp.toPx()),
                        end = Offset(tx, cy + 6.dp.toPx()),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Active glowing gradient fill
            val activeW = (thumbX - pad).coerceAtLeast(0f)
            if (activeW > 1f) {
                if (AurisColors.IsGlowy) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(primary.copy(alpha = 0.32f), secondary.copy(alpha = 0.26f)),
                            startX = pad,
                            endX = thumbX,
                        ),
                        topLeft = Offset(pad, cy - trackH),
                        size = Size(activeW, trackH * 2f),
                        cornerRadius = CornerRadius(trackH, trackH),
                    )
                }
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(primary, if (AurisColors.IsGlowy) secondary.copy(alpha = 0.90f) else primary),
                        startX = pad,
                        endX = pad + trackW,
                    ),
                    topLeft = Offset(pad, cy - trackH / 2f),
                    size = Size(activeW, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
            }

            // Glowing thumb
            drawCircle(
                color = primary.copy(alpha = 0.34f),
                radius = 12.dp.toPx(),
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = if (primary == Color.White) Color(0xFFE4E4E7) else Color.White,
                radius = 8.dp.toPx(),
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = if (primary == Color.White) Color.Black else primary,
                radius = 4.dp.toPx(),
                center = Offset(thumbX, cy),
            )
        }
    }
}

/**
 * Glowing cyan-to-magenta audio waveform line along the bottom edge of the floating MiniPlayerBar.
 */
@Composable
fun NeonWaveformProgress(
    progress: Float,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "mini_waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    val accent = AurisColors.Accent
    val secondary = AurisColors.GlowSecondary
    val hairline = AurisColors.Hairline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.54f
        val splitX = (w * progress.coerceIn(0f, 1f)).coerceIn(w * 0.06f, w)
        val samples = 64

        val activePath = Path()
        val inactivePath = Path()
        val activeStarted = booleanArrayOf(false)
        val inactiveStarted = booleanArrayOf(false)

        for (i in 0..samples) {
            val f = i.toFloat() / samples
            val x = f * w
            val centerDist = 1f - kotlin.math.abs(f - (progress.coerceIn(0.15f, 0.85f))) * 1.4f
            val env = centerDist.coerceIn(0.18f, 1f)
            val liveAmp = if (isPlaying) 1f else 0.38f
            val wave = (
                sin(f * 38f + phase) * 0.55f +
                    sin(f * 72f - phase * 1.4f) * 0.30f +
                    sin(f * 18f + phase * 0.6f) * 0.15f
                ) * (h * 0.36f) * env * liveAmp
            val y = midY + wave

            if (x <= splitX) {
                if (!activeStarted[0]) {
                    activePath.moveTo(x, y)
                    activeStarted[0] = true
                } else {
                    activePath.lineTo(x, y)
                }
            } else {
                if (!inactiveStarted[0]) {
                    inactivePath.moveTo(splitX, midY)
                    inactiveStarted[0] = true
                }
                inactivePath.lineTo(x, midY + wave * 0.32f)
            }
        }

        // Subtle baseline
        drawLine(
            color = hairline.copy(alpha = 0.45f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f,
        )

        if (inactiveStarted[0]) {
            drawPath(
                path = inactivePath,
                color = secondary.copy(alpha = 0.32f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        if (activeStarted[0]) {
            val glowBrush = Brush.horizontalGradient(listOf(accent.copy(alpha = 0.32f), secondary.copy(alpha = 0.32f)))
            val strokeBrush = Brush.horizontalGradient(listOf(accent, secondary))
            drawPath(
                path = activePath,
                brush = glowBrush,
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = activePath,
                brush = strokeBrush,
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round),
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
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            AurisColors.Accent.copy(alpha = 0.34f),
                            AurisColors.Accent.copy(alpha = 0.18f),
                        ),
                    ),
                )
                .border(1.dp, AurisColors.Accent.copy(alpha = 0.78f), CircleShape),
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
 * Translucent frosted glass sleeve with full-colour album covers peeking out the top.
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
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, AurisColors.SoftHighlight, RoundedCornerShape(14.dp)),
                )
            }

            // Solid Soft-3D front pocket
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .softSurface(RoundedCornerShape(24.dp), elevated = true)
                    .padding(14.dp),
            ) {
                LightCross(
                    size = 14.dp,
                    tint = AurisColors.Accent,
                    glow = false,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = title.uppercase(),
                        style = AurisType.CapsuleCaps.copy(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = AurisType.TrackSubtitle.copy(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Signature Semicircular Watch-Dial Seekbar with theme-accented hand.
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

                // Accent watch needle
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
            .padding(top = 40.dp, bottom = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!AurisColors.IsLight) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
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
                                listOf(AurisColors.Void, Color.Transparent, AurisColors.VoidBottom),
                            ),
                        ),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        LightCross(size = 18.dp, tint = AurisColors.Accent)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Alya Beat",
            style = AurisType.WordmarkScript.copy(fontSize = 26.sp, lineHeight = 32.sp),
        )
        Text(
            text = "BY RAHUL DEBNATH · EDITION ${com.example.BuildConfig.VERSION_NAME}",
            style = AurisType.MicroCaps.copy(color = AurisColors.InkTertiary),
            textAlign = TextAlign.Center,
        )
    }
}
