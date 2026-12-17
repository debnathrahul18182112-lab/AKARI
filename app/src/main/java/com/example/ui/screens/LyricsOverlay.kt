package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lyrics.LyricLine
import com.example.lyrics.LyricsDocument
import com.example.lyrics.Romaniser
import com.example.model.LyricsStyle
import com.example.model.PlaybackState
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassSegments
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisMotion
import com.example.ui.theme.AurisType
import com.example.ui.theme.liquidGlass
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LyricsOverlay(
    playback: PlaybackState,
    lyricsDoc: LyricsDocument?,
    isLoading: Boolean,
    style: LyricsStyle,
    romanise: Boolean,
    onSelectStyle: (LyricsStyle) -> Unit,
    onToggleRomanise: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val track = playback.currentTrack ?: return
    val posMs = playback.positionMs

    val activeIndex = remember(lyricsDoc, posMs) {
        val lines = lyricsDoc?.lines ?: return@remember -1
        if (!lyricsDoc.isSynced) return@remember 0
        var idx = -1
        for (i in lines.indices) {
            if (posMs >= lines[i].startMs - 120L) idx = i else break
        }
        idx.coerceAtLeast(0)
    }

    val hasNonLatin = remember(lyricsDoc) {
        lyricsDoc?.lines?.any { Romaniser.needsRomanisation(it.text) } == true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.OpaqueSheet)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        style = AurisType.TrackTitle.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Ink,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(track.artistText)
                            if (lyricsDoc != null) append(" · ${lyricsDoc.sourceName}")
                        },
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 12.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasNonLatin) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleRomanise)
                                .testTag("lyrics_romanise_pill"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (romanise) {
                                            Modifier
                                                .clip(CircleShape)
                                                .background(AurisColors.AlyaAccentGradient, CircleShape)
                                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                        } else {
                                            Modifier.liquidGlass(shape = CircleShape)
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "LATIN",
                                    style = AurisType.CapsuleCaps.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (romanise) AurisColors.OnAlyaAccent else AurisColors.TextPrimary,
                                    ),
                                )
                            }
                        }
                    }

                    GlassCircleButton(
                        icon = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        onClick = onTogglePlayPause,
                        size = 44.dp,
                    )

                    GlassCircleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close lyrics",
                        onClick = onClose,
                        size = 44.dp,
                        testTag = "lyrics_close_button",
                    )
                }
            }

            HorizontalDivider(color = AurisColors.Hairline)

            // Stage Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                color = AurisColors.Accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    lyricsDoc == null || lyricsDoc.isEmpty -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Silence on the page",
                                style = AurisType.RoomScript.copy(
                                    fontSize = 30.sp,
                                    lineHeight = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AurisColors.Ink,
                                ),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No lyrics were found across the enabled libraries for this recording.",
                                style = AurisType.EditorialBody.copy(
                                    fontSize = 14.sp,
                                    color = AurisColors.InkSecondary,
                                ),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    else -> when (style) {
                        LyricsStyle.VERSE -> VerseStage(
                            doc = lyricsDoc,
                            activeIndex = activeIndex,
                            positionMs = posMs,
                            romanise = romanise,
                            onSeek = onSeek,
                        )
                        LyricsStyle.CONSTELLATIONS -> ConstellationsStage(
                            doc = lyricsDoc,
                            activeIndex = activeIndex,
                            romanise = romanise,
                            onSeek = onSeek,
                        )
                        LyricsStyle.CONTINUOUS_LINE -> ContinuousLineStage(
                            doc = lyricsDoc,
                            activeIndex = activeIndex,
                            positionMs = posMs,
                            romanise = romanise,
                            onSeek = onSeek,
                        )
                    }
                }
            }

            // Style Switcher Pill
            GlassSegments(
                options = listOf("Verse", "Constellations", "Line"),
                selectedIndex = style.ordinal,
                onSelect = { onSelectStyle(LyricsStyle.entries[it]) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun VerseStage(
    doc: LyricsDocument,
    activeIndex: Int,
    positionMs: Long,
    romanise: Boolean,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (doc.isSynced && activeIndex in doc.lines.indices) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 80.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        itemsIndexed(doc.lines) { idx, line ->
            val distance = if (doc.isSynced) abs(idx - activeIndex) else 0
            val targetAlpha = when {
                !doc.isSynced -> 0.88f
                distance == 0 -> 1f
                distance == 1 -> 0.52f
                distance == 2 -> 0.30f
                else -> 0.18f
            }
            val alpha by animateFloatAsState(targetAlpha, AurisMotion.lyric(), label = "lyric_alpha")
            val scale by animateFloatAsState(
                if (doc.isSynced && distance == 0) 1.03f else 0.97f,
                AurisMotion.lyric(),
                label = "lyric_scale",
            )

            val align = if (line.isRightAligned) TextAlign.End else TextAlign.Start

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(enabled = doc.isSynced) { onSeek(line.startMs) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = if (line.isRightAligned) Alignment.End else Alignment.Start,
            ) {
                if (doc.isSynced && distance == 0 && line.words.isNotEmpty() && !romanise) {
                    val annotated = buildAnnotatedString {
                        for (w in line.words) {
                            val lit = positionMs >= w.startMs
                            withStyle(
                                SpanStyle(
                                    color = if (lit) AurisColors.Ink else AurisColors.Ink.copy(alpha = 0.40f),
                                ),
                            ) {
                                append(w.text)
                            }
                        }
                    }
                    Text(
                        text = annotated,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = 26.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        textAlign = align,
                    )
                } else {
                    Text(
                        text = line.text,
                        style = AurisType.SectionEditorial.copy(
                            fontSize = if (distance == 0) 26.sp else 21.sp,
                            lineHeight = if (distance == 0) 34.sp else 28.sp,
                            fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.SemiBold,
                            color = AurisColors.Ink,
                        ),
                        textAlign = align,
                    )
                }
                if (romanise && Romaniser.needsRomanisation(line.text)) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = Romaniser.romanise(line.text),
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        textAlign = align,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConstellationsStage(
    doc: LyricsDocument,
    activeIndex: Int,
    romanise: Boolean,
    onSeek: (Long) -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "stars")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "star_drift",
    )

    val activeLine = doc.lines.getOrNull(activeIndex)
    val prevLine = doc.lines.getOrNull(activeIndex - 1)
    val nextLine = doc.lines.getOrNull(activeIndex + 1)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stars = 44
            val pts = mutableListOf<Offset>()
            for (i in 0 until stars) {
                val seed = (i + 1) * 97 + activeIndex * 7
                val bx = ((seed * 37) % 1000) / 1000f
                val by = ((seed * 53) % 1000) / 1000f
                val dx = cos(drift + i * 0.4f) * 14f
                val dy = sin(drift * 0.8f + i * 0.3f) * 14f
                val p = Offset(bx * size.width + dx, by * size.height + dy)
                pts.add(p)
                val isBright = i % 6 == 0
                val r = if (isBright) 3.4f else 1.6f
                drawCircle(
                    color = AurisColors.Ink.copy(alpha = if (isBright) 0.72f else 0.28f),
                    radius = r,
                    center = p,
                )
                if (isBright) {
                    drawLine(
                        color = AurisColors.Ink.copy(alpha = 0.40f),
                        start = Offset(p.x - 10f, p.y),
                        end = Offset(p.x + 10f, p.y),
                        strokeWidth = 1f,
                    )
                    drawLine(
                        color = AurisColors.Ink.copy(alpha = 0.40f),
                        start = Offset(p.x, p.y - 10f),
                        end = Offset(p.x, p.y + 10f),
                        strokeWidth = 1f,
                    )
                }
            }
            // Delicate constellation links near center
            for (i in 0 until pts.size - 1 step 3) {
                val a = pts[i]
                val b = pts[i + 1]
                if ((a - b).getDistance() < size.minDimension * 0.34f) {
                    drawLine(
                        color = AurisColors.Hairline,
                        start = a,
                        end = b,
                        strokeWidth = 1f,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (prevLine != null) {
                Text(
                    text = prevLine.text,
                    style = AurisType.EditorialBody.copy(
                        fontSize = 14.sp,
                        color = AurisColors.InkSecondary.copy(alpha = 0.65f),
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onSeek(prevLine.startMs) }
                        .padding(vertical = 8.dp),
                )
                Spacer(Modifier.height(22.dp))
            }
            if (activeLine != null) {
                Text(
                    text = activeLine.text,
                    style = AurisType.SectionEditorial.copy(
                        fontSize = 28.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurisColors.Ink,
                    ),
                    textAlign = TextAlign.Center,
                )
                if (romanise && Romaniser.needsRomanisation(activeLine.text)) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = Romaniser.romanise(activeLine.text),
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (nextLine != null) {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = nextLine.text,
                    style = AurisType.EditorialBody.copy(
                        fontSize = 14.sp,
                        color = AurisColors.InkSecondary.copy(alpha = 0.65f),
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onSeek(nextLine.startMs) }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinuousLineStage(
    doc: LyricsDocument,
    activeIndex: Int,
    positionMs: Long,
    romanise: Boolean,
    onSeek: (Long) -> Unit,
) {
    val activeLine: LyricLine? = doc.lines.getOrNull(activeIndex)
    val lineProgress = if (activeLine != null && activeLine.endMs > activeLine.startMs) {
        ((positionMs - activeLine.startMs).toFloat() / (activeLine.endMs - activeLine.startMs).toFloat())
            .coerceIn(0f, 1f)
    } else {
        0.5f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Continuous calligraphic white pen ribbon tracing across pure black
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path()
            val midY = size.height * 0.50f
            val amp = size.height * 0.11f
            val steps = 160
            val phase = activeIndex * 0.9f + lineProgress * 2.2f
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = t * size.width
                val y = midY +
                    sin(t * 2.0 * PI * 1.6 + phase).toFloat() * amp * 0.65f +
                    cos(t * 2.0 * PI * 0.7 - phase * 0.6).toFloat() * amp * 0.35f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = AurisColors.Accent.copy(alpha = 0.34f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round),
            )
            // Illuminated nib position along the line
            val nibX = lineProgress * size.width
            val nibY = midY +
                sin(lineProgress * 2.0 * PI * 1.6 + phase).toFloat() * amp * 0.65f +
                cos(lineProgress * 2.0 * PI * 0.7 - phase * 0.6).toFloat() * amp * 0.35f
            drawCircle(
                color = AurisColors.Accent,
                radius = 5.5.dp.toPx(),
                center = Offset(nibX, nibY),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "LINE ${"%02d".format((activeIndex + 1).coerceAtLeast(1))} / ${"%02d".format(doc.lines.size)}",
                    style = AurisType.MonoData.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AurisColors.Accent,
                    ),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = activeLine?.text.orEmpty(),
                    style = AurisType.RoomScript.copy(
                        fontSize = 32.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AurisColors.Ink,
                    ),
                    textAlign = TextAlign.Center,
                )
                if (activeLine != null && romanise && Romaniser.needsRomanisation(activeLine.text)) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = Romaniser.romanise(activeLine.text),
                        style = AurisType.EditorialSub.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Next cue preview
            val next = doc.lines.getOrNull(activeIndex + 1)
            if (next != null) {
                Text(
                    text = next.text,
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        color = AurisColors.InkSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onSeek(next.startMs) }
                        .padding(vertical = 12.dp),
                )
            } else {
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
