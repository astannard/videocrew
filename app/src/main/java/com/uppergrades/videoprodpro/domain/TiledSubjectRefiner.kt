package com.uppergrades.videoprodpro.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Second-pass, zoomed-in person segmentation for behind-person titles.
 *
 * ML Kit's selfie segmenter works at 256×256 internally. Fed a whole 9:16 frame, the speaker is
 * squashed to ~100 model pixels wide, so the mask edge is a 10–40 px soft band on the final video
 * (a visible halo of background between the person and the title) and fast hands get lost.
 *
 * This pass takes the coarse full-frame mask, finds the person's bounding box, cuts **square**
 * tiles around them from the full-resolution frame (no aspect squash), re-segments each tile at
 * the model's native size, and blends the tiles into a mask at [OUTPUT_SCALE]× the coarse
 * resolution. Tile results are only trusted close to where the coarse pass already found the
 * person, so background objects (tree trunks) a tile happens to like cannot appear from nowhere.
 */
object TiledSubjectMath {
    const val OUTPUT_SCALE = 2
    const val TILE_INPUT_PX = 256
    const val MAX_TILES = 5
    private const val PERSON_THRESHOLD = 0.5f
    private const val MIN_PERSON_FRACTION = 0.002f
    private const val PAD_FRACTION = 0.12f
    private const val TILE_STEP_FRACTION = 0.75f
    private const val SNAP_PX = 24

    private fun snap(v: Float): Int = (v / SNAP_PX).roundToInt() * SNAP_PX
    /** Coarse-pixel radius around the coarse person mask inside which tile results are trusted. */
    const val GATE_RADIUS_COARSE_PX = 4
    /** Coarse-pixel erosion of the refined coarse mask kept where tiles are unsure (interior rescues). */
    const val INTERIOR_ERODE_COARSE_PX = 6

    /** A square tile in full-frame pixel coordinates. */
    data class Tile(val left: Int, val top: Int, val side: Int)

    /**
     * Plans square tiles covering the person found in [coarse] (`coarseW`×`coarseH` confidences)
     * for a frame of `frameW`×`frameH` pixels. Returns an empty list when nobody is in frame.
     */
    fun planTiles(
        coarse: FloatArray,
        coarseW: Int,
        coarseH: Int,
        frameW: Int,
        frameH: Int,
        previous: List<Tile>? = null,
    ): List<Tile> {
        if (coarseW <= 0 || coarseH <= 0 || frameW <= 0 || frameH <= 0) return emptyList()
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = -1
        var maxY = -1
        var count = 0
        for (y in 0 until coarseH) {
            val row = y * coarseW
            for (x in 0 until coarseW) {
                if (coarse[row + x] > PERSON_THRESHOLD) {
                    count++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (count < (coarseW * coarseH * MIN_PERSON_FRACTION).coerceAtLeast(8f)) return emptyList()

        val sx = frameW.toFloat() / coarseW
        val sy = frameH.toFloat() / coarseH
        val bx0 = minX * sx
        val bx1 = (maxX + 1) * sx
        val by0 = minY * sy
        val by1 = (maxY + 1) * sy
        val bw = bx1 - bx0
        val pad = max(16f, bw * PAD_FRACTION)

        // Hysteresis: keep last frame's tiles while they still cover the speaker with margin and
        // are not badly oversized, so the crops ML Kit sees stay identical frame-to-frame.
        if (!previous.isNullOrEmpty()) {
            val pLeft = previous.minOf { it.left }
            val pRight = previous.maxOf { it.left + it.side }
            val pTop = previous.minOf { it.top }
            val pBottom = previous.maxOf { it.top + it.side }
            val pSide = previous.first().side
            val margin = pad * 0.4f
            val covers = bx0 - margin >= pLeft && bx1 + margin <= pRight &&
                (by0 - margin >= pTop || pTop == 0) && (by1 + margin <= pBottom || pBottom >= frameH)
            val notOversized = pSide <= (bw + 2f * pad) * 1.35f
            if (covers && notOversized) return previous
        }
        val maxSide = min(frameW, frameH)
        var side = min(maxSide.toFloat(), max(bw + 2f * pad, frameW * 0.18f))

        val y0 = (by0 - pad).coerceAtLeast(0f)
        val y1 = (by1 + pad).coerceAtMost(frameH.toFloat())
        fun tilesFor(s: Float): Int {
            val span = y1 - y0
            return if (span <= s) 1 else (ceil((span - s) / (s * TILE_STEP_FRACTION)).toInt() + 1)
        }
        while (tilesFor(side) > MAX_TILES && side < maxSide) {
            side = min(maxSide.toFloat(), side * 1.25f)
        }
        // Snap tile geometry to a coarse grid so crops stay put while the speaker is still:
        // re-cropping a few pixels differently every frame makes ML Kit's edge shimmer.
        val sidePx = (ceil(side / SNAP_PX).toInt() * SNAP_PX).coerceIn(1, maxSide)
        val n = tilesFor(sidePx.toFloat()).coerceAtMost(MAX_TILES)
        val cx = (bx0 + bx1) / 2f
        val left = snap(cx - sidePx / 2f).coerceIn(0, frameW - sidePx)
        val lastTop = max(y0, y1 - sidePx)
        return List(n) { i ->
            val t = if (n == 1) y0 else y0 + (lastTop - y0) * i / (n - 1)
            Tile(left, snap(t).coerceIn(0, frameH - sidePx), sidePx)
        }
    }

    /**
     * Blends per-tile confidences ([tileMasks], each `tileMaskSize`² aligned to [tiles]) into a
     * mask of `(coarseW*OUTPUT_SCALE)`×`(coarseH*OUTPUT_SCALE)`, gated by the coarse mask and
     * unioned with the eroded [refinedCoarse] interior.
     */
    fun composite(
        tiles: List<Tile>,
        tileMasks: List<FloatArray?>,
        tileMaskSize: Int,
        rawCoarse: FloatArray,
        refinedCoarse: FloatArray,
        coarseW: Int,
        coarseH: Int,
        frameW: Int,
        frameH: Int,
    ): FloatArray {
        val outW = coarseW * OUTPUT_SCALE
        val outH = coarseH * OUTPUT_SCALE
        val acc = FloatArray(outW * outH)
        val wt = FloatArray(outW * outH)
        val fxScale = frameW.toFloat() / outW
        val fyScale = frameH.toFloat() / outH
        val tm = tileMaskSize
        for ((ti, tile) in tiles.withIndex()) {
            val m = tileMasks.getOrNull(ti) ?: continue
            if (m.size < tm * tm) continue
            val ox0 = (tile.left / fxScale).toInt().coerceIn(0, outW - 1)
            val ox1 = ((tile.left + tile.side) / fxScale).toInt().coerceIn(0, outW - 1)
            val oy0 = (tile.top / fyScale).toInt().coerceIn(0, outH - 1)
            val oy1 = ((tile.top + tile.side) / fyScale).toInt().coerceIn(0, outH - 1)
            for (oy in oy0..oy1) {
                val v = ((oy + 0.5f) * fyScale - tile.top) / tile.side
                if (v < 0f || v > 1f) continue
                // Triangular weight so overlapping tiles cross-fade instead of seaming
                val w = min(v, 1f - v) + 0.02f
                val fy = (v * tm - 0.5f).coerceIn(0f, (tm - 1).toFloat())
                val y0 = fy.toInt()
                val y1 = min(y0 + 1, tm - 1)
                val ty = fy - y0
                val row = oy * outW
                for (ox in ox0..ox1) {
                    val u = ((ox + 0.5f) * fxScale - tile.left) / tile.side
                    if (u < 0f || u > 1f) continue
                    val fx = (u * tm - 0.5f).coerceIn(0f, (tm - 1).toFloat())
                    val x0 = fx.toInt()
                    val x1 = min(x0 + 1, tm - 1)
                    val tx = fx - x0
                    val top = m[y0 * tm + x0] + (m[y0 * tm + x1] - m[y0 * tm + x0]) * tx
                    val bot = m[y1 * tm + x0] + (m[y1 * tm + x1] - m[y1 * tm + x0]) * tx
                    acc[row + ox] += (top + (bot - top) * ty) * w
                    wt[row + ox] += w
                }
            }
        }

        val gate = SubjectMaskMath.separableExtreme(rawCoarse, coarseW, coarseH, GATE_RADIUS_COARSE_PX, takeMax = true)
        val interior = SubjectMaskMath.separableExtreme(refinedCoarse, coarseW, coarseH, INTERIOR_ERODE_COARSE_PX, takeMax = false)
        val out = FloatArray(outW * outH)
        for (oy in 0 until outH) {
            val cy = ((oy + 0.5f) / OUTPUT_SCALE - 0.5f).coerceIn(0f, (coarseH - 1).toFloat())
            val cy0 = cy.toInt()
            val cy1 = min(cy0 + 1, coarseH - 1)
            val ty = cy - cy0
            for (ox in 0 until outW) {
                val cx = ((ox + 0.5f) / OUTPUT_SCALE - 0.5f).coerceIn(0f, (coarseW - 1).toFloat())
                val cx0 = cx.toInt()
                val cx1 = min(cx0 + 1, coarseW - 1)
                val tx = cx - cx0
                fun bl(a: FloatArray): Float {
                    val t = a[cy0 * coarseW + cx0] + (a[cy0 * coarseW + cx1] - a[cy0 * coarseW + cx0]) * tx
                    val b = a[cy1 * coarseW + cx0] + (a[cy1 * coarseW + cx1] - a[cy1 * coarseW + cx0]) * tx
                    return t + (b - t) * ty
                }
                val i = oy * outW + ox
                val tiled = if (wt[i] > 0f) acc[i] / wt[i] else 0f
                val gated = if (bl(gate) > 0.2f) tiled else 0f
                // The eroded coarse interior may only fill gaps where the zoomed tiles are at least
                // unsure. Where a tile is confident it is background, the tile wins: the coarse
                // pass bulges 60-100 px past a moving shoulder, which would punch a hole in the title.
                val tileTrust = if (wt[i] > 0f) SubjectMaskMath.smoothstep(0.04f, 0.25f, tiled) else 1f
                out[i] = max(gated, bl(interior) * tileTrust).coerceIn(0f, 1f)
            }
        }
        return out
    }
}
