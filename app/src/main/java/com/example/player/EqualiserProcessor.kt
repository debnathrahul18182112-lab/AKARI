package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.BiquadCoeffs
import com.example.model.EqProfile
import com.example.model.EqTunings
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.pow

/**
 * Parametric biquad equaliser running inside Media3's AudioSink.
 * - True zero-cost bypass when [EqProfile.isFlat] is true.
 * - Automatic headroom pre-attenuation equal to peak boost so boosted bands never clip.
 * - Double-precision Direct Form II Transposed biquads per channel.
 */
@OptIn(UnstableApi::class)
class EqualiserProcessor : BaseAudioProcessor() {

    private class CompiledChain(
        val coeffs: List<BiquadCoeffs>,
        val headroomGain: Double,
        val active: Boolean,
    )

    private val desiredProfile = AtomicReference(EqTunings.FLAT)
    @Volatile
    private var compiled: CompiledChain = CompiledChain(emptyList(), 1.0, false)
    @Volatile
    private var currentSampleRate: Int = 48000
    @Volatile
    private var channelCount: Int = 2

    // State arrays [filterIndex][channelIndex]
    private var z1: Array<DoubleArray> = emptyArray()
    private var z2: Array<DoubleArray> = emptyArray()
    @Volatile
    private var needsRecompile: Boolean = false

    fun setProfile(profile: EqProfile) {
        desiredProfile.set(profile)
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
        if (profile.isFlat) {
            compiled = CompiledChain(emptyList(), 1.0, false)
            if (resetState) clearDelayLines()
            return
        }
        val sr = currentSampleRate.toDouble()
        val coeffs = profile.filters
            .filter { kotlin.math.abs(it.gainDb) >= 0.05 }
            .map { BiquadCoeffs.design(it, sr) }
        val peakBoost = profile.peakBoostDb(sr).coerceAtLeast(0.0)
        val headroom = if (peakBoost > 0.1) 10.0.pow(-peakBoost / 20.0) else 1.0
        if (resetState || z1.size != coeffs.size || (z1.isNotEmpty() && z1[0].size != channelCount)) {
            z1 = Array(coeffs.size) { DoubleArray(channelCount) }
            z2 = Array(coeffs.size) { DoubleArray(channelCount) }
        }
        compiled = CompiledChain(coeffs, headroom, coeffs.isNotEmpty())
    }

    private fun clearDelayLines() {
        for (row in z1) row.fill(0.0)
        for (row in z2) row.fill(0.0)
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
        val headroom = chain.headroomGain

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = chCount * 4
                val frames = remaining / frameBytes
                for (f in 0 until frames) {
                    for (ch in 0 until chCount) {
                        var sample = inputBuffer.float.toDouble() * headroom
                        for (bi in coeffs.indices) {
                            val c = coeffs[bi]
                            val y = c.b0 * sample + z1[bi][ch]
                            z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                            z2[bi][ch] = c.b2 * sample - c.a2 * y
                            sample = y
                        }
                        out.putFloat(sample.coerceIn(-1.0, 1.0).toFloat())
                    }
                }
            }
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = chCount * 2
                val frames = remaining / frameBytes
                for (f in 0 until frames) {
                    for (ch in 0 until chCount) {
                        var sample = (inputBuffer.short.toDouble() / 32768.0) * headroom
                        for (bi in coeffs.indices) {
                            val c = coeffs[bi]
                            val y = c.b0 * sample + z1[bi][ch]
                            z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                            z2[bi][ch] = c.b2 * sample - c.a2 * y
                            sample = y
                        }
                        val pcm = (sample.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
                        out.putShort(pcm)
                    }
                }
            }
            else -> out.put(inputBuffer)
        }
        out.flip()
    }
}
