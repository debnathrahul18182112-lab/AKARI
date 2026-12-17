package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Light),
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold),
)

enum class AurisFontStyle(
    val id: String,
    val label: String,
    val tagline: String,
) {
    MODERN("modern", "Plus Jakarta Sans", "Clean geometric typography across Alya Beat");

    companion object {
        fun byId(@Suppress("UNUSED_PARAMETER") id: String?): AurisFontStyle = MODERN
    }
}

/**
 * AKARI Phase 1 Typography:
 * - Single app-wide font family: Plus Jakarta Sans
 * - Strict 12sp minimum text size across all styles
 */
object AurisType {
    var fontStyle by mutableStateOf(AurisFontStyle.MODERN)

    val RoomScript: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.4.sp,
            color = AurisColors.Ink,
        )

    val WordmarkScript: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = 0.5.sp,
            color = AurisColors.Ink,
        )

    val DisplayTrack: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.2.sp,
            color = AurisColors.Ink,
        )

    val SectionEditorial: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp,
            color = AurisColors.Ink,
        )

    val SectionHeader: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.1.sp,
            color = AurisColors.Ink,
        )

    val EditorialSub: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AurisColors.InkSecondary,
        )

    val EditorialBody: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = AurisColors.InkSecondary,
        )

    val TrackTitle: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            color = AurisColors.Ink,
        )

    val TrackSubtitle: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.1.sp,
            color = AurisColors.InkSecondary,
        )

    val MicroCaps: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.8.sp,
            color = AurisColors.InkSecondary,
        )

    val CapsuleCaps: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
            color = AurisColors.Ink,
        )

    val MonoData: TextStyle
        get() = TextStyle(
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp,
            color = AurisColors.InkSecondary,
        )
}

fun aurisMaterialTypography(): Typography = Typography(
    displayLarge = AurisType.RoomScript,
    headlineLarge = AurisType.DisplayTrack,
    headlineMedium = AurisType.SectionEditorial,
    titleLarge = AurisType.SectionEditorial,
    titleMedium = AurisType.TrackTitle,
    titleSmall = AurisType.EditorialSub,
    bodyLarge = AurisType.EditorialBody,
    bodyMedium = AurisType.TrackSubtitle,
    bodySmall = AurisType.TrackSubtitle.copy(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = AurisType.CapsuleCaps,
    labelMedium = AurisType.MicroCaps,
    labelSmall = AurisType.MicroCaps,
)