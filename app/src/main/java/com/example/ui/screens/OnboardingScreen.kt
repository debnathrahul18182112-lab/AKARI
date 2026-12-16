package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.design.GlassPillButton
import com.example.ui.design.LightCross
import com.example.ui.design.PillToggle
import com.example.ui.design.aurisGlass
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisType

@Composable
fun OnboardingScreen(
    timedLyricsEnabled: Boolean,
    hasAudioPermission: Boolean,
    onToggleTimedLyrics: (Boolean) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onEnter: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "water_breath")
    val drift by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "water_scale",
    )

    val deepBackdrop = Color(0xFF0B0F17)
    val heroInk = Color(0xFFF1F5F9)
    val heroSubInk = Color(0xFF94A3B8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(deepBackdrop),
    ) {
        Image(
            painter = painterResource(R.drawable.img_welcome_water),
            contentDescription = "Dark ocean water at night",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = drift
                    scaleY = drift
                    alpha = 0.68f
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            deepBackdrop.copy(alpha = 0.72f),
                            deepBackdrop.copy(alpha = 0.38f),
                            deepBackdrop.copy(alpha = 0.88f),
                            deepBackdrop,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "EDITION ${com.example.BuildConfig.VERSION_NAME} · SOUND FIRST",
                style = AurisType.MicroCaps.copy(color = AurisColors.Accent),
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LightCross(size = 56.dp, tint = AurisColors.Accent, glow = true)
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "AKARI",
                    style = AurisType.RoomScript.copy(fontSize = 68.sp, lineHeight = 72.sp, color = heroInk),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    style = AurisType.EditorialBody.copy(color = heroSubInk),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aurisGlass(RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(text = "TIMED LYRICS", style = AurisType.CapsuleCaps)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Word-by-word verses from LRCLIB & community libraries",
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    PillToggle(
                        checked = timedLyricsEnabled,
                        onCheckedChange = onToggleTimedLyrics,
                        testTag = "onboarding_lyrics_toggle",
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aurisGlass(RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(text = "ON THIS PHONE", style = AurisType.CapsuleCaps)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (hasAudioPermission) "Local music library connected" else "Allow access to play FLAC & MP3 files on device",
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    PillToggle(
                        checked = hasAudioPermission,
                        onCheckedChange = { if (!hasAudioPermission) onRequestAudioPermission() },
                        testTag = "onboarding_local_toggle",
                    )
                }

                Spacer(Modifier.height(8.dp))

                GlassPillButton(
                    text = stringResource(R.string.action_enter),
                    onClick = onEnter,
                    filled = true,
                    testTag = "onboarding_enter_button",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
