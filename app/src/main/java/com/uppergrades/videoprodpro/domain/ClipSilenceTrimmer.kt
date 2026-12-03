package com.uppergrades.videoprodpro.domain

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class CutTightness(
    val key: String,
    val label: String,
    val leadInPadMs: Long,
    val tailPadMs: Long,
    val description: String,
) {
    PUNCHY(
        key = "PUNCHY",
        label = "Punchy",
        leadInPadMs = 60L,
        tailPadMs = 110L,
        description = "~0.17s gap · snappy angle cuts",
    ),
    NATURAL(
        key = "NATURAL",
        label = "Natural",
        leadInPadMs = 110L,
        tailPadMs = 220L,
        description = "~0.33s gap · conversational pace",
    ),
    RELAXED(
        key = "RELAXED",
        label = "Relaxed",
        leadInPadMs = 150L,
        tailPadMs = 360L,
        description = "~0.51s gap · extra breathing room",
    );

    companion object {
        val DEFAULT: CutTightness = NATURAL

        fun fromKey(key: String?): CutTightness =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

class ClipAudioEnvelope(
    val bucketRms: FloatArray,
    val bucketDurationMs: Int,
    val totalDurationMs: Long,
)

data class ClipTrimRange(
    val startMs: Long,
    val endMs: Long,
    val totalDurationMs: Long,
) {
    val keptDurationMs: Long
        get() = (endMs - startMs).coerceAtLeast(0L)

    val trimmedMs: Long
        get() = (totalDurationMs - keptDurationMs).coerceAtLeast(0L)
}

/**
 * Analyzes a recorded video clip's audio track to automatically crop leading dead air
 * (e.g. pre-speech pause / START direction hold / outdoor breath or wind gust) and trailing
 * silence (e.g. the 2.0s silence auto-stop tail), while preserving soft speech onset,
 * explicit VPML `<hold>` pose durations, and silent establishing/B-roll clips.
 */
object ClipSilenceTrimmer {

    private const val TAG = "ClipSilenceTrimmer"
    const val BUCKET_DURATION_MS = 25
    const val DEFAULT_LEAD_IN_PAD_MS = 150L
    const val DEFAULT_TAIL_PAD_MS = 360L
    const val MIN_KEEP_DURATION_MS = 400L

    private const val MIN_SPEECH_BURST_MS = 100L
    private const val MAX_INTRA_WORD_DIP_BUCKETS = 2
    private const val MAX_END_INTRA_WORD_DIP_BUCKETS = 4
    private const val MAX_LEADING_NOISE_BURST_MS = 350L
    private const val MIN_GAP_AFTER_LEADING_NOISE_MS = 650L
    private const val MAX_TRAILING_CLICK_MS = 75L
    private const val MIN_GAP_BEFORE_TRAILING_CLICK_MS = 1_200L
    private const val MAX_SOFT_START_WALK_BUCKETS = 8
    private const val MAX_SOFT_END_WALK_BUCKETS = 10

    fun extractAudioEnvelope(file: File): ClipAudioEnvelope? {
        val totalDurationMs = readDurationMs(file)
        if (!file.exists() || totalDurationMs <= MIN_KEEP_DURATION_MS) return null
        val buckets = runCatching { extractAudioRmsBuckets(file, totalDurationMs) }
            .onFailure { Log.w(TAG, "Audio analysis failed for ${file.name}: ${it.localizedMessage}") }
            .getOrNull()
            ?: return null
        if (buckets.isEmpty()) return null
        return ClipAudioEnvelope(
            bucketRms = buckets,
            bucketDurationMs = BUCKET_DURATION_MS,
            totalDurationMs = totalDurationMs,
        )
    }

    fun computeTrimRange(
        envelope: ClipAudioEnvelope,
        startHoldSeconds: Float = 0f,
        endHoldSeconds: Float = 0f,
        cutTightness: CutTightness = CutTightness.DEFAULT,
    ): ClipTrimRange {
        val leadInPadMs = max(
            cutTightness.leadInPadMs,
            (startHoldSeconds.coerceAtLeast(0f) * 1000f).toLong(),
        )
        val tailPadMs = max(
            cutTightness.tailPadMs,
            (endHoldSeconds.coerceAtLeast(0f) * 1000f).toLong(),
        )
        return computeTrimRangeMs(
            bucketRms = envelope.bucketRms,
            bucketDurationMs = envelope.bucketDurationMs,
            totalDurationMs = envelope.totalDurationMs,
            leadInPadMs = leadInPadMs,
            tailPadMs = tailPadMs,
            minKeepDurationMs = MIN_KEEP_DURATION_MS,
        )
    }

    fun detectTrimRange(
        file: File,
        startHoldSeconds: Float = 0f,
        endHoldSeconds: Float = 0f,
        cutTightness: CutTightness = CutTightness.DEFAULT,
    ): ClipTrimRange {
        val totalDurationMs = readDurationMs(file)
        if (!file.exists() || totalDurationMs <= MIN_KEEP_DURATION_MS) {
            return ClipTrimRange(0L, totalDurationMs.coerceAtLeast(0L), totalDurationMs.coerceAtLeast(0L))
        }

        val envelope = extractAudioEnvelope(file)
            ?: return ClipTrimRange(0L, totalDurationMs, totalDurationMs)

        return computeTrimRange(
            envelope = envelope,
            startHoldSeconds = startHoldSeconds,
            endHoldSeconds = endHoldSeconds,
            cutTightness = cutTightness,
        )
    }

    /**
     * Pure JVM-testable trim-window detection from fixed-width RMS energy buckets (`0f..1f`).
     *
     * Uses asymmetric start vs end sensitivity:
     * - **Start** uses a firmer threshold + isolated leading burst rejection so pre-speech
     *   breaths, countdown GO beep bleed, or wind gusts don't leave a long opening pause.
     * - **End** uses a much gentler voice threshold so quiet final words, trailing syllables,
     *   and soft consonants ("s", "t", "d", "f") are never clipped off.
     */
    fun computeTrimRangeMs(
        bucketRms: FloatArray,
        bucketDurationMs: Int = BUCKET_DURATION_MS,
        totalDurationMs: Long,
        leadInPadMs: Long = DEFAULT_LEAD_IN_PAD_MS,
        tailPadMs: Long = DEFAULT_TAIL_PAD_MS,
        minKeepDurationMs: Long = MIN_KEEP_DURATION_MS,
    ): ClipTrimRange {
        if (bucketRms.isEmpty() || totalDurationMs <= minKeepDurationMs || bucketDurationMs <= 0) {
            return ClipTrimRange(0L, totalDurationMs.coerceAtLeast(0L), totalDurationMs.coerceAtLeast(0L))
        }

        val sorted = bucketRms.copyOf().also { it.sort() }
        val noiseFloor = sorted[(sorted.size * 0.20f).toInt().coerceIn(0, sorted.lastIndex)]
        val speechPeak = sorted[(sorted.size * 0.95f).toInt().coerceIn(0, sorted.lastIndex)]

        // Keep full clip for silent B-roll OR steady outdoor ambient wind with no clear speech peaks
        if (speechPeak < 0.010f || (noiseFloor > 0.005f && speechPeak < noiseFloor * 1.8f)) {
            return ClipTrimRange(0L, totalDurationMs, totalDurationMs)
        }

        // Firm start threshold rejects breaths, wind puffs, and residual countdown beeps
        val startCoreThreshold = max(
            0.022f,
            max(noiseFloor * 3.5f, speechPeak * 0.18f),
        ).coerceAtMost(speechPeak * 0.85f)

        val startSoftThreshold = max(
            0.011f,
            max(noiseFloor * 2.0f, startCoreThreshold * 0.45f),
        ).coerceAtMost(startCoreThreshold)

        // Gentler end threshold catches quiet sentence endings and falling vocal inflection
        val endVoiceThreshold = max(
            0.012f,
            max(noiseFloor * 2.2f, speechPeak * 0.085f),
        ).coerceAtMost(startCoreThreshold * 0.75f)

        val endDecayThreshold = max(
            0.008f,
            max(noiseFloor * 1.6f, endVoiceThreshold * 0.65f),
        ).coerceAtMost(endVoiceThreshold)

        // --- 1. Detect speech START using firm core threshold + leading noise burst rejection ---
        val startRawIslands = buildActiveIslands(
            rms = bucketRms,
            threshold = startCoreThreshold,
            maxBridgeGapBuckets = MAX_INTRA_WORD_DIP_BUCKETS,
        )
        if (startRawIslands.isEmpty()) {
            return ClipTrimRange(0L, totalDurationMs, totalDurationMs)
        }

        val minBurstBuckets = max(2, (MIN_SPEECH_BURST_MS / bucketDurationMs).toInt())
        val startIslands = startRawIslands.filter { island ->
            (island.last - island.first + 1) >= minBurstBuckets
        }.ifEmpty {
            startRawIslands.filter { (it.last - it.first + 1) >= 2 }.ifEmpty { startRawIslands }
        }.toMutableList()

        // Reject short isolated leading bursts (e.g., GO beep tail, inhale, wind gust, mic rustle)
        // followed by a long silent pause before the main spoken dialogue begins.
        while (startIslands.size >= 2) {
            val first = startIslands[0]
            val second = startIslands[1]
            val firstDurationMs = (first.last - first.first + 1).toLong() * bucketDurationMs
            val gapToSecondMs = (second.first - first.last - 1).toLong() * bucketDurationMs
            val remainingSpeechMs = startIslands.drop(1)
                .sumOf { (it.last - it.first + 1).toLong() * bucketDurationMs }
            if (firstDurationMs <= MAX_LEADING_NOISE_BURST_MS &&
                gapToSecondMs >= MIN_GAP_AFTER_LEADING_NOISE_MS &&
                remainingSpeechMs >= 400L
            ) {
                startIslands.removeAt(0)
            } else {
                break
            }
        }

        // Walk backward over soft leading consonants ("s", "f", "h", "th")
        var firstSpeechIdx = startIslands.first().first
        var backSteps = 0
        while (firstSpeechIdx > 0 &&
            backSteps < MAX_SOFT_START_WALK_BUCKETS &&
            bucketRms[firstSpeechIdx - 1] >= startSoftThreshold
        ) {
            firstSpeechIdx--
            backSteps++
        }

        // --- 2. Detect speech END conservatively so quiet final words are NEVER cropped ---
        val endIslands = buildActiveIslands(
            rms = bucketRms,
            threshold = endVoiceThreshold,
            maxBridgeGapBuckets = MAX_END_INTRA_WORD_DIP_BUCKETS,
        ).filter { it.last >= firstSpeechIdx }
            .filter { (it.last - it.first + 1) >= 2 } // ignore single-bucket 25ms glitches
            .toMutableList()

        // Only drop an isolated ultra-brief mechanical tap/click (<= 75ms) after >= 1.2s of dead silence;
        // never drop real spoken final words (which are > 100ms even for short words like "now" or "done").
        while (endIslands.size >= 2) {
            val last = endIslands.last()
            val prev = endIslands[endIslands.lastIndex - 1]
            val lastDurationMs = (last.last - last.first + 1).toLong() * bucketDurationMs
            val gapBeforeLastMs = (last.first - prev.last - 1).toLong() * bucketDurationMs
            if (lastDurationMs <= MAX_TRAILING_CLICK_MS &&
                gapBeforeLastMs >= MIN_GAP_BEFORE_TRAILING_CLICK_MS
            ) {
                endIslands.removeAt(endIslands.lastIndex)
            } else {
                break
            }
        }

        var lastSpeechIdx = max(
            startIslands.last().last,
            endIslands.lastOrNull()?.last ?: startIslands.last().last,
        )

        // Walk forward across soft trailing phonemes & vocal fade-out
        var forwardSteps = 0
        while (lastSpeechIdx < bucketRms.lastIndex &&
            forwardSteps < MAX_SOFT_END_WALK_BUCKETS &&
            bucketRms[lastSpeechIdx + 1] >= endDecayThreshold
        ) {
            lastSpeechIdx++
            forwardSteps++
        }

        val firstSpeechMs = firstSpeechIdx.toLong() * bucketDurationMs
        val lastSpeechEndMs = (lastSpeechIdx + 1).toLong() * bucketDurationMs

        val startMs = (firstSpeechMs - leadInPadMs).coerceIn(0L, totalDurationMs)
        val endMs = (lastSpeechEndMs + tailPadMs).coerceIn(startMs, totalDurationMs)

        if (endMs - startMs < minKeepDurationMs) {
            return ClipTrimRange(0L, totalDurationMs, totalDurationMs)
        }

        return ClipTrimRange(
            startMs = startMs,
            endMs = endMs,
            totalDurationMs = totalDurationMs,
        )
    }

    private fun buildActiveIslands(
        rms: FloatArray,
        threshold: Float,
        maxBridgeGapBuckets: Int,
    ): List<IntRange> {
        val islands = mutableListOf<IntRange>()
        var start = -1
        var lastActive = -1
        for (i in rms.indices) {
            if (rms[i] >= threshold) {
                if (start < 0) {
                    start = i
                }
                lastActive = i
            } else if (start >= 0 && i - lastActive > maxBridgeGapBuckets) {
                islands.add(start..lastActive)
                start = -1
                lastActive = -1
            }
        }
        if (start >= 0 && lastActive >= start) {
            islands.add(start..lastActive)
        }
        return islands
    }

    private fun readDurationMs(file: File): Long {
        if (!file.exists()) return 0L
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractAudioRmsBuckets(file: File, totalDurationMs: Long): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return FloatArray(0)

            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return FloatArray(0)
            var sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            val bucketCount = ((totalDurationMs + BUCKET_DURATION_MS - 1) / BUCKET_DURATION_MS)
                .toInt()
                .coerceIn(1, 120_000)
            val sumSquares = DoubleArray(bucketCount)
            val sampleCounts = IntArray(bucketCount)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var decodedFramesTotal = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && sampleRate > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frames = totalShorts / channelCount

                            val chunkStartMs = if (bufferInfo.presentationTimeUs > 0L) {
                                bufferInfo.presentationTimeUs / 1_000L
                            } else {
                                (decodedFramesTotal * 1_000L) / sampleRate
                            }

                            val framesPerBucket = max(1, (sampleRate * BUCKET_DURATION_MS) / 1000)
                            var frameIdx = 0
                            while (frameIdx < frames) {
                                val currentMs = chunkStartMs + (frameIdx * 1_000L) / sampleRate
                                val bucketIdx = (currentMs / BUCKET_DURATION_MS).toInt()
                                    .coerceIn(0, bucketCount - 1)
                                val nextStepEnd = min(frames, frameIdx + framesPerBucket)
                                var sq = 0.0
                                var count = 0
                                for (f in frameIdx until nextStepEnd) {
                                    val base = f * channelCount
                                    var frameSum = 0.0
                                    for (c in 0 until channelCount) {
                                        frameSum += shortBuf[base + c].toDouble() / Short.MAX_VALUE
                                    }
                                    val mono = frameSum / channelCount
                                    sq += mono * mono
                                    count++
                                }
                                sumSquares[bucketIdx] += sq
                                sampleCounts[bucketIdx] += count
                                frameIdx = nextStepEnd
                            }
                            decodedFramesTotal += frames
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            return FloatArray(bucketCount) { i ->
                val n = sampleCounts[i]
                if (n > 0) sqrt(sumSquares[i] / n).toFloat().coerceIn(0f, 1f) else 0f
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
