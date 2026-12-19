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
    fun refineMaskWithRgbEdgesSnapsWhiteShirtBoundaryAndSuppressesWallHalo() {
        // 5x3 strip: columns 0..2 are bright white t-shirt, columns 3..4 are darker wall.
        // Column 2 (sleeve edge) has uncertain ML Kit confidence 0.40f; column 3 (wall edge) has halo 0.35f.
        val whiteShirt = 0xFFF4F4F2.toInt()
        val darkWall = 0xFF6E6A64.toInt()
        val width = 5
        val height = 3
        val rgb = IntArray(width * height) { idx ->
            if (idx % width <= 2) whiteShirt else darkWall
        }
        val conf = FloatArray(width * height) { idx ->
            when (idx % width) {
                0, 1 -> 0.96f
                2 -> 0.40f // uncertain white sleeve edge
                3 -> 0.35f // soft background halo next to sleeve
                else -> 0.02f
            }
        }

        val refined = SubjectMaskMath.refineMaskWithRgbEdges(conf, rgb, width, height)
        // Center row (y = 1): white sleeve edge snaps cleanly into solid foreground
        assertTrue("Expected white sleeve pixel > 0.85, got ${refined[width + 2]}", refined[width + 2] > 0.85f)
        // Center row (y = 1): background wall halo snaps cleanly down well below DEFAULT_EDGE_LOW
        assertTrue("Expected wall halo pixel < 0.15, got ${refined[width + 3]}", refined[width + 3] < 0.15f)
        // After quantization, white sleeve is 100% opaque (255) and wall halo is 100% clear (0)
        val quantized = SubjectMaskMath.quantizeFeatheredMask(refined)
        assertEquals(255, quantized[width + 2].toInt() and 0xFF)
        assertEquals(0, quantized[width + 3].toInt() and 0xFF)
    }

    @Test
    fun sharpenCutoutOcclusionReducesSemiTransparentEdgeBleed() {
        assertEquals(0f, SubjectMaskMath.sharpenCutoutOcclusion(0.20f), 0.0001f)
        assertEquals(0.5f, SubjectMaskMath.sharpenCutoutOcclusion(0.50f), 0.001f)
        assertEquals(1f, SubjectMaskMath.sharpenCutoutOcclusion(0.80f), 0.0001f)
    }

    @Test
    fun refineMaskWithRgbEdgesDoesNotErodeWhiteSleeveAgainstCreamWall() {
        // White sleeve (cols 0..2) next to a very similar off-white/cream wall (cols 3..4).
        // ML Kit gives moderate confidence 0.42f on col 2 (sleeve edge) and 0.0f on wall.
        val whiteSleeve = 0xFFF2F1EC.toInt()
        val creamWall = 0xFFEAE6DC.toInt()
        val width = 5
        val height = 3
        val rgb = IntArray(width * height) { idx ->
            if (idx % width <= 2) whiteSleeve else creamWall
        }
        val conf = FloatArray(width * height) { idx ->
            when (idx % width) {
                0, 1 -> 0.80f
                2 -> 0.42f // white sleeve edge next to similar cream wall
                else -> 0.0f
            }
        }

        val refined = SubjectMaskMath.refineMaskWithRgbEdges(conf, rgb, width, height)
        // Must NOT erode the white sleeve pixel below its ML Kit confidence!
        assertTrue(
            "White sleeve pixel should not be eroded by cream wall, got ${refined[width + 2]}",
            refined[width + 2] >= 0.42f,
        )
    }

    @Test
    fun fuseWithEmptyRoomBackgroundRescuesDroppedWhiteSleeveWhileIgnoringPlayingTv() {
        // 16x10 scene: dark fireplace/speaker background (rgb 40,42,46) with a playing bright TV
        // in the far top-right corner (cols 12..15, rows 0..3) and a white sleeve across rows 4..6, cols 3..9.
        val w = 16
        val h = 10
        val darkWall = 0xFF282A2E.toInt()
        val whiteSleeve = 0xFFF0F0EE.toInt()
        val tvBrightOrange = 0xFFFF8822.toInt()

        val bgRgb = IntArray(w * h) { darkWall }
        val frameRgb = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 4..6 && x in 3..9 -> whiteSleeve
                y in 0..3 && x in 12..15 -> tvBrightOrange // playing TV changed wildly vs empty room
                else -> darkWall
            }
        }
        // ML Kit sees torso/upper arm solidly at cols 3..6, drops to weak/zero on outstretched forearm cols 7..9
        val mlConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 4..6 && x in 3..6 -> 0.92f
                y in 4..6 && x == 7 -> 0.14f // weak ML Kit signal on forearm
                y in 4..6 && x in 8..9 -> 0.0f // dropped completely on wrist/hand
                else -> 0.01f
            }
        }

        val fused = SubjectMaskMath.fuseWithEmptyRoomBackground(
            confidence = mlConf,
            frameRgb = frameRgb,
            backgroundRgb = bgRgb,
            width = w,
            height = h,
        )
        // Outstretched white forearm (x=7,8,9 on row 5) should be rescued cleanly into solid foreground
        assertTrue("Expected x=7 rescued > 0.80, got ${fused[5 * w + 7]}", fused[5 * w + 7] > 0.80f)
        assertTrue("Expected x=8 rescued > 0.75, got ${fused[5 * w + 8]}", fused[5 * w + 8] > 0.75f)
        assertTrue("Expected x=9 rescued > 0.75, got ${fused[5 * w + 9]}", fused[5 * w + 9] > 0.75f)
        // Disconnected playing TV in top-right must remain background!
        assertTrue("Expected playing TV to stay < 0.05, got ${fused[1 * w + 14]}", fused[1 * w + 14] < 0.05f)
    }

    @Test
    fun fillBacklitForegroundHolesBridgesNarrowBiteAcrossThinForearm() {
        // 7x5 horizontal white sleeve at row 2 with a 1px dip in the middle (col 3)
        val w = 7
        val h = 5
        val conf = FloatArray(w * h) { 0.02f }
        for (x in 1..5) {
            conf[2 * w + x] = if (x == 3) 0.08f else 0.88f
        }
        val healed = SubjectMaskMath.fillBacklitForegroundHoles(conf, width = w, height = h)
        assertTrue("Expected sleeve bite healed > 0.75, got ${healed[2 * w + 3]}", healed[2 * w + 3] > 0.75f)
        // Empty wall above sleeve stays background
        assertTrue("Expected empty wall to stay < 0.10, got ${healed[3]}", healed[3] < 0.10f)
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
