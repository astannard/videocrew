package com.uppergrades.videoprodpro.domain

import kotlin.math.max
import kotlin.math.min

/**
 * Estimates how long an export will take, from the options chosen, and refines that
 * from live progress. Work is measured in "units" (1 unit = 1 s of plain video);
 * the cost of one unit is learnt from finished exports on this phone.
 */
object RenderTimeEstimator {

    /** Default cost of one unit before this phone has finished an export. */
    const val DEFAULT_MS_PER_UNIT = 500.0

    /**
     * Behind-person matting runs a neural net on every frame of the hook, plus the title
     * cut-out. Measured on a Galaxy S23 export: ~8-8.5 s of work per 1 s of hook.
     */
    const val BEHIND_PERSON_UNITS_PER_SEC = 16.0

    /** Estimates are padded a little so they come in high rather than low. */
    const val SAFETY_FACTOR = 1.15
    const val HOOK_TITLE_UNITS_PER_SEC = 0.6
    const val CAPTION_UNITS_PER_SEC = 0.3
    const val AUDIO_POLISH_UNITS_PER_SEC = 0.15

    /** Exports estimated above this are "long": suggest the Background button. */
    const val LONG_RENDER_MS = 40_000L

    data class Inputs(
        val videoSec: Double,
        val hookTitleSec: Double = 0.0,
        val hookBehindPerson: Boolean = false,
        val burnCaptions: Boolean = false,
        val audioPolish: Boolean = false,
    )

    fun workUnits(inputs: Inputs): Double {
        val video = max(0.0, inputs.videoSec)
        val hook = min(max(0.0, inputs.hookTitleSec), video)
        var units = video
        units += hook * HOOK_TITLE_UNITS_PER_SEC
        if (inputs.hookBehindPerson) units += hook * BEHIND_PERSON_UNITS_PER_SEC
        if (inputs.burnCaptions) units += video * CAPTION_UNITS_PER_SEC
        if (inputs.audioPolish) units += video * AUDIO_POLISH_UNITS_PER_SEC
        return units
    }

    fun estimateTotalMs(inputs: Inputs, msPerUnit: Double): Long =
        (workUnits(inputs) * msPerUnit.coerceIn(50.0, 20_000.0) * SAFETY_FACTOR).toLong() + 3_000L

    /** Share of the work that is the slow hook section (0 when there is none). */
    fun hookShare(inputs: Inputs): Double {
        val total = workUnits(inputs)
        if (total <= 0.0) return 0.0
        val video = max(0.0, inputs.videoSec)
        val hook = min(max(0.0, inputs.hookTitleSec), video)
        var hookUnits = hook * HOOK_TITLE_UNITS_PER_SEC
        if (inputs.hookBehindPerson) hookUnits += hook * BEHIND_PERSON_UNITS_PER_SEC
        return (hookUnits / total).coerceIn(0.0, 1.0)
    }

    /**
     * Fraction of the work done. The export's progress bar only tracks the video timeline,
     * which says nothing about the slow hook section, so that part is measured separately
     * ([hookFraction], 0..1, or null when not reported).
     */
    fun workProgress(timelineProgress: Float, hookFraction: Float?, hookShare: Double): Double {
        val t = timelineProgress.coerceIn(0f, 1f).toDouble()
        val h = (hookFraction ?: timelineProgress).coerceIn(0f, 1f).toDouble()
        return ((1.0 - hookShare) * t + hookShare * h).coerceIn(0.0, 1.0)
    }

    /**
     * Remaining time: the plan counted down at first, handing over to the rate measured on
     * real work as the export gets going, padded slightly so it errs high.
     */
    fun remainingMs(plannedTotalMs: Long, elapsedMs: Long, workProgress: Double): Long {
        val p = workProgress.coerceIn(0.0, 1.0)
        val planned = max(0L, plannedTotalMs - elapsedMs)
        if (p < 0.08 || elapsedMs < 4_000L) return planned
        val measured = (elapsedMs * (1.0 - p) / p * 1.1).toLong()
        val w = ((p - 0.08) / 0.30).coerceIn(0.0, 1.0)
        return (planned * (1.0 - w) + measured * w).toLong().coerceAtLeast(0L)
    }

    /**
     * Learns this phone's speed. A slower-than-expected export is adopted at once (so the
     * next estimate isn't short again); a faster one moves the cost half way down.
     */
    fun updatedMsPerUnit(oldMsPerUnit: Double, units: Double, actualMs: Long): Double {
        if (units < 1.0 || actualMs <= 0L) return oldMsPerUnit
        val measured = ((actualMs - 3_000L).coerceAtLeast(500L) / units).coerceIn(50.0, 20_000.0)
        return if (measured > oldMsPerUnit) measured else oldMsPerUnit * 0.5 + measured * 0.5
    }

    /** "About 45 s", "About 2 min", "Under 10 s". */
    fun format(ms: Long): String {
        val sec = (ms + 999) / 1000
        return when {
            sec < 10 -> "Under 10 s"
            sec < 60 -> "About ${((sec + 4) / 5) * 5} s"
            sec < 600 -> {
                val m = sec / 60
                val s = ((sec % 60) / 15) * 15
                if (s == 0L) "About $m min" else "About $m min $s s"
            }
            else -> "About ${(sec + 30) / 60} min"
        }
    }
}

/** Live progress of the slow hook section, reported by the export's mask effect. */
object RenderWorkMeter {
    /** 0..1 through the hook window, or null when no hook frames have been seen. */
    @Volatile
    var hookFraction: Float? = null

    fun reset() {
        hookFraction = null
    }
}
