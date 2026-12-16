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
    Font(R.font.syne, FontWeight.ExtraBold),
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Light),
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold),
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
    Font(R.font.montserrat, FontWeight.ExtraBold),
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
    MODERN("modern", "Modern", "Condensed bold Plus Jakarta Sans & Syne"),
    EDITORIAL("editorial", "Editorial", "Fraunces serif display & Plus Jakarta Sans"),
    CLASSIC("classic", "Classic", "EB Garamond & Montserrat editorial");

    companion object {
        fun byId(id: String?): AurisFontStyle = entries.firstOrNull { it.id == id } ?: MODERN
    }
}

/**
 * AKARI v3.0.0 Editorial & Tactile Display Typography.
 * Bold uppercase condensed-feel titles (`letterSpacing = 0.8.sp`, ExtraBold),
 * clean medium section headers (`15.sp`), and crisp slate metadata.
 */
object AurisType {
    var fontStyle by mutableStateOf(AurisFontStyle.MODERN)

    private val displayFamily: FontFamily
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
            fontWeight = FontWeight.ExtraBold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.8.sp,
            color = AurisColors.Ink,
        )

    val WordmarkScript: TextStyle
        get() = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.8.sp,
            color = AurisColors.Ink,
        )

    val DisplayTrack: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            lineHeight = 27.sp,
            letterSpacing = 0.8.sp,
            color = AurisColors.Ink,
        )

    val SectionEditorial: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.2.sp,
            color = AurisColors.Ink,
        )

    val SectionHeader: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp,
            color = AurisColors.Ink,
        )

    val EditorialSub: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontStyle = if (fontStyle == AurisFontStyle.CLASSIC) FontStyle.Italic else FontStyle.Normal,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = AurisColors.InkSecondary,
        )

    val EditorialBody: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = AurisColors.InkSecondary,
        )

    val TrackTitle: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.15.sp,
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
            letterSpacing = 1.4.sp,
            color = AurisColors.InkSecondary,
        )

    val CapsuleCaps: TextStyle
        get() = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.8.sp,
            color = AurisColors.Ink,
        )

    val MonoData: TextStyle
        get() = TextStyle(
            fontFamily = monoFamily,
            fontWeight = FontWeight.Medium,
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