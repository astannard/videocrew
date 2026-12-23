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

    @Test
    fun fuseWithEmptyRoomBackgroundBailsOutInWindyOutdoorScenesToPreventHaloBlobs() {
        // 20x10 outdoor scene: lower half is static dirt ground (keeps median diff low),
        // upper ~30% has swaying trees/sunlit leaves (pushes 85th-percentile bg diff > 22).
        // A faint ML Kit halo (0.15f) around the speaker must NOT be inflated into a foreground blob.
        val w = 20
        val h = 10
        val staticDirt = 0xFF5A4A3A.toInt()
        val treeBg = 0xFF2E4028.toInt()
        val swayedBrightSky = 0xFFC8E0F4.toInt()
        val personBlue = 0xFF2860A8.toInt()

        val bgRgb = IntArray(w * h) { idx ->
            val y = idx / w
            if (y < 4) treeBg else staticDirt
        }
        val frameRgb = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 3..8 && x in 8..11 -> personBlue
                y < 4 -> swayedBrightSky // outdoor wind/sunlight shift in upper background
                else -> staticDirt
            }
        }
        val mlConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 3..8 && x in 8..11 -> 0.92f
                y == 3 && (x == 7 || x == 12) -> 0.15f // faint halo next to swaying foliage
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
        // Halo pixel beside person must stay at 0.15f (never inflated by swaying outdoor background)
        assertEquals(0.15f, fused[3 * w + 7], 0.001f)
        assertEquals(0.15f, fused[3 * w + 12], 0.001f)
    }

    @Test
    fun emptyRoomBackgroundModelAndGeodesicBfsRescueCapAndTrousersWhileIgnoringWindAndShadows() {
        val w = 24
        val h = 24
        val brightSky = 0xFFD2E0F0.toInt()
        val darkTwig = 0xFF2D3A24.toInt()
        val sunlitMoss = 0xFF788C50.toInt()
        val mossShadow = 0xFF4E5B34.toInt() // ~65% brightness darkened moss (cast shadow)
        val oliveCap = 0xFF48523A.toInt()
        val jacketBlue = 0xFF2D5FA5.toInt()
        val darkTrousers = 0xFF181E30.toInt()

        fun makeEmptyFrame(swayState: Boolean): IntArray = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y < 8 && (x <= 5 || x >= 18) -> if (swayState) darkTwig else brightSky
                y < 8 -> brightSky
                else -> sunlitMoss
            }
        }

        val bgModel = EmptyRoomBackgroundModel()
        bgModel.addEmptyFrame(makeEmptyFrame(false), w, h)
        bgModel.addEmptyFrame(makeEmptyFrame(true), w, h)
        bgModel.addEmptyFrame(makeEmptyFrame(false), w, h)

        val meanRgb = bgModel.readyMeanRgb(w, h)
        val maxDev = bgModel.readyMaxDev(w, h)
        assertNotNull(meanRgb)
        assertNotNull(maxDev)

        val frameRgb = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 3..5 && x in 10..13 -> oliveCap
                y in 6..13 && x in 9..14 -> jacketBlue
                y in 14..21 && x in 10..13 -> darkTrousers
                y in 18..21 && x in 14..16 -> mossShadow
                y < 8 && (x <= 5 || x >= 18) -> darkTwig // wind sway active
                y < 8 -> brightSky
                else -> sunlitMoss
            }
        }
        val mlConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 6..13 && x in 9..14 -> 0.92f // ML Kit detects torso/head solidly
                y == 4 && x == 5 -> 0.14f // faint halo next to swaying foliage
                else -> 0.01f // ML Kit drops olive cap & dark trousers
            }
        }

        val fused = SubjectMaskMath.fuseWithEmptyRoomBackground(
            confidence = mlConf,
            frameRgb = frameRgb,
            backgroundRgb = meanRgb,
            width = w,
            height = h,
            backgroundMaxDev = maxDev,
        )

        // Cap above head and dark trousers below torso must be rescued cleanly
        assertTrue("Expected olive cap rescued > 0.80, got ${fused[4 * w + 11]}", fused[4 * w + 11] > 0.80f)
        assertTrue("Expected dark trousers rescued > 0.80, got ${fused[18 * w + 11]}", fused[18 * w + 11] > 0.80f)
        // Cast ground shadow beside trousers must NOT be pulled into foreground
        assertTrue("Expected cast shadow rejected < 0.10, got ${fused[19 * w + 15]}", fused[19 * w + 15] < 0.10f)
        // Swaying outdoor foliage and faint halo beside it must NOT inflate
        assertTrue("Expected swaying twig < 0.10, got ${fused[4 * w + 3]}", fused[4 * w + 3] < 0.10f)
        assertTrue("Expected halo beside swaying twig <= 0.15, got ${fused[4 * w + 5]}", fused[4 * w + 5] <= 0.15f)
    }

    @Test
    fun liveSubjectMaskHolderReturnsExactNearestAndEvictsOldest() {
        val holder = LiveSubjectMaskHolder(maxEntries = 3)
        assertFalse(holder.hasProducedMasks())

        val f0 = SubjectMaskFrame(1, 1, byteArrayOf(10))
        val f1 = SubjectMaskFrame(1, 1, byteArrayOf(20))
        val f2 = SubjectMaskFrame(1, 1, byteArrayOf(30))
        val f3 = SubjectMaskFrame(1, 1, byteArrayOf(40))

        holder.put(0L, f0)
        holder.put(33_333L, f1)
        holder.put(66_666L, f2)
        assertTrue(holder.hasProducedMasks())

        assertEquals(f1, holder.get(33_333L))
        assertEquals(f1, holder.get(35_000L))
        assertEquals(f2, holder.get(150_000L)) // within 100ms fallback tolerance
        assertEquals(null, holder.get(300_000L)) // beyond fallback tolerance

        holder.put(100_000L, f3)
        assertEquals(f1, holder.get(0L)) // 0L evicted; falls back within 100ms to f1 (33_333L)
        assertEquals(null, holder.get(0L, toleranceUs = 10_000L).takeIf { it == f0 })
        assertEquals(f3, holder.get(100_000L))
    }

    @Test
    fun fuseWithEmptyRoomBackgroundRejectsDeepSunlitDirtShadowWithoutAbortingCapRescue() {
        // Reproduces outdoor direct-sunlight full-body shot:
        // Speaker's boots touch a huge deep cast shadow on bright sunlit dirt (diffFromBg ~105).
        // Previously, d >= 72 bypassed shadow rejection, flooded the dirt shadow, hit the BFS
        // safety ceiling, and reverted ALL of BFS including the speaker's baseball cap!
        val w = 32
        val h = 40
        val brightSky = 0xFF8CC3F0.toInt()
        val sunlitDirt = 0xFFA58A70.toInt()
        val deepDirtShadow = 0xFF4B3E32.toInt() // ~45% darkened sunlit dirt (diffFromBg ~105!)
        val khakiCap = 0xFF827D6E.toInt()
        val jacketBlue = 0xFF2D5FA5.toInt()
        val darkTrousers = 0xFF181E30.toInt()

        val emptyFrame = IntArray(w * h) { idx ->
            if (idx / w < 14) brightSky else sunlitDirt
        }
        val bgModel = EmptyRoomBackgroundModel()
        bgModel.addEmptyFrame(emptyFrame, w, h)
        bgModel.addEmptyFrame(emptyFrame, w, h)

        val frameRgb = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 4..6 && x in 13..18 -> khakiCap
                y in 7..15 && x in 12..19 -> jacketBlue
                y in 16..22 && x in 13..18 -> darkTrousers
                // Huge deep cast shadow touching boots and spreading across the bottom sunlit dirt
                y in 23..39 && x in 6..26 -> deepDirtShadow
                y < 14 -> brightSky
                else -> sunlitDirt
            }
        }
        val mlConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 7..15 && x in 12..19 -> 0.92f // ML Kit detects face + jacket solidly
                else -> 0.01f // ML Kit drops khaki cap & dark trousers
            }
        }

        val fused = SubjectMaskMath.fuseWithEmptyRoomBackground(
            confidence = mlConf,
            frameRgb = frameRgb,
            backgroundRgb = bgModel.readyMeanRgb(w, h),
            width = w,
            height = h,
            backgroundMaxDev = bgModel.readyMaxDev(w, h),
        )

        // Khaki cap above head & dark trousers below jacket must BOTH be rescued cleanly
        assertTrue("Expected khaki cap rescued > 0.85, got ${fused[5 * w + 15]}", fused[5 * w + 15] > 0.85f)
        assertTrue("Expected dark trousers rescued > 0.80, got ${fused[19 * w + 15]}", fused[19 * w + 15] > 0.80f)
        // Deep sunlit dirt shadow touching boots must be cleanly rejected (< 0.10)
        assertTrue("Expected deep dirt shadow rejected < 0.10, got ${fused[26 * w + 15]}", fused[26 * w + 15] < 0.10f)
    }

    @Test
    fun fuseWithEmptyRoomBackgroundCompensatesOutdoorMultiplicativeAutoExposure() {
        val w = 24
        val h = 24
        val emptySky = 0xFFA0BED6.toInt()
        val emptyDirt = 0xFF6E5A46.toInt()
        // Camera auto-exposure boosts frame brightness by ~18% when dark clothing enters frame
        val shiftedSky = 0xFFBDE0FC.toInt()
        val shiftedDirt = 0xFF826A53.toInt()
        val khakiCap = 0xFF706B5A.toInt()
        val jacketBlue = 0xFF285AA0.toInt()

        val emptyFrame = IntArray(w * h) { idx -> if (idx / w < 10) emptySky else emptyDirt }
        val bgModel = EmptyRoomBackgroundModel()
        bgModel.addEmptyFrame(emptyFrame, w, h)
        bgModel.addEmptyFrame(emptyFrame, w, h)

        val frameRgb = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y in 3..5 && x in 10..13 -> khakiCap
                y in 6..15 && x in 9..14 -> jacketBlue
                y < 10 -> shiftedSky
                else -> shiftedDirt
            }
        }
        val mlConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (y in 6..15 && x in 9..14) 0.92f else 0.01f
        }

        val fused = SubjectMaskMath.fuseWithEmptyRoomBackground(
            confidence = mlConf,
            frameRgb = frameRgb,
            backgroundRgb = bgModel.readyMeanRgb(w, h),
            width = w,
            height = h,
            backgroundMaxDev = bgModel.readyMaxDev(w, h),
        )
        assertTrue("Expected cap rescued under +18% AE shift, got ${fused[4 * w + 11]}", fused[4 * w + 11] > 0.80f)
        assertTrue("Expected shifted sky stays bg, got ${fused[2 * w + 2]}", fused[2 * w + 2] < 0.05f)
    }

    @Test
    fun computePersonCropBoxAndMergeZoomedConfidenceSharpenDistantSubjectWithoutSeams() {
        val w = 100
        val h = 160
        // Distant full-body person in center (x=36..64, y=40..100 -> ~10.5% area)
        val fullConf = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 36..64 && y in 40..100) 0.80f else 0.01f
        }

        val cropBox = SubjectMaskMath.computePersonCropBox(fullConf, w, h)
        assertNotNull("Expected Pass-2 crop box for distant person", cropBox)
        // Must include generous headroom above y=40 for caps/hats
        assertTrue("Expected headroom above head (top < 25), got ${cropBox!!.topPx}", cropBox.topPx < 25)
        assertTrue("Expected crop right > 64", cropBox.rightPx > 64)

        // Simulate Pass-2 zoomed segmentation discovering the cap directly above head
        val cropW = 64
        val cropH = 96
        val cropConf = FloatArray(cropW * cropH) { idx ->
            val cx = idx % cropW
            val cy = idx / cropW
            if (cx in 18..46 && cy in 12..82) 0.96f else 0.0f
        }
        val merged = SubjectMaskMath.mergeZoomedCropConfidence(
            fullConfidence = fullConf,
            fullWidth = w,
            fullHeight = h,
            cropBox = cropBox,
            cropConfidence = cropConf,
            cropWidth = cropW,
            cropHeight = cropH,
        )
        // Center of newly detected cap region above y=40 is now solid foreground
        val capProbeY = (cropBox.topPx + cropBox.heightPx * 0.25f).toInt()
        assertTrue("Expected Pass-2 cap pixels merged > 0.90, got ${merged[capProbeY * w + 50]}", merged[capProbeY * w + 50] > 0.90f)
        // Outside crop box remains untouched
        assertEquals(0.01f, merged[2 * w + 2], 0.0001f)
    }
}
