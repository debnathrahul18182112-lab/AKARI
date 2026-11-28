package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SyneFont = FontFamily(
    Font(R.font.syne, FontWeight.Normal),
    Font(R.font.syne, FontWeight.Medium),
    Font(R.font.syne, FontWeight.SemiBold),
    Font(R.font.syne, FontWeight.Bold),
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Light),
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val FrauncesFont = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal),
    Font(R.font.fraunces, FontWeight.Medium),
    Font(R.font.fraunces, FontWeight.SemiBold),
)

val SpaceMonoFont = FontFamily(
    Font(R.font.space_mono, FontWeight.Normal),
    Font(R.font.space_mono, FontWeight.Bold),
)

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

enum class AurisFontStyle(
    val id: String,
    val label: String,
    val tagline: String,
) {
    MODERN("modern", "Modern", "Syne display & Plus Jakarta Sans"),
    EDITORIAL("editorial", "Editorial", "Fraunces serif & Plus Jakarta Sans"),
    CLASSIC("classic", "Classic", "Pinyon Script & EB Garamond");

    companion object {
        fun byId(id: String?): AurisFontStyle = entries.firstOrNull { it.id == id } ?: MODERN
    }
}

/**
 * Dynamic typography tokens backed by [fontStyle] and [AurisColors.theme].
 * Switching font style or theme recomposes every text style live without restart.
 */
object AurisType {
    var fontStyle by mutableStateOf(AurisFontStyle.MODERN)

    private val displayFamily: FontFamily
        get() = when (fontStyle) {
            AurisFontStyle.MODERN -> SyneFont
            AurisFontStyle.EDITORIAL -> FrauncesFont
            AurisFontStyle.CLASSIC -> PinyonScript
        }

    private val editorialFamily: FontFamily
        get() = when (fontStyle) {
            AurisFontStyle.MODERN -> SyneFont
            AurisFontStyle.EDITORIAL -> FrauncesFont
            AurisFontStyle.CLASSIC -> EbGaramond
        }

    private val uiFamily: FontFamily
        get() = when (fontStyle) {
            AurisFontStyle.MODERN -> PlusJakartaSans
            AurisFontStyle.EDITORIAL -> PlusJakartaSans
            AurisFontStyle.CLASSIC -> Montserrat
        }

    private val monoFamily: FontFamily
        get() = when (fontStyle) {
            AurisFontStyle.CLASSIC -> JetBrainsMono
            else -> SpaceMonoFont
        }

    val RoomScript: TextStyle
        get() = TextStyle(
            fontFamily = displayFamily,
            fontWeight = if (fontStyle == AurisFontStyle.MODERN) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (fontStyle == AurisFontStyle.CLASSIC) 54.sp else 40.sp,
            lineHeight = if (fontStyle == AurisFontStyle.CLASSIC) 58.sp else 46.sp,
            letterSpacing = if (fontStyle == AurisFontStyle.MODERN) (-1.0).sp else (-0.3).sp,
            color = AurisColors.Ink,
        )

    val WordmarkScript: TextStyle
        get() = TextStyle(
            fontFamily = displayFamily,
            fontWeight = if (fontStyle == AurisFontStyle.MODERN) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (fontStyle == AurisFontStyle.CLASSIC) 44.sp else 36.sp,
            lineHeight = if (fontStyle == AurisFontStyle.CLASSIC) 48.sp else 42.sp,
            letterSpacing = if (fontStyle == AurisFontStyle.MODERN) (-0.8).sp else 0.sp,
            color = AurisColors.Ink,
        )

    val SectionEditorial: TextStyle
        get() = TextStyle(
            fontFamily = editorialFamily,
            fontWeight = if (fontStyle == AurisFontStyle.MODERN) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = if (fontStyle == AurisFontStyle.MODERN) 23.sp else 26.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp,
            color = AurisColors.Ink,
        )

    val EditorialSub: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontStyle = if (fontStyle == AurisFontStyle.CLASSIC) FontStyle.Italic else FontStyle.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = AurisColors.InkSecondary,
        )

    val EditorialBody: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = AurisColors.InkSecondary,
        )

    val TrackTitle: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.1.sp,
            color = AurisColors.Ink,
        )

    val TrackSubtitle: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.15.sp,
            color = AurisColors.InkSecondary,
        )

    val MicroCaps: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            letterSpacing = 1.6.sp,
            color = AurisColors.InkSecondary,
        )

    val CapsuleCaps: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 1.2.sp,
            color = AurisColors.Ink,
        )

    val MonoData: TextStyle
        get() = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.4.sp,
            color = AurisColors.InkSecondary,
        )
}

fun aurisMaterialTypography(): Typography = Typography(
    displayLarge = AurisType.RoomScript,
    headlineMedium = AurisType.SectionEditorial,
    titleMedium = AurisType.TrackTitle,
    bodyLarge = AurisType.EditorialBody,
    bodyMedium = AurisType.TrackSubtitle,
    labelSmall = AurisType.MicroCaps,
)
