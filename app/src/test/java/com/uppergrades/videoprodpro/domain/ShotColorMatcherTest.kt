package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import kotlin.math.abs
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ShotColorMatcherTest {

    private fun makeSolidSkinFrame(r: Int, g: Int, b: Int, count: Int = 200): IntArray {
        val color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        return IntArray(count) { color }
    }

    @Test
    fun computeCorrections_alignsWarmAndCoolShotsTowardConsistentConsensus() {
        // Shot 1: slightly warmer / redder AWB skin (215, 160, 138)
        val warmProfile = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(215, 160, 138))!!
        // Shot 2: slightly cooler / greener AWB skin (188, 166, 158)
        val coolProfile = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(188, 166, 158))!!

        val corrections = ShotColorMatcher.computeCorrections(
            mapOf("shot1" to warmProfile, "shot2" to coolProfile),
        )

        val c1 = corrections["shot1"]!!
        val c2 = corrections["shot2"]!!

        // Warm shot should reduce red & lift blue; cool shot should lift red & reduce blue
        assertThat(c1.rGain).isLessThan(1.0f)
        assertThat(c1.bGain).isGreaterThan(1.0f)
        assertThat(c2.rGain).isGreaterThan(1.0f)
        assertThat(c2.bGain).isLessThan(1.0f)

        // Applying each shot's LUT brings their resulting skin RGB much closer together
        val warmAfter = SkinToneColorLut.transformRgb(
            215f / 255f,
            160f / 255f,
            138f / 255f,
            VideoColorGrade(),
            c1,
        )
        val coolAfter = SkinToneColorLut.transformRgb(
            188f / 255f,
            166f / 255f,
            158f / 255f,
            VideoColorGrade(),
            c2,
        )

        val redGapBefore = abs(215f - 188f) / 255f
        val redGapAfter = abs(warmAfter[0] - coolAfter[0])
        val blueGapBefore = abs(138f - 158f) / 255f
        val blueGapAfter = abs(warmAfter[2] - coolAfter[2])

        assertThat(redGapAfter).isLessThan(redGapBefore * 0.35f)
        assertThat(blueGapAfter).isLessThan(blueGapBefore * 0.35f)
    }

    @Test
    fun computeCorrections_identicalShotsProduceIdentityCorrections() {
        val p1 = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(200, 162, 145))!!
        val p2 = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(200, 162, 145))!!

        val corrections = ShotColorMatcher.computeCorrections(mapOf("a" to p1, "b" to p2))
        assertThat(corrections["a"]!!.isIdentity).isTrue()
        assertThat(corrections["b"]!!.isIdentity).isTrue()
    }

    @Test
    fun computeCorrections_dampsCorrectionForNonFaceEstablishingBroll() {
        val face1 = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(205, 162, 145))!!
        val face2 = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(200, 160, 142))!!
        // Green outdoor foliage B-roll with no skin tones
        val broll = ShotColorMatcher.analyzeArgbPixels(makeSolidSkinFrame(80, 145, 75))!!
        assertThat(broll.hasReliableSkin).isFalse()

        val corrections = ShotColorMatcher.computeCorrections(
            mapOf("s1" to face1, "s2" to face2, "broll" to broll),
        )

        // B-roll gains stay conservatively bounded (never aggressively tinted to match skin)
        val cBroll = corrections["broll"]!!
        assertThat(cBroll.rGain).isAtMost(1.08f)
        assertThat(cBroll.gGain).isAtLeast(0.92f)
    }
}
