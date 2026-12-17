package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.design.LightCross
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.PlusJakartaSans

@Composable
fun OnboardingScreen(
    onEnter: () -> Unit,
) {
    val view = LocalView.current
    val haptics = LocalHapticsEnabled.current

    val crimsonGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF4F0611),
            Color(0xFF1F0109),
            Color(0xFF000000),
        ),
    )
    val crimsonAccent = Color(0xFFD9122F)
    val secondaryInk = Color(0xFFB8AEB0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(crimsonGradient),
    ) {
        // Subtle radial Crimson ambiance behind the AKARI brandmark
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            crimsonAccent.copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    LightCross(size = 44.dp, tint = Color.White, glow = true)
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "AKARI",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    letterSpacing = 2.sp,
                    color = Color.White,
                )

                Spacer(Modifier.height(28.dp))

                Text(
                    text = "Your Music, Clean & Effortless",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Stream smoothly, organize your library, and enjoy tuned audio in one calm, distraction-free player.",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = secondaryInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("onboarding_enter_button")
                    .clip(CircleShape)
                    .background(crimsonAccent, CircleShape)
                    .clickable {
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onEnter()
                    }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Get Started",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                )
            }
        }
    }
}
