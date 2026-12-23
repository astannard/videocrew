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
    fun yourSixSecondBehindPersonClipIsEstimatedSlightlyHigh() {
        // Measured: 6.3 s clip, hook held the whole clip behind the person -> 47 s on an S23.
        val est = RenderTimeEstimator.estimateTotalMs(
            RenderTimeEstimator.Inputs(videoSec = 6.3, hookTitleSec = 6.2, hookBehindPerson = true),
            RenderTimeEstimator.DEFAULT_MS_PER_UNIT,
        )
        assertTrue("estimate $est", est in 47_000L..70_000L)
        // Measured: walk-out title held ~14.2 s of a ~15 s clip -> 121 s.
        val walkOut = RenderTimeEstimator.estimateTotalMs(
            RenderTimeEstimator.Inputs(videoSec = 15.0, hookTitleSec = 14.4, hookBehindPerson = true),
            RenderTimeEstimator.DEFAULT_MS_PER_UNIT,
        )
        assertTrue("walk-out estimate $walkOut", walkOut in 121_000L..160_000L)
    }

    @Test
    fun remainingFollowsTheWorkNotTheTimelineBar() {
        val inputs = RenderTimeEstimator.Inputs(videoSec = 20.0, hookTitleSec = 5.0, hookBehindPerson = true)
        val share = RenderTimeEstimator.hookShare(inputs)
        // Timeline bar at 60% but only a fifth of the hook is done: most of the work remains.
        val wp = RenderTimeEstimator.workProgress(0.6f, 0.2f, share)
        assertTrue("work progress $wp", wp < 0.35)
        // At 99% with the hook finished, little time is left.
        val done = RenderTimeEstimator.workProgress(0.99f, 1f, share)
        assertTrue(RenderTimeEstimator.remainingMs(60_000L, 47_000L, done) < 2_000L)
    }

    @Test
    fun remainingStartsFromPlan() {
        assertEquals(50_000L, RenderTimeEstimator.remainingMs(60_000L, 10_000L, 0.05))
    }

    @Test
    fun slowerExportIsAdoptedFasterOneEasesDown() {
        assertEquals(990.0, RenderTimeEstimator.updatedMsPerUnit(500.0, units = 100.0, actualMs = 102_000L), 1e-6)
        assertEquals(350.0, RenderTimeEstimator.updatedMsPerUnit(500.0, units = 100.0, actualMs = 23_000L), 1e-6)
    }

    @Test
    fun formatsFriendly() {
        assertEquals("Under 10 s", RenderTimeEstimator.format(4_000))
        assertEquals("About 45 s", RenderTimeEstimator.format(42_000))
        assertEquals("About 2 min 15 s", RenderTimeEstimator.format(137_000))
    }
}
