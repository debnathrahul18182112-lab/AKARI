package com.example.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.BiquadCoeffs
import com.example.model.EqFilter
import com.example.model.EqProfile
import com.example.model.EqShape
import com.example.model.EqTunings
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

@Immutable
data class StudioAudioConfig(
    val enabled: Boolean = true,
    val vocalClarityDb: Float = 2.0f,
    val bassDepthDb: Float = 1.5f,
    val stereoWidth: Float = 0.28f,
) {
    val isActive: Boolean
        get() = enabled && (vocalClarityDb > 0.05f || bassDepthDb > 0.05f || stereoWidth > 0.02f)
}

/**
 * Studio-grade Parametric Biquad Equaliser + Voice Clarity & Spatial DSP running inside Media3's AudioSink.
 * - Keeps all AutoEq & custom parametric EQ profiles intact.
 * - Adds Vocal Presence Clarity (240 Hz mud cleanup + 3.1 kHz voice focus + 10.5 kHz hi-res air),
 *   Sub-Bass Depth (72 Hz low-shelf), Mid/Side Stereo Soundstage widening (keeping vocals dead-center),
 *   and a transparent soft-knee mastering limiter (`tanh`) so audio sounds richer and louder with zero clipping.
 * - True zero-cost bit-transparent bypass when both EQ is flat and Studio Enhancer is off.
 */
@OptIn(UnstableApi::class)
class EqualiserProcessor : BaseAudioProcessor() {

    private class CompiledChain(
        val coeffs: List<BiquadCoeffs>,
        val preGain: Double,
        val stereoWidth: Double,
        val active: Boolean,
    )

    private val desiredProfile = AtomicReference(EqTunings.FLAT)
    private val desiredStudio = AtomicReference(StudioAudioConfig())

    @Volatile
    private var compiled: CompiledChain = CompiledChain(emptyList(), 1.0, 0.0, false)
    @Volatile
    private var currentSampleRate: Int = 48000
    @Volatile
    private var channelCount: Int = 2

    // State arrays [filterIndex][channelIndex]
    private var z1: Array<DoubleArray> = emptyArray()
    private var z2: Array<DoubleArray> = emptyArray()
    @Volatile
    private var needsRecompile: Boolean = true

    fun setProfile(profile: EqProfile) {
        desiredProfile.set(profile)
        needsRecompile = true
    }

    fun setStudioConfig(config: StudioAudioConfig) {
        desiredStudio.set(config)
        needsRecompile = true
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        currentSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount.coerceIn(1, 8)
        recompile(resetState = true)
        return inputAudioFormat
    }

    override fun onFlush() {
        clearDelayLines()
    }

    override fun onReset() {
        clearDelayLines()
    }

    private fun recompile(resetState: Boolean) {
        needsRecompile = false
        val profile = desiredProfile.get()
        val studio = desiredStudio.get()

        if (profile.isFlat && !studio.isActive) {
            compiled = CompiledChain(emptyList(), 1.0, 0.0, false)
            if (resetState) clearDelayLines()
            return
        }

        val sr = currentSampleRate.toDouble()
        val combinedFilters = buildList {
            if (!profile.isFlat) {
                addAll(profile.filters.filter { abs(it.gainDb) >= 0.05 })
            }
            if (studio.enabled) {
                val vocal = studio.vocalClarityDb.coerceIn(0f, 6f).toDouble()
                if (vocal > 0.05) {
                    // Clean low-mid boxiness so voices cut through cleanly
                    add(EqFilter(EqShape.PK, 240.0, -vocal * 0.28, 1.15))
                    // Core vocal presence & articulation band
                    add(EqFilter(EqShape.PK, 3100.0, vocal, 0.85))
                    // Hi-res breath & acoustic air shimmer
                    add(EqFilter(EqShape.HSC, 10500.0, vocal * 0.36, 0.707))
                }
                val bass = studio.bassDepthDb.coerceIn(0f, 6f).toDouble()
                if (bass > 0.05) {
                    // Tight sub-bass punch below vocal fundamentals
                    add(EqFilter(EqShape.LSC, 72.0, bass, 0.75))
                }
            }
        }

        val coeffs = combinedFilters.map { BiquadCoeffs.design(it, sr) }

        // Smart dynamic headroom: protects peaks without making the mix feel quiet
        val eqPeak = if (!profile.isFlat) profile.peakBoostDb(sr).coerceAtLeast(0.0) else 0.0
        val studioBoost = if (studio.enabled) {
            maxOf(studio.vocalClarityDb.toDouble(), studio.bassDepthDb.toDouble()) * 0.42
        } else 0.0
        val totalAttenuationDb = (eqPeak * 0.75 + studioBoost).coerceAtMost(8.5)
        val preGain = if (totalAttenuationDb > 0.1) 10.0.pow(-totalAttenuationDb / 20.0) else 1.0

        val width = if (studio.enabled) studio.stereoWidth.coerceIn(0f, 1f).toDouble() else 0.0

        if (resetState || z1.size != coeffs.size || (z1.isNotEmpty() && z1[0].size != channelCount)) {
            z1 = Array(coeffs.size) { DoubleArray(channelCount) }
            z2 = Array(coeffs.size) { DoubleArray(channelCount) }
        }

        compiled = CompiledChain(
            coeffs = coeffs,
            preGain = preGain,
            stereoWidth = width,
            active = coeffs.isNotEmpty() || width > 0.02,
        )
    }

    private fun clearDelayLines() {
        for (row in z1) row.fill(0.0)
        for (row in z2) row.fill(0.0)
    }

    /** Transparent soft-knee mastering limiter: linear up to 0.86, smooth tanh saturation above. */
    private fun softLimit(x: Double): Double {
        val ax = abs(x)
        if (ax <= 0.86) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        return sign * (0.86 + 0.14 * tanh((ax - 0.86) / 0.14))
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (needsRecompile) recompile(resetState = false)
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val chain = compiled
        val out = replaceOutputBuffer(remaining)

        if (!chain.active) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val chCount = channelCount
        val coeffs = chain.coeffs
        val preGain = chain.preGain
        val width = chain.stereoWidth
        val applyStereo = chCount == 2 && width > 0.02
        val sideGain = 1.0 + width * 0.55

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = chCount * 4
                val frames = remaining / frameBytes
                if (applyStereo) {
                    for (f in 0 until frames) {
                        var l = inputBuffer.float.toDouble() * preGain
                        var r = inputBuffer.float.toDouble() * preGain
                        for (bi in coeffs.indices) {
                            val c = coeffs[bi]
                            val yl = c.b0 * l + z1[bi][0]
                            z1[bi][0] = c.b1 * l - c.a1 * yl + z2[bi][0]
                            z2[bi][0] = c.b2 * l - c.a2 * yl
                            l = yl

                            val yr = c.b0 * r + z1[bi][1]
                            z1[bi][1] = c.b1 * r - c.a1 * yr + z2[bi][1]
                            z2[bi][1] = c.b2 * r - c.a2 * yr
                            r = yr
                        }
                        val mid = (l + r) * 0.5
                        val side = (l - r) * 0.5 * sideGain
                        out.putFloat(softLimit(mid + side).toFloat())
                        out.putFloat(softLimit(mid - side).toFloat())
                    }
                } else {
                    for (f in 0 until frames) {
                        for (ch in 0 until chCount) {
                            var sample = inputBuffer.float.toDouble() * preGain
                            for (bi in coeffs.indices) {
                                val c = coeffs[bi]
                                val y = c.b0 * sample + z1[bi][ch]
                                z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                                z2[bi][ch] = c.b2 * sample - c.a2 * y
                                sample = y
                            }
                            out.putFloat(softLimit(sample).toFloat())
                        }
                    }
                }
            }
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = chCount * 2
                val frames = remaining / frameBytes
                if (applyStereo) {
                    for (f in 0 until frames) {
                        var l = (inputBuffer.short.toDouble() / 32768.0) * preGain
                        var r = (inputBuffer.short.toDouble() / 32768.0) * preGain
                        for (bi in coeffs.indices) {
                            val c = coeffs[bi]
                            val yl = c.b0 * l + z1[bi][0]
                            z1[bi][0] = c.b1 * l - c.a1 * yl + z2[bi][0]
                            z2[bi][0] = c.b2 * l - c.a2 * yl
                            l = yl

                            val yr = c.b0 * r + z1[bi][1]
                            z1[bi][1] = c.b1 * r - c.a1 * yr + z2[bi][1]
                            z2[bi][1] = c.b2 * r - c.a2 * yr
                            r = yr
                        }
                        val mid = (l + r) * 0.5
                        val side = (l - r) * 0.5 * sideGain
                        out.putShort((softLimit(mid + side) * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                        out.putShort((softLimit(mid - side) * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                    }
                } else {
                    for (f in 0 until frames) {
                        for (ch in 0 until chCount) {
                            var sample = (inputBuffer.short.toDouble() / 32768.0) * preGain
                            for (bi in coeffs.indices) {
                                val c = coeffs[bi]
                                val y = c.b0 * sample + z1[bi][ch]
                                z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                                z2[bi][ch] = c.b2 * sample - c.a2 * y
                                sample = y
                            }
                            val pcm = (softLimit(sample) * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                            out.putShort(pcm)
                        }
                    }
                }
            }
            else -> out.put(inputBuffer)
        }
        out.flip()
    }
}
