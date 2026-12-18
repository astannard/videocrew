package com.uppergrades.videoprodpro.domain

import com.uppergrades.videoprodpro.billing.ProTrialPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectMaskMathTest {

    @Test
    fun smoothstepClampsAndInterpolatesSmoothly() {
        assertEquals(0f, SubjectMaskMath.smoothstep(0.35f, 0.72f, 0.10f), 0.0001f)
        assertEquals(0f, SubjectMaskMath.smoothstep(0.35f, 0.72f, 0.35f), 0.0001f)
        assertEquals(0.5f, SubjectMaskMath.smoothstep(0.35f, 0.72f, 0.535f), 0.001f)
        assertEquals(1f, SubjectMaskMath.smoothstep(0.35f, 0.72f, 0.72f), 0.0001f)
        assertEquals(1f, SubjectMaskMath.smoothstep(0.35f, 0.72f, 0.99f), 0.0001f)
    }

    @Test
    fun temporalBlendSmoothsSingleFrameJitter() {
        val prev = floatArrayOf(0f, 1f, 0.5f)
        val curr = floatArrayOf(1f, 0f, 0.5f)

        val blended = SubjectMaskMath.blendTemporalConfidence(prev, curr, currentWeight = 0.65f)
        assertEquals(0.65f, blended[0], 0.001f)
        assertEquals(0.35f, blended[1], 0.001f)
        assertEquals(0.50f, blended[2], 0.001f)

        // First frame without previous passes through unchanged
        val first = SubjectMaskMath.blendTemporalConfidence(null, curr, currentWeight = 0.65f)
        assertEquals(1f, first[0], 0.001f)
        assertEquals(0f, first[1], 0.001f)

        // Asymmetric attack/decay snaps on entry faster than it drops on brief backlit dips
        val asym = SubjectMaskMath.blendTemporalConfidence(
            previous = floatArrayOf(0f, 1f),
            current = floatArrayOf(1f, 0f),
            currentWeight = 0.82f,
            decayWeight = 0.36f,
        )
        assertEquals(0.82f, asym[0], 0.001f)
        assertEquals(0.64f, asym[1], 0.001f)
    }

    @Test
    fun fillBacklitForegroundHolesHealsCenterDipWithoutBleedingIntoBackground() {
        // 3x3 grid: person surrounds center backlit dip (0.10f)
        val surrounded = floatArrayOf(
            0.9f, 0.9f, 0.9f,
            0.9f, 0.1f, 0.9f,
            0.9f, 0.9f, 0.9f,
        )
        val healed = SubjectMaskMath.fillBacklitForegroundHoles(surrounded, width = 3, height = 3)
        assertTrue(healed[4] > 0.8f)

        // Empty background curtain stays 0
        val emptyBg = FloatArray(9) { 0.03f }
        val untouched = SubjectMaskMath.fillBacklitForegroundHoles(emptyBg, width = 3, height = 3)
        assertEquals(0.03f, untouched[4], 0.001f)
    }

    @Test
    fun emptyRoomGateSuppressesTinySpecksAndPassesRealPerson() {
        val emptyWithSpeck = FloatArray(100) { 0.02f }
        emptyWithSpeck[10] = 0.60f // 1% speck -> below 1.2% person threshold
        val cleared = SubjectMaskMath.applyEmptyRoomGate(emptyWithSpeck)
        assertEquals(0f, cleared[10], 0.0001f)

        val withPerson = FloatArray(100) { if (it < 20) 0.90f else 0.02f }
        val kept = SubjectMaskMath.applyEmptyRoomGate(withPerson)
        assertEquals(0.90f, kept[0], 0.0001f)
    }

    @Test
    fun computeOverlayNormalizedRectMapsNdcToTopDownUv() {
        // Upper third NDC Y = 0.42 => centerV = (1 - 0.42)/2 = 0.29
        val rect = SubjectMaskMath.computeOverlayNormalizedRect(
            overlayWidth = 540,
            overlayHeight = 192,
            videoWidth = 1080,
            videoHeight = 1920,
            ndcAnchorX = 0f,
            ndcAnchorY = 0.42f,
            scale = 1.0f,
        )
        assertEquals(0.25f, rect.left, 0.001f)
        assertEquals(0.75f, rect.right, 0.001f)
        assertEquals(0.24f, rect.top, 0.001f)
        assertEquals(0.34f, rect.bottom, 0.001f)
    }

    @Test
    fun applySubjectCutoutErasesPixelsCoveredByPersonAndKeepsBackground() {
        // 4x2 mask: left half is background (0), right half is foreground person (255)
        val maskBytes = byteArrayOf(
            0, 0, 255.toByte(), 255.toByte(),
            0, 0, 255.toByte(), 255.toByte(),
        )
        val mask = SubjectMaskFrame(width = 4, height = 2, alphaBytes = maskBytes)
        val fullRect = NormalizedOverlayRect(left = 0f, top = 0f, right = 1f, bottom = 1f)

        val opaqueWhite = 0xFFF5F2EB.toInt()
        val transparent = 0x00000000
        val basePixels = intArrayOf(
            opaqueWhite, transparent, opaqueWhite, opaqueWhite,
            opaqueWhite, opaqueWhite, opaqueWhite, opaqueWhite,
        )
        val outPixels = IntArray(basePixels.size)

        SubjectMaskMath.applySubjectCutoutToTitlePixels(
            basePixels = basePixels,
            outPixels = outPixels,
            overlayWidth = 4,
            overlayHeight = 2,
            mask = mask,
            overlayRect = fullRect,
        )

        // Far-left pixel is over background -> stays fully opaque off-white
        assertEquals(255, (outPixels[0] ushr 24) and 0xFF)
        assertEquals(0xF5F2EB, outPixels[0] and 0x00FFFFFF)
        // Transparent background pixel stays transparent
        assertEquals(0, outPixels[1])
        // Far-right pixel is over solid person -> alpha erased to 0 while RGB preserved
        assertEquals(0, (outPixels[3] ushr 24) and 0xFF)
        assertEquals(0, (outPixels[7] ushr 24) and 0xFF)
    }

    @Test
    fun stabilizeThreeFrameHasZeroMotionLagAndHealsGlareDip() {
        val prev = floatArrayOf(0.0f, 0.95f, 0.90f, 0.02f)
        val curr = floatArrayOf(0.85f, 0.0f, 0.25f, 0.35f)
        val next = floatArrayOf(0.95f, 0.0f, 0.88f, 0.04f)

        val out = SubjectMaskMath.stabilizeThreeFrame(prev, curr, next)
        // Index 0: fast walk-in entry -> zero lag (passes 0.85 untouched)
        assertEquals(0.85f, out[0], 0.001f)
        // Index 1: fast walk-out exit -> zero trailing ghost (passes 0.0 untouched)
        assertEquals(0.0f, out[1], 0.001f)
        // Index 2: single-frame backlit glare dip surrounded by strong foreground -> healed
        assertTrue(out[2] >= 0.80f)
        // Index 3: isolated single-frame empty-room speckle -> damped
        assertTrue(out[3] < 0.20f)
    }

    @Test
    fun maskSequenceResolvesNearestFrameIndexAcrossHookWindow() {
        val f0 = SubjectMaskFrame(1, 1, byteArrayOf(0))
        val f1 = SubjectMaskFrame(1, 1, byteArrayOf(128.toByte()))
        val f2 = SubjectMaskFrame(1, 1, byteArrayOf(255.toByte()))
        val seq = SubjectMaskSequence(frames = listOf(f0, f1, f2), frameIntervalMs = 67L, durationMs = 200L)

        assertFalse(seq.isEmpty)
        assertEquals(0, seq.frameIndexAt(0L))
        assertEquals(0, seq.frameIndexAt(30L))
        // 50ms is closer to 67ms (f1) than 0ms (f0) -> nearest rounding eliminates half-step lag
        assertEquals(1, seq.frameIndexAt(50L))
        assertEquals(1, seq.frameIndexAt(70L))
        assertEquals(2, seq.frameIndexAt(150L))
        assertEquals(2, seq.frameIndexAt(5_000L))
        assertNotNull(seq.frameAt(70L))
        assertEquals(f1, seq.frameAt(70L))
    }

    @Test
    fun proPolishSummaryDistinguishesBehindPersonDepthHook() {
        val frontSummary = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
            hasHookTitle = true,
            hasHookTitleBehindPerson = false,
        )
        assertTrue(frontSummary.hasProPolish)
        assertEquals(listOf("Opening Hook Title (3D)"), frontSummary.enabledFeatures)

        val behindSummary = ProTrialPolicy.evaluateAssemblyProPolish(
            matchColorAcrossShots = false,
            includedShotCount = 1,
            skinRednessReduction = 0f,
            warmth = 0f,
            matchAudioLoudness = false,
            windFilterEnabled = false,
            hasMusic = false,
            burnCaptions = false,
            hasIntro = false,
            hasOutro = false,
            hasHookTitle = true,
            hasHookTitleBehindPerson = true,
        )
        assertTrue(behindSummary.hasProPolish)
        assertEquals(listOf("Opening Hook Title (3D Behind Person)"), behindSummary.enabledFeatures)
    }
}
