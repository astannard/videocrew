package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderTimeEstimatorTest {
    @Test
    fun behindPersonHookMakesTheRenderLong() {
        val plain = RenderTimeEstimator.Inputs(videoSec = 30.0, hookTitleSec = 8.0)
        val behind = plain.copy(hookBehindPerson = true)
        val ms = RenderTimeEstimator.DEFAULT_MS_PER_UNIT
        assertTrue(RenderTimeEstimator.estimateTotalMs(plain, ms) < RenderTimeEstimator.LONG_RENDER_MS)
        assertTrue(RenderTimeEstimator.estimateTotalMs(behind, ms) >= RenderTimeEstimator.LONG_RENDER_MS)
    }

    @Test
    fun hookLongerThanVideoIsCapped() {
        val u = RenderTimeEstimator.workUnits(
            RenderTimeEstimator.Inputs(videoSec = 3.0, hookTitleSec = 10.0, hookBehindPerson = true),
        )
        assertEquals(3.0 + 3.0 * (RenderTimeEstimator.HOOK_TITLE_UNITS_PER_SEC + RenderTimeEstimator.BEHIND_PERSON_UNITS_PER_SEC), u, 1e-9)
    }

    @Test
    fun yourSixSecondBehindPersonClipIsEstimatedHigh() {
        // Measured: 6.3 s clip, hook over the whole clip, behind person -> 127 s on an S23.
        val est = RenderTimeEstimator.estimateTotalMs(
            RenderTimeEstimator.Inputs(videoSec = 6.3, hookTitleSec = 6.3, hookBehindPerson = true),
            RenderTimeEstimator.DEFAULT_MS_PER_UNIT,
        )
        assertTrue("estimate $est", est in 127_000L..200_000L)
    }

    @Test
    fun remainingStartsFromPlanAndErrsHighEarly() {
        assertEquals(50_000L, RenderTimeEstimator.remainingMs(60_000L, 10_000L, 0.03f))
        // At 20% after 20 s the measured rate says ~92 s left; the plan says 40 s: take the higher.
        assertEquals(92_000.0, RenderTimeEstimator.remainingMs(60_000L, 20_000L, 0.2f).toDouble(), 2.0)
    }

    @Test
    fun slowerExportIsAdoptedFasterOneEasesDown() {
        assertEquals(990.0, RenderTimeEstimator.updatedMsPerUnit(500.0, units = 100.0, actualMs = 102_000L), 1e-6)
        assertEquals(410.0, RenderTimeEstimator.updatedMsPerUnit(500.0, units = 100.0, actualMs = 23_000L), 1e-6)
    }

    @Test
    fun formatsFriendly() {
        assertEquals("Under 10 s", RenderTimeEstimator.format(4_000))
        assertEquals("About 45 s", RenderTimeEstimator.format(42_000))
        assertEquals("About 2 min 15 s", RenderTimeEstimator.format(137_000))
    }
}
