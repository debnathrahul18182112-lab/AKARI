package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class EqKind {
    TUNING,
    HEADPHONE,
    IMPORTED,
}

enum class EqShape {
    PK,
    LSC,
    HSC,
}

@Immutable
data class EqFilter(
    val shape: EqShape,
    val frequencyHz: Double,
    val gainDb: Double,
    val q: Double,
)

@Immutable
data class EqProfile(
    val id: String,
    val name: String,
    val brand: String? = null,
    val by: String? = null,
    val note: String? = null,
    val kind: EqKind,
    val filters: List<EqFilter>,
) {
    val isFlat: Boolean
        get() = filters.isEmpty() || filters.all { kotlin.math.abs(it.gainDb) < 0.05 }

    /** Peak boost in dB across the audible band, used to compute zero-clipping headroom. */
    fun peakBoostDb(sampleRate: Double = 48000.0): Double {
        if (isFlat) return 0.0
        var peak = 0.0
        val steps = 96
        val logMin = log10(20.0)
        val logMax = log10(20000.0)
        for (i in 0..steps) {
            val f = 10.0.pow(logMin + (logMax - logMin) * i / steps)
            val db = responseDb(f, sampleRate)
            if (db > peak) peak = db
        }
        return peak
    }

    /** Exact cascaded biquad magnitude response in dB at frequency [freqHz]. */
    fun responseDb(freqHz: Double, sampleRate: Double = 48000.0): Double {
        if (filters.isEmpty()) return 0.0
        val w = 2.0 * PI * freqHz / sampleRate
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)
        var totalMagSq = 1.0
        for (filter in filters) {
            if (kotlin.math.abs(filter.gainDb) < 0.01) continue
            val c = BiquadCoeffs.design(filter, sampleRate)
            val numRe = c.b0 + c.b1 * cosW + c.b2 * cos2W
            val numIm = -c.b1 * sinW - c.b2 * sin2W
            val denRe = 1.0 + c.a1 * cosW + c.a2 * cos2W
            val denIm = -c.a1 * sinW - c.a2 * sin2W
            val numSq = numRe * numRe + numIm * numIm
            val denSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
            totalMagSq *= (numSq / denSq)
        }
        return 10.0 * log10(totalMagSq.coerceAtLeast(1e-18))
    }
}

data class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    companion object {
        /** RBJ Audio EQ Cookbook normalised biquad coefficients. */
        fun design(filter: EqFilter, sampleRate: Double): BiquadCoeffs {
            val nyquist = sampleRate * 0.49
            val fc = filter.frequencyHz.coerceIn(15.0, nyquist)
            val q = filter.q.coerceIn(0.15, 18.0)
            val a = 10.0.pow(filter.gainDb / 40.0)
            val w0 = 2.0 * PI * fc / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)

            val b0: Double
            val b1: Double
            val b2: Double
            val a0: Double
            val a1: Double
            val a2: Double

            when (filter.shape) {
                EqShape.PK -> {
                    b0 = 1.0 + alpha * a
                    b1 = -2.0 * cosW0
                    b2 = 1.0 - alpha * a
                    a0 = 1.0 + alpha / a
                    a1 = -2.0 * cosW0
                    a2 = 1.0 - alpha / a
                }
                EqShape.LSC -> {
                    val sqrtA2Alpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + sqrtA2Alpha)
                    b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - sqrtA2Alpha)
                    a0 = (a + 1.0) + (a - 1.0) * cosW0 + sqrtA2Alpha
                    a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                    a2 = (a + 1.0) + (a - 1.0) * cosW0 - sqrtA2Alpha
                }
                EqShape.HSC -> {
                    val sqrtA2Alpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + sqrtA2Alpha)
                    b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - sqrtA2Alpha)
                    a0 = (a + 1.0) - (a - 1.0) * cosW0 + sqrtA2Alpha
                    a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                    a2 = (a + 1.0) - (a - 1.0) * cosW0 - sqrtA2Alpha
                }
            }
            return BiquadCoeffs(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0,
            )
        }
    }
}

object EqTunings {
    val FLAT = EqProfile(
        id = "tuning:flat",
        name = "Flat",
        note = "True bypass — untouched signal.",
        kind = EqKind.TUNING,
        filters = emptyList(),
    )

    val ALL: List<EqProfile> = listOf(
        FLAT,
        EqProfile(
            id = "tuning:harman",
            name = "Harman",
            note = "Sub-bass lift with smooth upper-mid clarity.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 105.0, 4.0, 0.7),
                EqFilter(EqShape.PK, 240.0, -1.2, 0.8),
                EqFilter(EqShape.PK, 3000.0, 1.5, 1.1),
                EqFilter(EqShape.HSC, 10000.0, 0.8, 0.7),
            ),
        ),
        EqProfile(
            id = "tuning:warm",
            name = "Warm",
            note = "Full low mids and gently softened treble.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 120.0, 3.2, 0.65),
                EqFilter(EqShape.PK, 350.0, 1.4, 0.9),
                EqFilter(EqShape.HSC, 7500.0, -2.5, 0.7),
            ),
        ),
        EqProfile(
            id = "tuning:bright",
            name = "Bright",
            note = "Airy upper harmonics and crisp transients.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 90.0, -1.0, 0.7),
                EqFilter(EqShape.PK, 3500.0, 2.0, 1.2),
                EqFilter(EqShape.HSC, 9500.0, 3.2, 0.7),
            ),
        ),
        EqProfile(
            id = "tuning:bass",
            name = "Deep Bass",
            note = "Clean sub-bass weight without muddying vocals.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 85.0, 5.5, 0.7),
                EqFilter(EqShape.PK, 260.0, -1.6, 1.0),
            ),
        ),
        EqProfile(
            id = "tuning:vocal",
            name = "Intimate Vocal",
            note = "Forward midrange presence for acoustic and voice.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 100.0, -1.2, 0.7),
                EqFilter(EqShape.PK, 1200.0, 2.2, 0.9),
                EqFilter(EqShape.PK, 3200.0, 1.8, 1.3),
                EqFilter(EqShape.HSC, 10000.0, -1.0, 0.7),
            ),
        ),
        EqProfile(
            id = "tuning:late_night",
            name = "Late Night",
            note = "Equal-loudness contour for low-volume listening.",
            kind = EqKind.TUNING,
            filters = listOf(
                EqFilter(EqShape.LSC, 110.0, 4.5, 0.65),
                EqFilter(EqShape.PK, 1800.0, -1.5, 0.8),
                EqFilter(EqShape.HSC, 8000.0, 2.8, 0.7),
            ),
        ),
    )
}

object EqTextParser {
    private val filterRegex = Regex(
        """Filter\s+\d+:\s+ON\s+(PK|LSC|HSC|LS|HS)\s+Fc\s+([\d.]+)\s+Hz\s+Gain\s+([+-]?[\d.]+)\s+dB(?:\s+Q\s+([\d.]+))?""",
        RegexOption.IGNORE_CASE,
    )
    private val graphicRegex = Regex("""GraphicEQ:\s*(.+)""", RegexOption.IGNORE_CASE)

    fun parse(name: String, rawText: String): EqProfile? {
        val parametric = filterRegex.findAll(rawText).mapNotNull { m ->
            val shapeStr = m.groupValues[1].uppercase()
            val shape = when (shapeStr) {
                "LSC", "LS" -> EqShape.LSC
                "HSC", "HS" -> EqShape.HSC
                else -> EqShape.PK
            }
            val fc = m.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
            val gain = m.groupValues[3].toDoubleOrNull() ?: return@mapNotNull null
            val q = m.groupValues[4].toDoubleOrNull() ?: if (shape == EqShape.PK) 1.41 else 0.7
            EqFilter(shape, fc, gain, q)
        }.toList()

        if (parametric.isNotEmpty()) {
            return EqProfile(
                id = "imported:${System.currentTimeMillis()}",
                name = name.removeSuffix(".txt").trim().ifBlank { "Imported EQ" },
                by = "Imported",
                kind = EqKind.IMPORTED,
                filters = parametric.take(16),
            )
        }

        // Wavelet GraphicEQ format: "GraphicEQ: 25 -1.2; 40 0.5; ..."
        val graphicMatch = graphicRegex.find(rawText) ?: return null
        val pairs = graphicMatch.groupValues[1].split(";").mapNotNull { entry ->
            val parts = entry.trim().split(Regex("\\s+"))
            if (parts.size < 2) return@mapNotNull null
            val f = parts[0].toDoubleOrNull() ?: return@mapNotNull null
            val g = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            f to g
        }
        if (pairs.isEmpty()) return null
        // Pick up to 10 evenly spaced bands as peaking filters
        val stride = (pairs.size / 10).coerceAtLeast(1)
        val sampled = pairs.filterIndexed { idx, _ -> idx % stride == 0 }.take(10).map { (f, g) ->
            EqFilter(EqShape.PK, f, g, 1.41)
        }
        return EqProfile(
            id = "imported:${System.currentTimeMillis()}",
            name = name.removeSuffix(".txt").trim().ifBlank { "Wavelet EQ" },
            by = "Wavelet",
            kind = EqKind.IMPORTED,
            filters = sampled,
        )
    }
}
