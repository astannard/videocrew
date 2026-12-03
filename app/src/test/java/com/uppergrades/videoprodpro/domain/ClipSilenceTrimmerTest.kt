package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ClipSilenceTrimmerTest {

    @Test
    fun computeTrimRangeMs_cropsLeadingDeadAirAndTrailingAutoStopSilence() {
        // 8.0s clip at 25ms per bucket = 320 buckets
        // 0.0s..2.0s (0..79): room tone (~0.004)
        // 2.0s..6.0s (80..239): speaking (~0.25)
        // 6.0s..8.0s (240..319): trailing 2s silence auto-stop tail (~0.004)
        val buckets = FloatArray(320) { i ->
            if (i in 80..239) 0.25f else 0.004f
        }

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 140L,
            tailPadMs = 220L,
        )

        // First speech at 2000ms - 140ms = 1860ms; last speech ends at 6000ms + 220ms = 6220ms
        assertThat(range.startMs).isEqualTo(1_860L)
        assertThat(range.endMs).isEqualTo(6_220L)
        assertThat(range.trimmedMs).isEqualTo(3_640L)
    }

    @Test
    fun computeTrimRangeMs_preservesExplicitEndHoldPoseDuration() {
        // 6.0s clip: speech 1.0s..3.0s (buckets 40..119), 3.0s..6.0s silence
        val buckets = FloatArray(240) { i ->
            if (i in 40..119) 0.22f else 0.003f
        }

        // Shot has <hold sec="0.8" end="true" /> -> tailPadMs = 800ms
        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 6_000L,
            leadInPadMs = 140L,
            tailPadMs = 800L,
        )

        assertThat(range.startMs).isEqualTo(860L)
        assertThat(range.endMs).isEqualTo(3_800L)
    }

    @Test
    fun computeTrimRangeMs_ignoresSingleFrameMicClickBeforeSpeech() {
        val buckets = FloatArray(200) { 0.004f }
        buckets[10] = 0.30f // isolated 25ms click at 250ms
        for (i in 60..140) {
            buckets[i] = 0.24f // actual speech starts at 1500ms
        }

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 5_000L,
            leadInPadMs = 140L,
            tailPadMs = 220L,
        )

        // Should start around 1500ms - 140ms = 1360ms, ignoring the click at 250ms
        assertThat(range.startMs).isEqualTo(1_360L)
    }

    @Test
    fun computeTrimRangeMs_keepsFullSilentBrollClipIntact() {
        val buckets = FloatArray(160) { 0.002f }

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 4_000L,
        )

        assertThat(range.startMs).isEqualTo(0L)
        assertThat(range.endMs).isEqualTo(4_000L)
        assertThat(range.trimmedMs).isEqualTo(0L)
    }

    @Test
    fun computeTrimRangeMs_rejectsIsolatedLeadingNoiseBurstBeforeLongPause() {
        // 8.0s clip (320 buckets @ 25ms):
        // 0.10s..0.30s (buckets 4..11): 200ms GO beep / breath inhale / wind gust (~0.16)
        // 0.30s..2.50s (buckets 12..99): 2.2s outdoor pause before speaking (~0.006)
        // 2.50s..6.00s (buckets 100..239): real sustained speech (~0.28)
        // 6.00s..8.00s (buckets 240..319): trailing silence (~0.006)
        val buckets = FloatArray(320) { 0.006f }
        for (i in 4..11) buckets[i] = 0.16f
        for (i in 100..239) buckets[i] = 0.28f

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 140L,
            tailPadMs = 220L,
        )

        // Should skip the 200ms leading noise burst and anchor at 2500ms - 140ms = 2360ms
        assertThat(range.startMs).isEqualTo(2_360L)
        assertThat(range.endMs).isEqualTo(6_220L)
    }

    @Test
    fun computeTrimRangeMs_preservesSteadyOutdoorAmbientWindClipWithoutSpeech() {
        // 5.0s outdoor establishing shot with steady wind ambient (~0.025..0.032) and no speech
        val buckets = FloatArray(200) { i ->
            0.025f + (i % 5) * 0.0015f
        }

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 5_000L,
        )

        assertThat(range.startMs).isEqualTo(0L)
        assertThat(range.endMs).isEqualTo(5_000L)
        assertThat(range.trimmedMs).isEqualTo(0L)
    }

    @Test
    fun computeTrimRangeMs_walksBackOverSoftLeadingConsonantWithoutClippingWordStart() {
        // 6.0s clip (240 buckets @ 25ms):
        // 0.00s..1.90s (0..75): room tone (~0.004)
        // 1.90s..2.00s (76..79): soft leading 's' / 'h' consonant (~0.045, between soft and core threshold)
        // 2.00s..4.50s (80..179): main voiced speech (~0.30)
        val buckets = FloatArray(240) { 0.004f }
        for (i in 76..79) buckets[i] = 0.045f
        for (i in 80..179) buckets[i] = 0.30f

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 6_000L,
            leadInPadMs = 140L,
            tailPadMs = 220L,
        )

        // Soft consonant starts at bucket 76 (1900ms) -> 1900ms - 140ms = 1760ms
        assertThat(range.startMs).isEqualTo(1_760L)
    }

    @Test
    fun computeTrimRangeMs_preservesExplicitStartHoldLeadInDuration() {
        // 8.0s clip: speech 3.0s..6.0s (buckets 120..239), <hold when="start" sec="2.0" />
        val buckets = FloatArray(320) { i ->
            if (i in 120..239) 0.25f else 0.004f
        }

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 2_000L,
            tailPadMs = 220L,
        )

        // Speech at 3000ms - 2000ms start hold = 1000ms
        assertThat(range.startMs).isEqualTo(1_000L)
        assertThat(range.endMs).isEqualTo(6_220L)
    }

    @Test
    fun computeTrimRangeMs_ignoresUltraBriefTrailingMechanicalClickAfterLongSilence() {
        // 8.0s clip: speech 1.0s..4.5s (40..179), 2.9s silence 4.5s..7.4s, 50ms phone-tap click at 7.4s..7.45s (296..297)
        val buckets = FloatArray(320) { 0.004f }
        for (i in 40..179) buckets[i] = 0.26f
        for (i in 296..297) buckets[i] = 0.22f

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 150L,
            tailPadMs = 360L,
        )

        // Should ignore the isolated 50ms mechanical click and crop after speech at 4500ms + 360ms = 4860ms
        assertThat(range.startMs).isEqualTo(850L)
        assertThat(range.endMs).isEqualTo(4_860L)
    }

    @Test
    fun computeTrimRangeMs_preservesQuietSentenceEndingAndFinalWord() {
        // 8.0s clip (320 buckets @ 25ms):
        // 1.0s..4.0s (40..159): main stressed dialogue (~0.30)
        // 4.0s..4.15s (160..165): brief natural breath/consonant pause (~0.005)
        // 4.15s..4.80s (166..191): quieter final word dropping off in volume (~0.040, ~13% of peak)
        // 4.80s..4.95s (192..197): soft trailing 's'/'t' decay (~0.018)
        // 4.95s..8.00s (198..319): trailing auto-stop silence (~0.004)
        val buckets = FloatArray(320) { 0.004f }
        for (i in 40..159) buckets[i] = 0.30f
        for (i in 166..191) buckets[i] = 0.040f
        for (i in 192..197) buckets[i] = 0.018f

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 150L,
            tailPadMs = 360L,
        )

        // Final word + trailing soft phoneme through 4950ms + 360ms tail pad = 5310ms MUST be preserved
        assertThat(range.endMs).isEqualTo(5_310L)
    }

    @Test
    fun computeTrimRangeMs_preservesPunchyShortFinalWordAfterDramaticPause() {
        // 8.0s clip: main speech 1.0s..3.5s (40..139), 0.8s dramatic pause, 250ms final word "Now." at 4.3s..4.55s (172..181)
        val buckets = FloatArray(320) { 0.004f }
        for (i in 40..139) buckets[i] = 0.28f
        for (i in 172..181) buckets[i] = 0.16f

        val range = ClipSilenceTrimmer.computeTrimRangeMs(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
            leadInPadMs = 150L,
            tailPadMs = 360L,
        )

        // Short 250ms final word ending at 4550ms MUST NOT be dropped -> 4550ms + 360ms = 4910ms
        assertThat(range.endMs).isEqualTo(4_910L)
    }

    @Test
    fun computeTrimRange_respectsCutTightnessPresetsAndExplicitHolds() {
        // 8.0s clip: speech 2.0s..5.0s (buckets 80..199)
        val buckets = FloatArray(320) { i ->
            if (i in 80..199) 0.25f else 0.004f
        }
        val envelope = ClipAudioEnvelope(
            bucketRms = buckets,
            bucketDurationMs = 25,
            totalDurationMs = 8_000L,
        )

        val punchy = ClipSilenceTrimmer.computeTrimRange(envelope, cutTightness = CutTightness.PUNCHY)
        val natural = ClipSilenceTrimmer.computeTrimRange(envelope, cutTightness = CutTightness.NATURAL)
        val relaxed = ClipSilenceTrimmer.computeTrimRange(envelope, cutTightness = CutTightness.RELAXED)

        assertThat(punchy.startMs).isEqualTo(2_000L - CutTightness.PUNCHY.leadInPadMs)
        assertThat(punchy.endMs).isEqualTo(5_000L + CutTightness.PUNCHY.tailPadMs)
        assertThat(punchy.keptDurationMs).isLessThan(natural.keptDurationMs)
        assertThat(natural.keptDurationMs).isLessThan(relaxed.keptDurationMs)

        // Explicit VPML <hold> still wins over Punchy preset so intentional poses are preserved
        val punchyWithHold = ClipSilenceTrimmer.computeTrimRange(
            envelope = envelope,
            endHoldSeconds = 0.8f,
            cutTightness = CutTightness.PUNCHY,
        )
        assertThat(punchyWithHold.endMs).isEqualTo(5_800L)
    }
}
