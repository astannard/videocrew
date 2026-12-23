package com.uppergrades.videoprodpro.domain

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class HookSfxKind {
    /** Deep cinematic sub-thud + tactile stone/wood impact for landing 3D letters. */
    IMPACT_THUD,

    /** Smooth band-shaped air whoosh for 3D wall snap / kinetic sweep. */
    WALL_WHOOSH,

    /** Crisp resonant tonal pop for Word Pop entrance beats. */
    WORD_POP,

    /** Tactile tile/wood snap + clatter tap for Peel & Drop / Walk-Out collapse. */
    PEEL_CLATTER,
}

data class HookSfxEvent(
    val timeMs: Long,
    val kind: HookSfxKind,
    val intensity: Float = 1.0f,
    val pitchMultiplier: Float = 1.0f,
)

/**
 * Pure-JVM scheduler that aligns procedural 3D Hook Sound FX to the exact physics keyframes
 * of [HookTitleEntrancePhysics] and [HookTitleDropPhysics] (both fixed-timer and Walk-Out exits).
 */
object HookTitleSfxPlanner {
    private const val DROP_IMPACT_PHASE = 0.64f

    fun planEvents(
        config: HookTitleConfig,
        hookStartMs: Long = 0L,
        clipKeptDurationMs: Long? = null,
    ): List<HookSfxEvent> {
        if (!config.isActive || !config.soundFxEnabled) return emptyList()

        val safeStartMs = hookStartMs.coerceAtLeast(0L)
        val effectiveDurationMs = config.resolveEffectiveDurationMs(clipKeptDurationMs)
        val entranceDurationMs = HookTitleEntrancePhysics.entranceDurationMs(
            hookDurationMs = effectiveDurationMs,
            transition = config.entranceTransition,
        )

        val events = mutableListOf<HookSfxEvent>()

        // 1. Entrance SFX
        when (config.entranceTransition) {
            HookTitleEntranceTransition.DROP_IN -> {
                val lines = estimateLines(config)
                val lineCount = lines.size.coerceIn(1, 4)
                // Match HookTitleEntrancePhysics.DROP_IN bottom-to-top line cascade
                for (bottomRank in 0 until lineCount) {
                    val lineStagger = if (lineCount > 1) {
                        (bottomRank.toFloat() / (lineCount - 1).toFloat()) * 0.24f
                    } else {
                        0f
                    }
                    val startFrac = (lineStagger + 0.04f).coerceIn(0f, 0.42f)
                    val span = (1f - startFrac).coerceIn(0.48f, 0.72f)
                    val impactFrac = (startFrac + span * DROP_IMPACT_PHASE).coerceIn(0.15f, 0.96f)
                    val impactMs = safeStartMs + (entranceDurationMs * impactFrac).roundToInt().toLong()
                    // Bottom line lands heaviest (lower pitch, stronger thud); upper lines slightly crisper
                    val pitch = (0.92f + bottomRank * 0.12f).coerceIn(0.85f, 1.35f)
                    val intensity = (0.95f - bottomRank * 0.10f).coerceIn(0.65f, 1.0f)
                    events += HookSfxEvent(
                        timeMs = impactMs,
                        kind = HookSfxKind.IMPACT_THUD,
                        intensity = intensity,
                        pitchMultiplier = pitch,
                    )
                }
            }

            HookTitleEntranceTransition.WALL_SNAP -> {
                events += HookSfxEvent(
                    timeMs = safeStartMs + 35L,
                    kind = HookSfxKind.WALL_WHOOSH,
                    intensity = 0.85f,
                    pitchMultiplier = 1.0f,
                )
                val snapLockMs = safeStartMs + (entranceDurationMs * 0.44f).roundToInt().toLong()
                events += HookSfxEvent(
                    timeMs = snapLockMs,
                    kind = HookSfxKind.IMPACT_THUD,
                    intensity = 0.62f,
                    pitchMultiplier = 1.35f,
                )
            }

            HookTitleEntranceTransition.WORD_POP -> {
                val words = config.trimmedText
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                val wordCount = words.size.coerceIn(1, 6)
                for (w in 0 until wordCount) {
                    val frac = if (wordCount == 1) {
                        0.08f
                    } else {
                        0.04f + (w.toFloat() / (wordCount - 1).toFloat()) * 0.48f
                    }
                    val popMs = safeStartMs + (entranceDurationMs * frac).roundToInt().toLong()
                    val pitch = (0.90f + w * 0.08f).coerceIn(0.85f, 1.35f)
                    events += HookSfxEvent(
                        timeMs = popMs,
                        kind = HookSfxKind.WORD_POP,
                        intensity = 0.85f,
                        pitchMultiplier = pitch,
                    )
                }
            }

            HookTitleEntranceTransition.SOFT_FADE -> {
                // Keep Soft Fade quiet & understated on entrance
            }
        }

        // 2. Exit SFX (Peel & Drop / Walk-Out Collapse)
        if (config.exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
            val exitDurMs = HookTitleDropPhysics.exitDurationMs(
                if (config.usesWalkOutExit) {
                    (config.resolveExitStartMs(clipKeptDurationMs) ?: effectiveDurationMs)
                        .coerceAtLeast(HookTitleConfig.MIN_DURATION_MS)
                } else {
                    effectiveDurationMs
                },
            )
            val exitStartRelMs = if (config.usesWalkOutExit) {
                config.resolveExitStartMs(clipKeptDurationMs)
                    ?: (effectiveDurationMs - exitDurMs).coerceAtLeast(0L)
            } else {
                (effectiveDurationMs - exitDurMs).coerceAtLeast(0L)
            }
            val exitAbsStartMs = safeStartMs + exitStartRelMs

            // Schedule organic staggered tile/wood clatter taps matching letter detachment
            val glyphCount = config.trimmedText.count { !it.isWhitespace() }.coerceIn(3, 18)
            val tapCount = glyphCount.coerceIn(4, 6)
            val schedule = HookTitleDropPhysics.buildSchedule(config.trimmedText, glyphCount)
            val sortedFracs = schedule.map { it.startFraction }.sorted()

            for (i in 0 until tapCount) {
                val pickIdx = ((i.toFloat() / (tapCount - 1).coerceAtLeast(1).toFloat()) *
                    (sortedFracs.size - 1)).roundToInt().coerceIn(0, sortedFracs.lastIndex)
                val peelFrac = (sortedFracs[pickIdx] + 0.10f).coerceIn(0.02f, 0.72f)
                val tapMs = exitAbsStartMs + (exitDurMs * peelFrac).roundToInt().toLong()
                val pitch = (0.86f + ((i * 37) % 10) * 0.042f).coerceIn(0.84f, 1.30f)
                val intensity = if (i == 0) 0.90f else (0.76f - i * 0.06f).coerceIn(0.45f, 0.88f)
                events += HookSfxEvent(
                    timeMs = tapMs,
                    kind = HookSfxKind.PEEL_CLATTER,
                    intensity = intensity,
                    pitchMultiplier = pitch,
                )
            }
        }

        return events.sortedBy { it.timeMs }
    }

    /** Short human-readable summary for the Hook Studio UI toggle subtitle. */
    fun describeActiveCues(config: HookTitleConfig): String {
        val parts = buildList {
            when (config.entranceTransition) {
                HookTitleEntranceTransition.DROP_IN -> add("Thud on land")
                HookTitleEntranceTransition.WALL_SNAP -> add("Whoosh + snap")
                HookTitleEntranceTransition.WORD_POP -> add("Crisp pop per word")
                HookTitleEntranceTransition.SOFT_FADE -> Unit
            }
            if (config.exitTransition == HookTitleExitTransition.UNSTICK_DROP) {
                add(if (config.usesWalkOutExit) "Clatter on walk-out" else "Clatter on peel & drop")
            }
        }
        return if (parts.isEmpty()) {
            "Pick Drop & Land, Wall Snap, Word Pop, or Peel & Drop to trigger synced 3D SFX."
        } else {
            parts.joinToString(" · ")
        }
    }

    private fun estimateLines(config: HookTitleConfig): List<String> {
        val text = config.trimmedText
        if (text.isEmpty()) return emptyList()
        if (config.layoutMode == HookTitleLayoutMode.WORD_STACK) {
            return WordStackPlanner.splitIntoLines(text)
        }
        if (text.contains('\n')) {
            return text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        }
        // Estimate wrapped line count for standard layout (1–3 lines)
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size <= 2 || text.length <= 12 -> listOf(text)
            text.length <= 26 -> listOf(text.take(text.length / 2), text.drop(text.length / 2))
            else -> listOf("L1", "L2", "L3")
        }
    }
}

/**
 * Pure-JVM deterministic procedural PCM synthesizer for tactile, studio-grade 3D Hook SFX.
 * Zero external audio assets required; renders clean mono FloatArrays at any sample rate.
 */
object HookTitleSfxSynthesizer {

    fun synthesizeEvent(
        event: HookSfxEvent,
        sampleRateHz: Int,
    ): FloatArray {
        val sr = sampleRateHz.coerceIn(8_000, 96_000)
        val intensity = event.intensity.coerceIn(0.05f, 1.25f)
        val pitch = event.pitchMultiplier.coerceIn(0.5f, 2.0f)

        return when (event.kind) {
            HookSfxKind.IMPACT_THUD -> synthesizeImpactThud(sr, intensity, pitch)
            HookSfxKind.WALL_WHOOSH -> synthesizeWallWhoosh(sr, intensity, pitch)
            HookSfxKind.WORD_POP -> synthesizeWordPop(sr, intensity, pitch)
            HookSfxKind.PEEL_CLATTER -> synthesizePeelClatter(sr, intensity, pitch)
        }
    }

    private fun synthesizeImpactThud(sr: Int, intensity: Float, pitch: Float): FloatArray {
        val durSec = 0.24
        val n = (sr * durSec).roundToInt().coerceAtLeast(1)
        val out = FloatArray(n)
        var phaseSub = 0.0
        var phaseBody = 0.0
        var rng = 0x13579BDF2468ACE0L
        var lpNoise = 0.0

        val startFreq = 132.0 * pitch
        val endFreq = 44.0 * pitch
        val bodyFreq = 310.0 * pitch

        for (i in 0 until n) {
            val t = i.toDouble() / sr.toDouble()
            // Pitch-dropping sub-bass body
            val freq = endFreq + (startFreq - endFreq) * exp(-t * 28.0)
            phaseSub += 2.0 * PI * freq / sr
            val attack = (t / 0.004).coerceIn(0.0, 1.0)
            val subEnv = attack * exp(-t * 16.5)
            val sub = sin(phaseSub) * subEnv * 0.34

            // Short woody/stone knock transient
            phaseBody += 2.0 * PI * bodyFreq / sr
            val bodyEnv = attack * exp(-t * 68.0)
            val body = sin(phaseBody) * bodyEnv * 0.13

            // Tiny filtered impact click in first 14ms
            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = (((rng ushr 33).toInt().toDouble() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0)
            lpNoise += (white - lpNoise) * 0.18
            val clickEnv = exp(-t * 180.0)
            val click = lpNoise * clickEnv * 0.14

            out[i] = ((sub + body + click) * intensity).toFloat()
        }
        return out
    }

    private fun synthesizeWallWhoosh(sr: Int, intensity: Float, pitch: Float): FloatArray {
        val durSec = 0.28
        val n = (sr * durSec).roundToInt().coerceAtLeast(1)
        val out = FloatArray(n)
        var rng = 0x6A09E667F3BCC908L
        var lp1 = 0.0
        var lp2 = 0.0
        var prevLp = 0.0

        for (i in 0 until n) {
            val t = i.toDouble() / sr.toDouble()
            val u = (t / durSec).coerceIn(0.0, 1.0)
            // Smooth air swell peaking around 55% of duration
            val env = sin(PI * u) * sin(PI * u)
            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = (((rng ushr 33).toInt().toDouble() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0)

            // Sweep cutoff upward then settle (380 Hz -> 1500 Hz -> 520 Hz)
            val cutoffHz = (380.0 + 1120.0 * sin(PI * u)) * pitch
            val alpha = (2.0 * PI * cutoffHz / sr).coerceIn(0.01, 0.55)
            lp1 += (white - lp1) * alpha
            lp2 += (lp1 - lp2) * alpha
            // Band-pass subtraction strips low mud
            val band = lp2 - prevLp * 0.72
            prevLp = lp2

            out[i] = (band * env * 0.42 * intensity).toFloat()
        }
        return out
    }

    private fun synthesizeWordPop(sr: Int, intensity: Float, pitch: Float): FloatArray {
        val durSec = 0.085
        val n = (sr * durSec).roundToInt().coerceAtLeast(1)
        val out = FloatArray(n)
        var phase = 0.0
        val baseFreq = 260.0 * pitch
        val peakFreq = 540.0 * pitch

        for (i in 0 until n) {
            val t = i.toDouble() / sr.toDouble()
            val u = (t / durSec).coerceIn(0.0, 1.0)
            val freq = baseFreq + (peakFreq - baseFreq) * (1.0 - exp(-t * 42.0))
            phase += 2.0 * PI * freq / sr
            val attack = (t / 0.003).coerceIn(0.0, 1.0)
            val env = attack * exp(-t * 46.0) * (1.0 - u)
            out[i] = (sin(phase) * env * 0.30 * intensity).toFloat()
        }
        return out
    }

    private fun synthesizePeelClatter(sr: Int, intensity: Float, pitch: Float): FloatArray {
        val durSec = 0.080
        val n = (sr * durSec).roundToInt().coerceAtLeast(1)
        val out = FloatArray(n)
        var rng = 0x5B67AE8584CAA73BL
        var lpNoise = 0.0
        val f1 = 640.0 * pitch
        val f2 = 1490.0 * pitch

        for (i in 0 until n) {
            val t = i.toDouble() / sr.toDouble()
            val attack = (t / 0.002).coerceIn(0.0, 1.0)
            val woody = (sin(2.0 * PI * f1 * t) * 0.65 + sin(2.0 * PI * f2 * t) * 0.35) *
                attack * exp(-t * 58.0)

            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = (((rng ushr 33).toInt().toDouble() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0)
            lpNoise += (white - lpNoise) * 0.32
            val peelSnap = lpNoise * exp(-t * 140.0) * 0.45

            out[i] = ((woody * 0.24 + peelSnap * 0.18) * intensity).toFloat()
        }
        return out
    }
}

private class RenderedHookSfxClip(
    val startFrame: Long,
    val samples: FloatArray,
) {
    val endFrame: Long
        get() = startFrame + samples.size.toLong()
}

/**
 * Composition-level Media3 [AudioProcessor] that mixes procedural 3D Hook Sound FX directly into
 * the final assembled audio timeline at exact sample-accurate timestamps (independent of clip
 * quiet lead-in attenuation so hook thuds/whooshes punch cleanly over empty-room lead-in).
 */
@OptIn(UnstableApi::class)
class HookTitleSfxAudioProcessor(
    private val events: List<HookSfxEvent>,
) : BaseAudioProcessor() {

    private var renderedClips: List<RenderedHookSfxClip> = emptyList()
    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        if (events.isEmpty()) return AudioFormat.NOT_SET

        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        renderedClips = events.map { ev ->
            val startFrame = (ev.timeMs.coerceAtLeast(0L) * sr.toLong()) / 1000L
            RenderedHookSfxClip(
                startFrame = startFrame,
                samples = HookTitleSfxSynthesizer.synthesizeEvent(ev, sr),
            )
        }
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val outBuf = replaceOutputBuffer(remaining)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val clips = renderedClips

        val blockStartFrame = processedFrames
        val blockEndFrame = processedFrames + frameCount
        val activeClips = clips.filter { it.endFrame > blockStartFrame && it.startFrame < blockEndFrame }

        if (activeClips.isEmpty()) {
            outBuf.put(inputBuffer)
            processedFrames += frameCount
            outBuf.flip()
            return
        }

        for (f in 0 until frameCount) {
            val absFrame = processedFrames + f
            var sfxMix = 0.0
            for (clip in activeClips) {
                if (absFrame >= clip.startFrame && absFrame < clip.endFrame) {
                    sfxMix += clip.samples[(absFrame - clip.startFrame).toInt()].toDouble()
                }
            }
            for (ch in 0 until channels) {
                val raw = inputBuffer.short.toDouble() / 32768.0
                val mixed = if (sfxMix != 0.0) {
                    ClipAudioAnalyzer.softLimit(raw + sfxMix)
                } else {
                    raw
                }
                val outSample = (mixed * 32767.0).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuf.putShort(outSample.toShort())
            }
        }
        processedFrames += frameCount

        while (inputBuffer.hasRemaining()) {
            outBuf.put(inputBuffer.get())
        }
        outBuf.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        processedFrames = 0L
    }

    override fun onReset() {
        renderedClips = emptyList()
        processedFrames = 0L
    }
}
