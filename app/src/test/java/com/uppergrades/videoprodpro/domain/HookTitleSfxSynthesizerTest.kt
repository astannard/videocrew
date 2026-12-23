package com.uppergrades.videoprodpro.domain

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HookTitleSfxSynthesizerTest {

    @Test
    fun `returns empty events when hook title or soundFx is disabled`() {
        val disabledSfx = HookTitleConfig(
            enabled = true,
            text = "BIG HOOK",
            entranceTransition = HookTitleEntranceTransition.DROP_IN,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            soundFxEnabled = false,
        )
        val disabledHook = disabledSfx.copy(enabled = false, soundFxEnabled = true)

        assertTrue(HookTitleSfxPlanner.planEvents(disabledSfx).isEmpty())
        assertTrue(HookTitleSfxPlanner.planEvents(disabledHook).isEmpty())
    }

    @Test
    fun `schedules impact thuds per stacked line for Drop and Land plus clatter on Peel and Drop`() {
        val config = HookTitleConfig(
            enabled = true,
            text = "3 TIPS FOR VIDEO",
            layoutMode = HookTitleLayoutMode.WORD_STACK,
            durationMs = 4_000L,
            entranceTransition = HookTitleEntranceTransition.DROP_IN,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            soundFxEnabled = true,
        )
        val introMs = 2_000L
        val events = HookTitleSfxPlanner.planEvents(
            config = config,
            hookStartMs = introMs,
            clipKeptDurationMs = 8_000L,
        )

        val thuds = events.filter { it.kind == HookSfxKind.IMPACT_THUD }
        val clatters = events.filter { it.kind == HookSfxKind.PEEL_CLATTER }

        assertEquals("Expected 4 line impact thuds for 4-word stack", 4, thuds.size)
        assertTrue("Expected 4..6 peel clatter taps, got ${clatters.size}", clatters.size in 4..6)
        assertTrue("All events must occur at or after intro offset", events.all { it.timeMs >= introMs })
        assertTrue(
            "Impact thuds must finish well before peel clatter exit starts",
            thuds.last().timeMs < clatters.first().timeMs,
        )
        // Monotonic ordering
        for (i in 1 until events.size) {
            assertTrue(events[i].timeMs >= events[i - 1].timeMs)
        }
    }

    @Test
    fun `schedules walk-out collapse clatter near walk-out trigger timestamp`() {
        val config = HookTitleConfig(
            enabled = true,
            text = "STAY TUNED",
            entranceTransition = HookTitleEntranceTransition.WALL_SNAP,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
            walkOutTriggerMs = 6_200L,
            soundFxEnabled = true,
        )
        val events = HookTitleSfxPlanner.planEvents(
            config = config,
            hookStartMs = 0L,
            clipKeptDurationMs = 9_000L,
        )

        assertTrue(events.any { it.kind == HookSfxKind.WALL_WHOOSH })
        val clatters = events.filter { it.kind == HookSfxKind.PEEL_CLATTER }
        assertTrue("Expected peel clatters on walk-out", clatters.isNotEmpty())
        assertTrue(
            "Walk-out clatter should begin at or after 6200ms trigger, got ${clatters.first().timeMs}",
            clatters.first().timeMs >= 6_200L,
        )
    }

    @Test
    fun `schedules crisp word pop per word for Word Pop entrance`() {
        val config = HookTitleConfig(
            enabled = true,
            text = "STOP SCROLLING NOW",
            entranceTransition = HookTitleEntranceTransition.WORD_POP,
            exitTransition = HookTitleExitTransition.FADE,
            soundFxEnabled = true,
        )
        val events = HookTitleSfxPlanner.planEvents(config)
        val pops = events.filter { it.kind == HookSfxKind.WORD_POP }
        assertEquals(3, pops.size)
        assertTrue(pops[0].timeMs < pops[1].timeMs && pops[1].timeMs < pops[2].timeMs)
        assertTrue("Pitch should ascend slightly across words", pops[2].pitchMultiplier > pops[0].pitchMultiplier)
    }

    @Test
    fun `synthesizer generates deterministic finite bounded non-silent audio for every SFX kind`() {
        for (kind in HookSfxKind.entries) {
            val ev = HookSfxEvent(timeMs = 500L, kind = kind, intensity = 1.0f, pitchMultiplier = 1.0f)
            val pcmA = HookTitleSfxSynthesizer.synthesizeEvent(ev, sampleRateHz = 48_000)
            val pcmB = HookTitleSfxSynthesizer.synthesizeEvent(ev, sampleRateHz = 48_000)

            assertTrue("Expected non-empty PCM for $kind", pcmA.size >= 1_000)
            assertEquals("Synthesis must be deterministic for $kind", pcmA.size, pcmB.size)

            var maxPeak = 0f
            for (i in pcmA.indices) {
                assertEquals("Deterministic sample mismatch at $i for $kind", pcmA[i], pcmB[i], 0f)
                assertTrue("Sample must be finite for $kind", pcmA[i].isFinite())
                val a = abs(pcmA[i])
                if (a > maxPeak) maxPeak = a
            }
            assertTrue("Expected audible peak > 0.05 for $kind, got $maxPeak", maxPeak > 0.05f)
            assertTrue("Expected peak < 0.95 (safe headroom) for $kind, got $maxPeak", maxPeak < 0.95f)
        }
    }

    @Test
    fun `describeActiveCues accurately reflects selected transitions`() {
        val soft = HookTitleConfig(
            enabled = true,
            text = "HELLO",
            entranceTransition = HookTitleEntranceTransition.SOFT_FADE,
            exitTransition = HookTitleExitTransition.FADE,
        )
        assertTrue(HookTitleSfxPlanner.describeActiveCues(soft).contains("Drop & Land"))

        val active = soft.copy(
            entranceTransition = HookTitleEntranceTransition.DROP_IN,
            exitTransition = HookTitleExitTransition.UNSTICK_DROP,
            exitTrigger = HookTitleExitTrigger.ON_WALK_OUT,
        )
        val desc = HookTitleSfxPlanner.describeActiveCues(active)
        assertTrue(desc.contains("Thud on land"))
        assertTrue(desc.contains("Clatter on walk-out"))
    }
}
