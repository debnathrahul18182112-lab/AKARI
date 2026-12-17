package com.example.player

import android.os.SystemClock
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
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
 * Studio-grade Parametric Biquad Equaliser + Voice Clarity & Spatial DSP + Real-Time PCM Visualizer
 * running directly inside Media3's AudioSink (no RECORD_AUDIO permission required).
 * - Keeps all AutoEq & custom parametric EQ profiles intact.
 * - Adds Vocal Presence Clarity (240 Hz mud cleanup + 3.1 kHz voice focus + 10.5 kHz hi-res air),
 *   Sub-Bass Depth (72 Hz low-shelf), Mid/Side Stereo Soundstage widening (keeping vocals dead-center),
 *   and a transparent soft-knee mastering limiter (`tanh`) so audio sounds richer and louder with zero clipping.
 * - Computes 40 normalized real-time frequency/energy bars directly from the live PCM buffer (~45 FPS)
 *   only while UI subscribers are attached, ensuring minimal CPU cost during background playback.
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

    // Real-time PCM visualizer state (audio-thread owned, zero per-sample allocations)
    private val _visualizerLevels = MutableStateFlow(FloatArray(VISUALIZER_BAR_COUNT))
    val visualizerLevels: StateFlow<FloatArray> = _visualizerLevels.asStateFlow()

    private val pcmRing = FloatArray(FFT_SIZE)
    private var pcmRingWritePos: Int = 0
    private var pcmSamplesCollected: Int = 0
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val smoothedBars = FloatArray(VISUALIZER_BAR_COUNT)
    private var runningPeak: Float = 0.25f
    private var lastEmitElapsedMs: Long = 0L

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val barEnvelope = FloatArray(VISUALIZER_BAR_COUNT) { i ->
        val norm = i.toFloat() / (VISUALIZER_BAR_COUNT - 1).toFloat()
        // Sculpted soundwave silhouette: lush multi-peak center with graceful tapered wings
        val edgeTaper = sin(norm * PI).toFloat().pow(0.52f).coerceIn(0.22f, 1.0f)
        val organicWave = 0.84f + 0.16f * sin(norm * PI * 3.0).toFloat().let { abs(it) }
        (edgeTaper * organicWave).coerceIn(0.24f, 1.0f)
    }

    fun setProfile(profile: EqProfile) {
        desiredProfile.set(profile)
        needsRecompile = true
    }

    fun setStudioConfig(config: StudioAudioConfig) {
        desiredStudio.set(config)
        needsRecompile = true
    }

    fun resetVisualizer() {
        smoothedBars.fill(0f)
        pcmRing.fill(0f)
        pcmRingWritePos = 0
        pcmSamplesCollected = 0
        runningPeak = 0.25f
        lastEmitElapsedMs = 0L
        _visualizerLevels.value = FloatArray(VISUALIZER_BAR_COUNT)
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
        resetVisualizer()
    }

    override fun onReset() {
        clearDelayLines()
        resetVisualizer()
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

        // Gentle headroom scaling (max 3.0 dB cut) paired with soft-knee limiter keeps EQ punchy and loud
        val eqPeak = if (!profile.isFlat) profile.peakBoostDb(sr).coerceAtLeast(0.0) else 0.0
        val studioBoost = if (studio.enabled) {
            maxOf(studio.vocalClarityDb.toDouble(), studio.bassDepthDb.toDouble()) * 0.35
        } else 0.0
        val totalAttenuationDb = (eqPeak * 0.35 + studioBoost).coerceAtMost(3.0)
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

    private inline fun pushVisualizerSample(mono: Float) {
        pcmRing[pcmRingWritePos] = mono
        pcmRingWritePos = (pcmRingWritePos + 1) and (FFT_SIZE - 1)
        if (pcmSamplesCollected < FFT_SIZE) pcmSamplesCollected++
    }

    private fun tapBypassBufferForVisualizer(inputBuffer: ByteBuffer, encoding: Int, chCount: Int) {
        val dup = inputBuffer.duplicate().order(inputBuffer.order())
        val rem = dup.remaining()
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = chCount * 4
                val frames = rem / frameBytes
                if (frames <= 0) return
                // If buffer is larger than FFT_SIZE, only sample the most recent FFT_SIZE frames
                val startFrame = (frames - FFT_SIZE).coerceAtLeast(0)
                if (startFrame > 0) dup.position(dup.position() + startFrame * frameBytes)
                for (f in startFrame until frames) {
                    var sum = 0f
                    for (ch in 0 until chCount) sum += dup.float
                    pushVisualizerSample(sum / chCount)
                }
            }
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = chCount * 2
                val frames = rem / frameBytes
                if (frames <= 0) return
                val startFrame = (frames - FFT_SIZE).coerceAtLeast(0)
                if (startFrame > 0) dup.position(dup.position() + startFrame * frameBytes)
                for (f in startFrame until frames) {
                    var sum = 0f
                    for (ch in 0 until chCount) sum += dup.short / 32768f
                    pushVisualizerSample(sum / chCount)
                }
            }
        }
    }

    private fun maybeEmitVisualizer() {
        if (pcmSamplesCollected < FFT_SIZE / 2) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastEmitElapsedMs < VISUALIZER_MIN_INTERVAL_MS) return
        lastEmitElapsedMs = now

        // Copy ring buffer in chronological order with Hann window + compute frame RMS energy
        var rmsAcc = 0.0
        var readIdx = pcmRingWritePos
        for (i in 0 until FFT_SIZE) {
            val s = pcmRing[readIdx]
            rmsAcc += (s * s).toDouble()
            fftReal[i] = s * hannWindow[i]
            fftImag[i] = 0f
            readIdx = (readIdx + 1) and (FFT_SIZE - 1)
        }
        val rms = sqrt(rmsAcc / FFT_SIZE).toFloat()

        // In-place Radix-2 Cooley-Tukey FFT (512 points)
        fftRadix2(fftReal, fftImag)

        // Map bins logarithmically across 40 perceptual frequency bands (55 Hz -> 14 kHz)
        val half = FFT_SIZE / 2
        val sr = currentSampleRate.toFloat().coerceAtLeast(8000f)
        val minFreq = 55f
        val maxFreq = (sr * 0.42f).coerceAtMost(14_000f)
        val logRatio = ln(maxFreq / minFreq)

        var frameMax = 0.001f
        val rawBands = FloatArray(VISUALIZER_BAR_COUNT)
        for (b in 0 until VISUALIZER_BAR_COUNT) {
            val f0 = minFreq * kotlin.math.exp((b.toFloat() / VISUALIZER_BAR_COUNT) * logRatio)
            val f1 = minFreq * kotlin.math.exp(((b + 1).toFloat() / VISUALIZER_BAR_COUNT) * logRatio)
            val bin0 = ((f0 * FFT_SIZE) / sr).toInt().coerceIn(1, half - 1)
            val bin1 = ((f1 * FFT_SIZE) / sr).toInt().coerceIn(bin0, half - 1)

            var peakMag = 0f
            var sumMag = 0f
            val count = (bin1 - bin0 + 1).coerceAtLeast(1)
            for (k in bin0..bin1) {
                val mag = hypot(fftReal[k].toDouble(), fftImag[k].toDouble()).toFloat() / (FFT_SIZE * 0.25f)
                sumMag += mag
                if (mag > peakMag) peakMag = mag
            }
            val bandEnergy = peakMag * 0.65f + (sumMag / count) * 0.35f
            // Gentle psychoacoustic tilt so vocals and highs stay lively alongside bass
            val trebleLift = 1.0f + (b.toFloat() / VISUALIZER_BAR_COUNT) * 0.72f
            val weighted = bandEnergy * trebleLift
            rawBands[b] = weighted
            if (weighted > frameMax) frameMax = weighted
        }

        // Slow-adapting AGC keeps quiet intros visible and loud choruses punchy without flat-topping
        runningPeak = if (frameMax > runningPeak) {
            runningPeak * 0.65f + frameMax * 0.35f
        } else {
            (runningPeak * 0.965f + frameMax * 0.035f).coerceAtLeast(0.14f)
        }

        val beatBoost = (rms * 1.45f).coerceIn(0f, 0.32f)
        val output = FloatArray(VISUALIZER_BAR_COUNT)
        for (i in 0 until VISUALIZER_BAR_COUNT) {
            val normalized = (rawBands[i] / runningPeak).coerceIn(0f, 1.35f)
            // Perceptual power curve + beat energy + organic soundwave edge envelope
            val shaped = ((normalized.pow(0.72f) * 0.84f + beatBoost * 0.42f) * barEnvelope[i]).coerceIn(0f, 1f)
            // Snappy attack, silky decay directly in the DSP output
            val prev = smoothedBars[i]
            val smooth = if (shaped > prev) {
                prev + (shaped - prev) * 0.56f
            } else {
                prev + (shaped - prev) * 0.26f
            }
            smoothedBars[i] = smooth
            output[i] = smooth
        }

        _visualizerLevels.value = output
    }

    private fun fftRadix2(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val ang = (-2.0 * PI / len)
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until halfLen) {
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val vR = re[i + k + halfLen] * wR - im[i + k + halfLen] * wI
                    val vI = re[i + k + halfLen] * wI + im[i + k + halfLen] * wR
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[i + k + halfLen] = uR - vR
                    im[i + k + halfLen] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (needsRecompile) recompile(resetState = false)
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val captureViz = _visualizerLevels.subscriptionCount.value > 0
        val chain = compiled
        val out = replaceOutputBuffer(remaining)

        if (!chain.active) {
            if (captureViz) {
                tapBypassBufferForVisualizer(inputBuffer, inputAudioFormat.encoding, channelCount)
                maybeEmitVisualizer()
            }
            out.put(inputBuffer)
            out.flip()
            return
        }

        val chCount = channelCount
        val coeffs = chain.coeffs
        val preGain = chain.preGain
        val width = chain.stereoWidth
        val applyStereo = chCount == 2 && width > 0.02
        // Center-channel vocals (mid = (l + r) * 0.5) stay at exact 1.0x unity gain & phase;
        // only subtle stereo ambience side signal is widened, zero vocal cancellation.
        val sideGain = (1.0 + width * 0.55).coerceIn(1.0, 1.55)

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
                        val outL = softLimit(mid + side).toFloat()
                        val outR = softLimit(mid - side).toFloat()
                        out.putFloat(outL)
                        out.putFloat(outR)
                        if (captureViz) pushVisualizerSample((outL + outR) * 0.5f)
                    }
                } else {
                    for (f in 0 until frames) {
                        var monoSum = 0f
                        for (ch in 0 until chCount) {
                            var sample = inputBuffer.float.toDouble() * preGain
                            for (bi in coeffs.indices) {
                                val c = coeffs[bi]
                                val y = c.b0 * sample + z1[bi][ch]
                                z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                                z2[bi][ch] = c.b2 * sample - c.a2 * y
                                sample = y
                            }
                            val limited = softLimit(sample).toFloat()
                            out.putFloat(limited)
                            if (captureViz) monoSum += limited
                        }
                        if (captureViz) pushVisualizerSample(monoSum / chCount)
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
                        val limL = softLimit(mid + side)
                        val limR = softLimit(mid - side)
                        out.putShort((limL * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                        out.putShort((limR * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                        if (captureViz) pushVisualizerSample(((limL + limR) * 0.5).toFloat())
                    }
                } else {
                    for (f in 0 until frames) {
                        var monoSum = 0.0
                        for (ch in 0 until chCount) {
                            var sample = (inputBuffer.short.toDouble() / 32768.0) * preGain
                            for (bi in coeffs.indices) {
                                val c = coeffs[bi]
                                val y = c.b0 * sample + z1[bi][ch]
                                z1[bi][ch] = c.b1 * sample - c.a1 * y + z2[bi][ch]
                                z2[bi][ch] = c.b2 * sample - c.a2 * y
                                sample = y
                            }
                            val limited = softLimit(sample)
                            val pcm = (limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                            out.putShort(pcm)
                            if (captureViz) monoSum += limited
                        }
                        if (captureViz) pushVisualizerSample((monoSum / chCount).toFloat())
                    }
                }
            }
            else -> out.put(inputBuffer)
        }
        out.flip()
        if (captureViz) maybeEmitVisualizer()
    }

    companion object {
        const val VISUALIZER_BAR_COUNT = 40
        private const val FFT_SIZE = 512
        private const val VISUALIZER_MIN_INTERVAL_MS = 22L
    }
}

