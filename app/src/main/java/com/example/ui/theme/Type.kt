package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PinyonScript = FontFamily(
    Font(R.font.pinyon_script, FontWeight.Normal),
)

val EbGaramond = FontFamily(
    Font(R.font.eb_garamond, FontWeight.Normal),
    Font(R.font.eb_garamond, FontWeight.Medium),
    Font(R.font.eb_garamond, FontWeight.SemiBold),
)

val Montserrat = FontFamily(
    Font(R.font.montserrat, FontWeight.Light),
    Font(R.font.montserrat, FontWeight.Normal),
    Font(R.font.montserrat, FontWeight.Medium),
    Font(R.font.montserrat, FontWeight.SemiBold),
    Font(R.font.montserrat, FontWeight.Bold),
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
)

object AurisType {
    val RoomScript = TextStyle(
        fontFamily = PinyonScript,
        fontWeight = FontWeight.Normal,
        fontSize = 54.sp,
        lineHeight = 58.sp,
        letterSpacing = 0.sp,
        color = AurisColors.Ink,
    )

    val WordmarkScript = TextStyle(
        fontFamily = PinyonScript,
        fontWeight = FontWeight.Normal,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        color = AurisColors.Ink,
    )

    val SectionEditorial = TextStyle(
        fontFamily = EbGaramond,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
        color = AurisColors.Ink,
    )

    val EditorialSub = TextStyle(
        fontFamily = EbGaramond,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = AurisColors.InkSecondary,
    )

    val EditorialBody = TextStyle(
        fontFamily = EbGaramond,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        color = AurisColors.InkSecondary,
    )

    val TrackTitle = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.25.sp,
        color = AurisColors.Ink,
    )

    val TrackSubtitle = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        color = AurisColors.InkSecondary,
    )

    val MicroCaps = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.8.sp,
        color = AurisColors.InkSecondary,
    )

    val CapsuleCaps = TextStyle(
        fontFamily = Montserrat,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
        color = AurisColors.Ink,
    )

    val MonoData = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.6.sp,
        color = AurisColors.InkSecondary,
    )
}

val AurisMaterialTypography = Typography(
    displayLarge = AurisType.RoomScript,
    headlineMedium = AurisType.SectionEditorial,
    titleMedium = AurisType.TrackTitle,
    bodyLarge = AurisType.EditorialBody,
    bodyMedium = AurisType.TrackSubtitle,
    labelSmall = AurisType.MicroCaps,
)
