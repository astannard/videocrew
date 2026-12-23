package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TiledSubjectMathTest {
    private val cw = 270
    private val ch = 480
    private val fw = 1080
    private val fh = 1920

    private fun personBox(x0: Int, y0: Int, x1: Int, y1: Int) = FloatArray(cw * ch).also { c ->
        for (y in y0 until y1) for (x in x0 until x1) c[y * cw + x] = 0.95f
    }

    @Test
    fun noTilesForEmptyRoom() {
        assertTrue(TiledSubjectMath.planTiles(FloatArray(cw * ch), cw, ch, fw, fh).isEmpty())
    }

    @Test
    fun tilesAreSquareInsideFrameAndCoverPerson() {
        val coarse = personBox(100, 80, 160, 470)
        val tiles = TiledSubjectMath.planTiles(coarse, cw, ch, fw, fh)
        assertTrue(tiles.size in 2..TiledSubjectMath.MAX_TILES)
        for (t in tiles) {
            assertTrue(t.left >= 0 && t.top >= 0 && t.left + t.side <= fw && t.top + t.side <= fh)
            assertTrue("tile must span person width", t.left <= 100 * 4 && t.left + t.side >= 160 * 4)
        }
        assertTrue(tiles.first().top <= 80 * 4)
        assertTrue(tiles.last().top + tiles.last().side >= 470 * 4 - 8)
    }

    @Test
    fun compositeIsTwiceResolutionAndGatesFarDetections() {
        val coarse = personBox(100, 80, 160, 470)
        val tiles = TiledSubjectMath.planTiles(coarse, cw, ch, fw, fh)
        val size = TiledSubjectMath.TILE_INPUT_PX
        // Tiles claim "person" everywhere, including background far from the coarse person
        val masks = tiles.map { FloatArray(size * size) { 1f } }
        val out = TiledSubjectMath.composite(tiles, masks, size, coarse, coarse, cw, ch, fw, fh)
        val ow = cw * TiledSubjectMath.OUTPUT_SCALE
        assertEquals(ow * ch * TiledSubjectMath.OUTPUT_SCALE, out.size)
        // Centre of the person stays solid
        assertEquals(1f, out[(270 * 2) * ow + 130 * 2], 0.01f)
        // Far left of the frame (inside no tile / outside gate) stays clear
        assertEquals(0f, out[(270 * 2) * ow + 10], 0.0001f)
    }

    @Test
    fun personShapeGateDropsWideFloatingBlobButKeepsUprightAndEdgePeople() {
        // Hedge-like hallucination: wide, squat, floating mid-frame
        val hedge = personBox(90, 200, 220, 320)
        assertTrue(SubjectMaskMath.personShapeKeepMask(hedge, cw, ch).all { it == 0f })

        // Upright standing speaker is kept
        val standing = personBox(100, 80, 170, 470)
        assertEquals(1f, SubjectMaskMath.personShapeKeepMask(standing, cw, ch)[300 * cw + 130], 0f)

        // Close-up cut off by the bottom edge is kept even though it is wider than tall
        val closeUp = personBox(20, 300, 250, 480)
        assertEquals(1f, SubjectMaskMath.personShapeKeepMask(closeUp, cw, ch)[400 * cw + 130], 0f)

        // Half-out walk-off at the right edge is kept
        val exiting = personBox(250, 150, 270, 280)
        assertEquals(1f, SubjectMaskMath.personShapeKeepMask(exiting, cw, ch)[200 * cw + 260], 0f)

        // Hedge next to a standing speaker: only the speaker survives
        val both = personBox(100, 80, 140, 470).also { c -> for (y in 200 until 260) for (x in 180 until 260) c[y * cw + x] = 0.95f }
        val keep = SubjectMaskMath.personShapeKeepMask(both, cw, ch)
        assertEquals(1f, keep[300 * cw + 120], 0f)
        assertEquals(0f, keep[230 * cw + 240], 0f)
    }

    @Test
    fun temporalStabiliserEasesOnlyAtTheEdgeAndNeverTrails() {
        val w = 20
        val h = 1
        // Previous: person covered x=0..9. Current: person now covers x=0..5 (moved left).
        val prev = FloatArray(w) { if (it < 10) 1f else 0f }
        val cur = FloatArray(w) { if (it < 6) 1f else 0f }
        val out = SubjectMaskMath.stabilizeMaskTemporally(prev, cur, w, h, releaseWeight = 0.35f, bandRadius = 2)
        assertEquals(1f, out[3], 0f) // still person
        assertEquals(0.65f, out[7], 0.0001f) // within 2 px of the new edge: eased
        assertEquals(0f, out[9], 0f) // far behind the speaker: cleared instantly, no trail
        // Growth is instant
        val grown = SubjectMaskMath.stabilizeMaskTemporally(cur, prev, w, h)
        assertEquals(1f, grown[8], 0f)
        // No history -> pass-through
        assertTrue(SubjectMaskMath.stabilizeMaskTemporally(null, cur, w, h) === cur)
    }

    @Test
    fun backgroundVetoRemovesConfidentHazeOnUnchangedBackgroundButKeepsTheSpeaker() {
        val w = 60
        val h = 40
        val n = w * h
        val wall = 0xFF406030.toInt()
        val jacket = 0xFF2040C0.toInt()
        val plate = IntArray(n) { wall }
        // Frame: speaker (jacket colour) in columns 10..24; everything else unchanged background
        val frame = IntArray(n) { i -> if (i % w in 10..24) jacket else wall }
        val raw = FloatArray(n) { i -> if (i % w in 10..24) 1f else 0f }
        // Model is (wrongly) fully confident about the background to the right too (cols 25..40)
        val mask = FloatArray(n) { i -> if (i % w in 10..40) 1f else 0f }
        val out = SubjectMaskMath.suppressEmptyBackgroundMatches(mask, w, h, frame, plate, null, raw, w, h)
        assertEquals(1f, out[20 * w + 17], 0.001f) // speaker kept
        assertEquals(1f, out[20 * w + 26], 0.001f) // just outside the speaker: inside keep band
        assertEquals(0f, out[20 * w + 35], 0.001f) // hallucinated haze on unchanged wall removed
    }
}
