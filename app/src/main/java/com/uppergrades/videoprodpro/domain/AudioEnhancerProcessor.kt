package com.uppergrades.videoprodpro.domain

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class ClipAudioStats(
    val activeSpeechRms: Float,
    val recommendedGainLinear: Float,
)

/**
 * Pure-DSP 2nd-order Butterworth high-pass biquad filter (independent state per channel)
 * used to strip low-frequency outdoor wind rumble and handling thumps below ~85 Hz while
 * keeping human vocal fundamentals crisp and natural.
 */
class BiquadHighPassFilter(
    cutoffHz: Double,
    sampleRateHz: Int,
    channelCount: Int,
) {
    private val b0: Double
    private val b1: Double
    private val b2: Double
    private val a1: Double
    private val a2: Double

    private val x1 = DoubleArray(channelCount.coerceAtLeast(1))
    private val x2 = DoubleArray(channelCount.coerceAtLeast(1))
    private val y1 = DoubleArray(channelCount.coerceAtLeast(1))
    private val y2 = DoubleArray(channelCount.coerceAtLeast(1))

    init {
        val sr = sampleRateHz.coerceAtLeast(8_000).toDouble()
        val fc = cutoffHz.coerceIn(20.0, sr * 0.4)
        val omega = 2.0 * PI * fc / sr
        val cosW = cos(omega)
        val sinW = sin(omega)
        val q = 0.7071067811865476 // Butterworth Q = 1 / sqrt(2)
        val alpha = sinW / (2.0 * q)

        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW) / 2.0) / a0
        b1 = -(1.0 + cosW) / a0
        b2 = ((1.0 + cosW) / 2.0) / a0
        a1 = (-2.0 * cosW) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun processSample(channel: Int, x: Double): Double {
        val ch = channel.coerceIn(0, x1.lastIndex)
        val y = b0 * x + b1 * x1[ch] + b2 * x2[ch] - a1 * y1[ch] - a2 * y2[ch]
        x2[ch] = x1[ch]
        x1[ch] = x
        y2[ch] = y1[ch]
        y1[ch] = y
        return y
    }

    fun reset() {
        x1.fill(0.0)
        x2.fill(0.0)
        y1.fill(0.0)
        y2.fill(0.0)
    }
}

/**
 * General-purpose 2nd-order biquad filter (low-pass or peaking EQ) used by [VoiceIsolationFilter]
 * for studio vocal-band shaping (taming harsh room hiss above 7.5 kHz + gentle 2.8 kHz presence).
 */
class BiquadFilter private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
    channelCount: Int,
) {
    private val x1 = DoubleArray(channelCount.coerceAtLeast(1))
    private val x2 = DoubleArray(channelCount.coerceAtLeast(1))
    private val y1 = DoubleArray(channelCount.coerceAtLeast(1))
    private val y2 = DoubleArray(channelCount.coerceAtLeast(1))

    fun processSample(channel: Int, x: Double): Double {
        val ch = channel.coerceIn(0, x1.lastIndex)
        val y = b0 * x + b1 * x1[ch] + b2 * x2[ch] - a1 * y1[ch] - a2 * y2[ch]
        x2[ch] = x1[ch]
        x1[ch] = x
        y2[ch] = y1[ch]
        y1[ch] = y
        return y
    }

    fun reset() {
        x1.fill(0.0)
        x2.fill(0.0)
        y1.fill(0.0)
        y2.fill(0.0)
    }

    companion object {
        fun lowPass(
            cutoffHz: Double,
            sampleRateHz: Int,
            channelCount: Int,
        ): BiquadFilter {
            val sr = sampleRateHz.coerceAtLeast(8_000).toDouble()
            val fc = cutoffHz.coerceIn(200.0, sr * 0.45)
            val omega = 2.0 * PI * fc / sr
            val cosW = cos(omega)
            val sinW = sin(omega)
            val q = 0.7071067811865476
            val alpha = sinW / (2.0 * q)
            val a0 = 1.0 + alpha
            return BiquadFilter(
                b0 = ((1.0 - cosW) / 2.0) / a0,
                b1 = (1.0 - cosW) / a0,
                b2 = ((1.0 - cosW) / 2.0) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha) / a0,
                channelCount = channelCount,
            )
        }

        fun peakingEq(
            centerHz: Double,
            q: Double,
            gainDb: Double,
            sampleRateHz: Int,
            channelCount: Int,
        ): BiquadFilter {
            val sr = sampleRateHz.coerceAtLeast(8_000).toDouble()
            val fc = centerHz.coerceIn(100.0, sr * 0.45)
            val a = Math.pow(10.0, gainDb / 40.0)
            val omega = 2.0 * PI * fc / sr
            val cosW = cos(omega)
            val sinW = sin(omega)
            val alpha = sinW / (2.0 * q.coerceAtLeast(0.2))
            val a0 = 1.0 + alpha / a
            return BiquadFilter(
                b0 = (1.0 + alpha * a) / a0,
                b1 = (-2.0 * cosW) / a0,
                b2 = (1.0 - alpha * a) / a0,
                a1 = (-2.0 * cosW) / a0,
                a2 = (1.0 - alpha / a) / a0,
                channelCount = channelCount,
            )
        }
    }
}

/**
 * Pure-JVM **Voice Isolation & Room De-Noise** DSP stage:
 * 1. Vocal-band shaping: 100 Hz high-pass (kills AC/fridge hum), 7.5 kHz low-pass (tames room hiss),
 *    and +2.5 dB vocal presence EQ around 2.8 kHz.
 * 2. Smooth adaptive soft downward expander that gently pushes low-level background TV / room noise
 *    down by ~15 dB between spoken words while keeping speech completely natural (zero hard chop).
 */
class VoiceIsolationFilter(
    sampleRateHz: Int,
    channelCount: Int,
    referenceSpeechRms: Float = 0f,
) {
    private val sr = sampleRateHz.coerceAtLeast(8_000).toDouble()
    private val hpf = BiquadHighPassFilter(
        cutoffHz = 100.0,
        sampleRateHz = sampleRateHz,
        channelCount = channelCount,
    )
    private val lpf = BiquadFilter.lowPass(
        cutoffHz = 7_500.0,
        sampleRateHz = sampleRateHz,
        channelCount = channelCount,
    )
    private val presenceEq = BiquadFilter.peakingEq(
        centerHz = 2_800.0,
        q = 0.90,
        gainDb = 2.5,
        sampleRateHz = sampleRateHz,
        channelCount = channelCount,
    )

    private val threshold: Double = if (referenceSpeechRms > ClipAudioAnalyzer.SILENCE_FLOOR_RMS) {
        (referenceSpeechRms.toDouble() * 0.22).coerceIn(0.012, 0.055)
    } else {
        0.022
    }
    private val floorGain = 0.18 // ~ -15 dB smooth room-noise reduction between syllables
    private val envAttackCoeff = (1.0 / (sr * 0.006)).coerceIn(0.0005, 0.5)
    private val envReleaseCoeff = (1.0 / (sr * 0.115)).coerceIn(0.00005, 0.1)
    private val gainAttackCoeff = (1.0 / (sr * 0.005)).coerceIn(0.0005, 0.5)
    private val gainReleaseCoeff = (1.0 / (sr * 0.095)).coerceIn(0.00005, 0.1)

    private var envelope = 0.0
    private var currentGain = 1.0

    /** Computes the shared per-frame vocal-gate gain from the frame's peak/average absolute amplitude. */
    fun updateFrameExpanderGain(frameAbsLevel: Double): Double {
        val envCoeff = if (frameAbsLevel > envelope) envAttackCoeff else envReleaseCoeff
        envelope += (frameAbsLevel - envelope) * envCoeff

        val targetGain = if (envelope >= threshold) {
            1.0
        } else {
            val ratio = (envelope / threshold).coerceIn(0.0, 1.0)
            // Soft quadratic downward expansion down to floorGain
            floorGain + (1.0 - floorGain) * (ratio * ratio)
        }
        val gCoeff = if (targetGain > currentGain) gainAttackCoeff else gainReleaseCoeff
        currentGain += (targetGain - currentGain) * gCoeff
        return currentGain.coerceIn(floorGain, 1.0)
    }

    /** Shapes one channel's sample through vocal-band EQ (HPF + LPF + presence). */
    fun processEqSample(channel: Int, sample: Double): Double {
        val hp = hpf.processSample(channel, sample)
        val lp = lpf.processSample(channel, hp)
        return presenceEq.processSample(channel, lp)
    }

    fun reset() {
        hpf.reset()
        lpf.reset()
        presenceEq.reset()
        envelope = 0.0
        currentGain = 1.0
    }
}

/**
 * Analyzes per-clip active-speech loudness and provides pure JVM-testable audio polish helpers
 * (loudness gain calculation, soft-knee limiter, boundary micro-fades, and music ducking curves).
 */
object ClipAudioAnalyzer {
    private const val TAG = "ClipAudioAnalyzer"

    /** Target active-speech RMS (~ -16 dBFS, ideal for social & YouTube talking-head audio). */
    const val TARGET_SPEECH_RMS = 0.1585f

    /** Minimum active-speech RMS below which a clip is treated as silent/ambient (no boost). */
    const val SILENCE_FLOOR_RMS = 0.004f

    /** Clamp gain between -12 dB (0.25x) and +14 dB (5.0x) to prevent noise-floor explosions. */
    const val MIN_GAIN_LINEAR = 0.25f
    const val MAX_GAIN_LINEAR = 5.0f

    const val WIND_FILTER_CUTOFF_HZ = 85.0
    const val DEFAULT_MICRO_FADE_MS = 30L

    fun computeLoudnessGain(
        activeSpeechRms: Float,
        targetRms: Float = TARGET_SPEECH_RMS,
    ): Float {
        if (!activeSpeechRms.isFinite() || activeSpeechRms < SILENCE_FLOOR_RMS) {
            return 1.0f
        }
        return (targetRms / activeSpeechRms).coerceIn(MIN_GAIN_LINEAR, MAX_GAIN_LINEAR)
    }

    /**
     * Smooth soft-knee limiter: passes signals under 0.85 untouched and gently saturates peaks
     * asymptotically toward 0.98 so boosted speech never digitally clips.
     */
    fun softLimit(sample: Double): Double {
        val threshold = 0.85
        val ceiling = 0.98
        val absVal = kotlin.math.abs(sample)
        if (absVal <= threshold) return sample
        val headRoom = ceiling - threshold
        val excess = (absVal - threshold) / headRoom
        val limited = threshold + headRoom * tanh(excess)
        return if (sample >= 0.0) limited else -limited
    }

    /** Smooth raised-cosine micro-fade at clip boundaries to eliminate cut clicks/pops. */
    fun computeMicroFadeGain(
        frameIndex: Long,
        totalFrames: Long,
        fadeFrames: Long,
    ): Double {
        if (fadeFrames <= 0L) return 1.0
        var gain = 1.0
        if (frameIndex in 0 until fadeFrames) {
            val t = frameIndex.toDouble() / fadeFrames.toDouble()
            gain = min(gain, 0.5 - 0.5 * cos(PI * t))
        }
        if (totalFrames > fadeFrames * 2L) {
            val framesFromEnd = totalFrames - 1L - frameIndex
            if (framesFromEnd in 0 until fadeFrames) {
                val t = framesFromEnd.toDouble() / fadeFrames.toDouble()
                gain = min(gain, 0.5 - 0.5 * cos(PI * t))
            }
        }
        return gain.coerceIn(0.0, 1.0)
    }

    /**
     * Computes smooth **Quiet Lead-In** attenuation for empty-room / walk-in frames prior to
     * [quietLeadInEndMs] (the speaker's first spoken word). Holds ambient TV/room noise down at
     * [duckFloorLinear] (`-26 dB`), then raised-cosine ramps smoothly to `1.0` over [rampMs]
     * finishing right before speech starts so the first consonant is never clipped.
     */
    fun computeQuietLeadInGain(
        timeMs: Double,
        quietLeadInEndMs: Long,
        duckFloorLinear: Double = 0.05,
        rampMs: Double = 140.0,
    ): Double {
        if (quietLeadInEndMs <= 200L) return 1.0
        val endMs = quietLeadInEndMs.toDouble()
        if (timeMs >= endMs) return 1.0
        val safeRamp = rampMs.coerceIn(40.0, endMs * 0.5)
        val rampStartMs = (endMs - safeRamp).coerceAtLeast(0.0)
        if (timeMs <= rampStartMs) return duckFloorLinear.coerceIn(0.0, 1.0)
        val t = ((timeMs - rampStartMs) / safeRamp).coerceIn(0.0, 1.0)
        val smooth = 0.5 - 0.5 * cos(PI * t)
        return (duckFloorLinear + (1.0 - duckFloorLinear) * smooth).coerceIn(0.0, 1.0)
    }

    /**
     * Computes target background-music linear gain at [timeMs]:
     * - Ducks smoothly to `baseVolume * duckRatio` whenever [timeMs] falls inside any speech window.
     * - Swells to `baseVolume` during silent establishing shots, intro, or outro.
     * - Smoothly fades out over the final [endFadeMs] of the assembled video.
     */
    fun computeDuckingTargetGain(
        timeMs: Long,
        baseVolume: Float,
        duckRatio: Float,
        speechIntervalsMs: List<LongRange>,
        totalDurationMs: Long,
        endFadeMs: Long = 1_200L,
    ): Double {
        val clampedBase = baseVolume.coerceIn(0f, 1f).toDouble()
        if (clampedBase <= 0.0001) return 0.0

        val isSpeaking = speechIntervalsMs.any { timeMs in it }
        var target = if (isSpeaking) {
            clampedBase * duckRatio.coerceIn(0.1f, 1f).toDouble()
        } else {
            clampedBase
        }

        if (totalDurationMs > 0L && endFadeMs > 0L) {
            val fadeStartMs = (totalDurationMs - endFadeMs).coerceAtLeast(0L)
            if (timeMs >= fadeStartMs) {
                val remaining = (totalDurationMs - timeMs).coerceAtLeast(0L)
                val fadeFraction = (remaining.toDouble() / endFadeMs.toDouble()).coerceIn(0.0, 1.0)
                // Smooth cosine fade-out
                val smoothFade = 0.5 - 0.5 * cos(PI * fadeFraction)
                target *= smoothFade
            }
        }
        return target.coerceIn(0.0, 1.0)
    }

    /**
     * Decodes audio inside `[startMs, endMs]` from [file] and measures active-speech RMS so
     * loud and quiet takes across a scene can be matched automatically during assembly.
     */
    fun measureActiveSpeechRms(
        file: File,
        startMs: Long = 0L,
        endMs: Long = Long.MAX_VALUE,
    ): ClipAudioStats {
        if (!file.exists() || file.length() == 0L) {
            return ClipAudioStats(activeSpeechRms = 0f, recommendedGainLinear = 1f)
        }
        val bucketRmsList = runCatching { extractFrameRmsBuckets(file, startMs, endMs) }
            .onFailure { Log.w(TAG, "Loudness analysis failed for ${file.name}: ${it.localizedMessage}") }
            .getOrDefault(emptyList())

        if (bucketRmsList.isEmpty()) {
            return ClipAudioStats(activeSpeechRms = 0f, recommendedGainLinear = 1f)
        }

        // Focus on active speech frames (top 40% above noise threshold) so pauses don't skew loudness
        val sorted = bucketRmsList.sorted()
        val median = sorted[sorted.size / 2]
        val activeThreshold = max(0.012f, median * 0.85f)
        val activeFrames = sorted.filter { it >= activeThreshold }
        val chosen = if (activeFrames.size >= 3) activeFrames else sorted.takeLast(max(1, sorted.size / 3))

        var sumSq = 0.0
        for (rms in chosen) {
            sumSq += rms.toDouble() * rms.toDouble()
        }
        val speechRms = sqrt(sumSq / chosen.size).toFloat()
        val gain = computeLoudnessGain(speechRms)
        return ClipAudioStats(activeSpeechRms = speechRms, recommendedGainLinear = gain)
    }

    private fun extractFrameRmsBuckets(
        file: File,
        startMs: Long,
        endMs: Long,
    ): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return emptyList()

            extractor.selectTrack(audioTrackIndex)
            if (startMs > 0L) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return emptyList()
            val sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bucketSizeSamples = ((sampleRate * 50L) / 1000L).toInt().coerceAtLeast(1) * channelCount
            val buckets = ArrayList<Float>(128)
            var accumSq = 0.0
            var accumCount = 0

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = if (endMs == Long.MAX_VALUE) Long.MAX_VALUE else endMs * 1000L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || sampleTimeUs > endUs) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs in startUs..endUs) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shorts = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val count = shorts.remaining()
                        for (i in 0 until count) {
                            val norm = shorts.get().toDouble() / Short.MAX_VALUE
                            accumSq += norm * norm
                            accumCount++
                            if (accumCount >= bucketSizeSamples) {
                                buckets.add(sqrt(accumSq / accumCount).toFloat())
                                accumSq = 0.0
                                accumCount = 0
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
            if (accumCount > 0) {
                buckets.add(sqrt(accumSq / accumCount).toFloat())
            }
            return buckets
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}

/**
 * Per-clip Media3 [AudioProcessor] that applies:
 * 1. Optional 85 Hz 2nd-order Butterworth high-pass filter (outdoor wind & rumble reduction)
 * 2. Optional **Voice Isolation & Room De-Noise** (vocal-band EQ + smooth downward noise expander)
 * 3. Optional **Quiet Lead-In** attenuation before the speaker's first word (silences room/TV noise
 *    during walk-in hooks while letting composition-level 3D SFX & music stay crisp)
 * 4. Per-clip loudness matching gain + smooth soft-knee peak limiter
 * 5. Smooth 30 ms fade-in & fade-out at clip boundaries to eliminate jump-cut audio clicks.
 */
@OptIn(UnstableApi::class)
class ClipAudioEnhancerProcessor(
    private val gainLinear: Float = 1.0f,
    private val enableWindFilter85Hz: Boolean = false,
    private val enableVoiceIsolation: Boolean = false,
    private val referenceSpeechRms: Float = 0f,
    private val quietLeadInEndMs: Long = 0L,
    private val clipDurationMs: Long = 0L,
    private val microFadeMs: Long = ClipAudioAnalyzer.DEFAULT_MICRO_FADE_MS,
    /** Fill bit-exact digital dropouts (recording glitches) with matched room tone. */
    private val concealDropouts: Boolean = true,
) : BaseAudioProcessor() {

    private var hpf: BiquadHighPassFilter? = null
    private var concealer: AudioDropoutConcealer? = null
    private var rawFrame: DoubleArray = DoubleArray(2)
    private var voiceIsolation: VoiceIsolationFilter? = null
    private var processedFrames: Long = 0L
    private var totalExpectedFrames: Long = 0L
    private var fadeFrames: Long = 0L
    private var frameScratch: DoubleArray = DoubleArray(2)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        val active = enableWindFilter85Hz ||
            enableVoiceIsolation ||
            quietLeadInEndMs > 200L ||
            kotlin.math.abs(gainLinear - 1.0f) > 0.015f ||
            microFadeMs > 0L ||
            concealDropouts
        if (!active) return AudioFormat.NOT_SET

        val chCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        frameScratch = DoubleArray(chCount)
        rawFrame = DoubleArray(chCount)
        concealer = if (concealDropouts) AudioDropoutConcealer(inputAudioFormat.sampleRate, chCount) else null
        hpf = if (enableWindFilter85Hz && !enableVoiceIsolation) {
            BiquadHighPassFilter(
                cutoffHz = ClipAudioAnalyzer.WIND_FILTER_CUTOFF_HZ,
                sampleRateHz = inputAudioFormat.sampleRate,
                channelCount = chCount,
            )
        } else {
            null
        }
        voiceIsolation = if (enableVoiceIsolation) {
            VoiceIsolationFilter(
                sampleRateHz = inputAudioFormat.sampleRate,
                channelCount = chCount,
                referenceSpeechRms = referenceSpeechRms,
            )
        } else {
            null
        }
        fadeFrames = (inputAudioFormat.sampleRate.toLong() * microFadeMs.coerceAtLeast(0L)) / 1000L
        totalExpectedFrames = if (clipDurationMs > 0L) {
            (inputAudioFormat.sampleRate.toLong() * clipDurationMs) / 1000L
        } else {
            0L
        }
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000).toDouble()
        val outBuf = replaceOutputBuffer(remaining)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val gain = gainLinear.toDouble()
        val filter = hpf
        val iso = voiceIsolation
        val leadInEnd = quietLeadInEndMs
        val scratch = frameScratch
        val raw = rawFrame
        val dropout = concealer

        for (f in 0 until frameCount) {
            for (ch in 0 until channels) raw[ch] = inputBuffer.short.toDouble() / 32768.0
            dropout?.process(raw)
            val fade = ClipAudioAnalyzer.computeMicroFadeGain(
                frameIndex = processedFrames,
                totalFrames = totalExpectedFrames,
                fadeFrames = fadeFrames,
            )
            val leadInGain = if (leadInEnd > 200L) {
                val timeMs = (processedFrames.toDouble() * 1000.0) / sampleRate
                ClipAudioAnalyzer.computeQuietLeadInGain(timeMs, leadInEnd)
            } else {
                1.0
            }

            if (iso != null) {
                var absSum = 0.0
                for (ch in 0 until channels) {
                    val eq = iso.processEqSample(ch, raw[ch])
                    scratch[ch] = eq
                    absSum += kotlin.math.abs(eq)
                }
                val expGain = iso.updateFrameExpanderGain(absSum / channels.toDouble())
                val combinedEnv = expGain * leadInGain * fade
                for (ch in 0 until channels) {
                    val boosted = ClipAudioAnalyzer.softLimit(scratch[ch] * gain) * combinedEnv
                    val outSample = (boosted * 32767.0).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outBuf.putShort(outSample.toShort())
                }
            } else {
                val combinedEnv = leadInGain * fade
                for (ch in 0 until channels) {
                    val filtered = filter?.processSample(ch, raw[ch]) ?: raw[ch]
                    val boosted = ClipAudioAnalyzer.softLimit(filtered * gain) * combinedEnv
                    val outSample = (boosted * 32767.0).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outBuf.putShort(outSample.toShort())
                }
            }
            processedFrames++
        }

        // Copy any trailing partial frame bytes if present
        while (inputBuffer.hasRemaining()) {
            outBuf.put(inputBuffer.get())
        }
        outBuf.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        hpf?.reset()
        voiceIsolation?.reset()
        concealer?.reset()
        processedFrames = 0L
    }

    override fun onReset() {
        hpf = null
        voiceIsolation = null
        concealer = null
        processedFrames = 0L
    }
}

/**
 * Media3 [AudioProcessor] for the looping background music sequence.
 * Automatically ducks the music bed under speech windows, gently swells on silent B-roll / intro /
 * outro segments, and fades out smoothly over the final 1.2 seconds of the assembled video.
 */
@OptIn(UnstableApi::class)
class DuckingMusicAudioProcessor(
    private val baseVolume: Float,
    private val speechIntervalsMs: List<LongRange>,
    private val totalDurationMs: Long,
    private val duckRatio: Float = 0.32f,
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L
    private var currentGain: Double = 0.0
    private var attackCoeff: Double = 0.001
    private var releaseCoeff: Double = 0.0002

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8_000).toDouble()
        // Smooth 50ms attack (duck down fast when speech starts) & 280ms release (swell gently)
        attackCoeff = (1.0 / (sr * 0.050)).coerceIn(0.0001, 0.25)
        releaseCoeff = (1.0 / (sr * 0.280)).coerceIn(0.00005, 0.1)
        processedFrames = 0L
        currentGain = ClipAudioAnalyzer.computeDuckingTargetGain(
            timeMs = 0L,
            baseVolume = baseVolume,
            duckRatio = duckRatio,
            speechIntervalsMs = speechIntervalsMs,
            totalDurationMs = totalDurationMs,
        )
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000).toLong()
        val outBuf = replaceOutputBuffer(remaining)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame

        for (f in 0 until frameCount) {
            val timeMs = (processedFrames * 1000L) / sampleRate
            val targetGain = ClipAudioAnalyzer.computeDuckingTargetGain(
                timeMs = timeMs,
                baseVolume = baseVolume,
                duckRatio = duckRatio,
                speechIntervalsMs = speechIntervalsMs,
                totalDurationMs = totalDurationMs,
            )
            val coeff = if (targetGain < currentGain) attackCoeff else releaseCoeff
            currentGain += (targetGain - currentGain) * coeff

            for (ch in 0 until channels) {
                val raw = inputBuffer.short.toDouble()
                val scaled = (raw * currentGain).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuf.putShort(scaled.toShort())
            }
            processedFrames++
        }

        while (inputBuffer.hasRemaining()) {
            outBuf.put(inputBuffer.get())
        }
        outBuf.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        // Intentionally preserve processedFrames across loop iterations so ducking stays synced
        // to the full assembled video timeline even when a shorter music bed loops.
    }

    override fun onReset() {
        processedFrames = 0L
        currentGain = 0.0
    }
}
