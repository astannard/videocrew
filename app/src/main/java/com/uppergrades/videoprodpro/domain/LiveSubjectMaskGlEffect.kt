package com.uppergrades.videoprodpro.domain

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Thread-safe bounded cache bridging [LiveSubjectMaskGlEffect] (upstream Media3 GPU effect) and
 * [HookTitleBitmapOverlay] (downstream `OverlayEffect`) on the exact same `presentationTimeUs`.
 *
 * Eliminates the 150–350 ms MP4 edit-list / B-frame timestamp drift that occurs when pre-extracting
 * frames out-of-band with `MediaMetadataRetriever`.
 */
class LiveSubjectMaskHolder(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val entries = LinkedHashMap<Long, SubjectMaskFrame>(maxEntries + 2, 0.75f, false)

    @Volatile
    private var producedAny: Boolean = false

    @Synchronized
    fun put(presentationTimeUs: Long, mask: SubjectMaskFrame) {
        producedAny = true
        entries[presentationTimeUs] = mask
        while (entries.size > maxEntries) {
            val oldestKey = entries.entries.firstOrNull()?.key ?: break
            entries.remove(oldestKey)
        }
    }

    @Synchronized
    fun get(
        presentationTimeUs: Long,
        toleranceUs: Long = DEFAULT_TOLERANCE_US,
    ): SubjectMaskFrame? {
        entries[presentationTimeUs]?.let { return it }
        if (entries.isEmpty()) return null
        var bestFrame: SubjectMaskFrame? = null
        var bestDist = Long.MAX_VALUE
        for ((ts, frame) in entries) {
            val dist = abs(ts - presentationTimeUs)
            if (dist <= toleranceUs && dist < bestDist) {
                bestDist = dist
                bestFrame = frame
            }
        }
        if (bestFrame != null) return bestFrame
        // No frame within tolerance (e.g. one skipped segmentation): reuse the nearest recent mask
        // rather than drawing the title unmasked in front of the speaker for that frame.
        var fallback: SubjectMaskFrame? = null
        var fallbackDist = Long.MAX_VALUE
        for ((ts, frame) in entries) {
            val dist = abs(ts - presentationTimeUs)
            if (dist <= FALLBACK_TOLERANCE_US && dist < fallbackDist) {
                fallbackDist = dist
                fallback = frame
            }
        }
        return fallback
    }

    fun hasProducedMasks(): Boolean = producedAny

    @Synchronized
    fun clear() {
        entries.clear()
        producedAny = false
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 12
        const val DEFAULT_TOLERANCE_US = 20_000L
        const val FALLBACK_TOLERANCE_US = 100_000L
    }
}

/**
 * Zero-lag Media3 [GlEffect] that runs immediately before `OverlayEffect` during MP4 assembly.
 *
 * For every GPU video frame inside the active opening hook window:
 * 1. Downsamples the exact Media3 `inputTexture` into a reusable 8-bit FBO (`<= 480 px`) and runs
 *    Pass-1 ML Kit Selfie Segmentation.
 * 2. When a distant/full-body speaker is detected (`< 68%` of frame), renders a high-resolution
 *    zoomed person crop directly from the full-res GPU texture into a secondary FBO and runs
 *    Pass-2 ML Kit Selfie Segmentation (~3.5x sharper head/cap/arm/trouser resolution).
 * 3. Refines with [EmptyRoomBackgroundModel] (wind-tolerant per-pixel variance + decoupled
 *    Head/Cap & Body/Trousers BFS + RGB edge snapping) + moving-edge protection, publishes to
 *    [maskHolder] keyed by exact `presentationTimeUs`, and passes the untouched full-res video
 *    frame straight through.
 */
@UnstableApi
class LiveSubjectMaskGlEffect(
    private val startTimeMs: Long,
    private val durationMs: Long,
    private val maskHolder: LiveSubjectMaskHolder,
) : GlEffect {
    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean,
    ): GlShaderProgram = LiveSubjectMaskShaderProgram(
        useHdr = useHdr,
        startTimeMs = startTimeMs,
        durationMs = durationMs,
        maskHolder = maskHolder,
        matter = RobustVideoMatter.createOrNull(context),
    )
}

@UnstableApi
private class LiveSubjectMaskShaderProgram(
    private val useHdr: Boolean,
    private val startTimeMs: Long,
    private val durationMs: Long,
    private val maskHolder: LiveSubjectMaskHolder,
    /** Primary matte source (temporally coherent RVM); ML Kit pipeline below is the fallback. */
    private val matter: RobustVideoMatter?,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram = try {
        GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
            setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        }
    } catch (e: Exception) {
        throw VideoFrameProcessingException.from(e)
    }

    private val segmenter: Segmenter? = try {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(options)
    } catch (t: Throwable) {
        Log.w(TAG, "ML Kit SelfieSegmentation unavailable for live GPU masking", t)
        null
    }

    private val emptyRoomModel = EmptyRoomBackgroundModel()
    private val backgroundPlate = EmptyRoomBackgroundModel()
    private val fboBindingBuf = IntArray(1)
    private val viewportBuf = IntArray(4)
    private val fullCropUv = floatArrayOf(0f, 0f, 1f, 1f)
    private val personCropUv = FloatArray(4)

    private var inputWidth = 0
    private var inputHeight = 0

    // Previous frame's mask for temporal stabilisation
    private var prevMask: FloatArray? = null
    private var prevMaskW = 0
    private var prevMaskH = 0
    private var prevMaskTimeUs = Long.MIN_VALUE
    private var previousTiles: List<TiledSubjectMath.Tile>? = null
    private var processedFrameCount = 0

    // Pass-1 full-frame readback target
    private var maskWidth = 0
    private var maskHeight = 0
    private var maskTexId = GL_UNSET
    private var maskFboId = GL_UNSET
    private var readbackBuffer: ByteBuffer? = null
    private var readbackBitmap: Bitmap? = null
    private var emptyFramePixels: IntArray? = null

    // Robust Video Matting readback target + recurrent-state continuity
    private var rvmWidth = 0
    private var rvmHeight = 0
    private var rvmTexId = GL_UNSET
    private var rvmFboId = GL_UNSET
    private var rvmBuffer: ByteBuffer? = null
    private var rvmPrevTimeUs = Long.MIN_VALUE
    private var rvmFailures = 0
    private var rvmReadbackMs = 0L

    // Pass-2 zoomed person-crop readback target (allocated lazily only for full-body shots)
    private var cropWidth = 0
    private var cropHeight = 0
    private var cropTexId = GL_UNSET
    private var cropFboId = GL_UNSET
    private var cropReadbackBuffer: ByteBuffer? = null
    private var cropReadbackBitmap: Bitmap? = null

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth
        this.inputHeight = inputHeight
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val timeMs = presentationTimeUs / 1_000L
        val windowStartMs = (startTimeMs - 16L).coerceAtLeast(0L)
        val windowEndMs = startTimeMs + durationMs + 160L
        if (timeMs >= windowStartMs && windowEndMs > windowStartMs) {
            RenderWorkMeter.hookFraction =
                ((timeMs - windowStartMs).toFloat() / (windowEndMs - windowStartMs)).coerceIn(0f, 1f)
        }
        val activeSegmenter = segmenter
        val activeMatter = matter?.takeIf { rvmFailures < MAX_RVM_FAILURES }

        if ((activeSegmenter != null || activeMatter != null) &&
            inputWidth > 0 &&
            inputHeight > 0 &&
            timeMs in windowStartMs..windowEndMs
        ) {
            GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, fboBindingBuf, 0)
            GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, viewportBuf, 0)
            val prevFbo = fboBindingBuf[0]
            try {
                val matted = activeMatter != null &&
                    extractMatteWithRvm(inputTexId, presentationTimeUs, timeMs, activeMatter)
                if (!matted && activeSegmenter != null) {
                    extractMaskFromGpuTexture(
                        inputTexId = inputTexId,
                        presentationTimeUs = presentationTimeUs,
                        timeMs = timeMs,
                        activeSegmenter = activeSegmenter,
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Live GPU subject mask failed at ${timeMs}ms; skipping frame", t)
            } finally {
                // Always restore Media3's output FBO and viewport before pass-through draw
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo)
                GLES20.glViewport(viewportBuf[0], viewportBuf[1], viewportBuf[2], viewportBuf[3])
            }
        }

        // Untouched full-resolution pass-through into Media3's output texture
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uFlipY", 0f)
            glProgram.setFloatUniform("uEncodeSrgb", 0f)
            glProgram.setFloatsUniform("uCropUv", fullCropUv)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException.from(e, presentationTimeUs)
        }
    }

    /**
     * Robust Video Matting path: one recurrent inference per frame on a ≤960 px upright readback.
     * Returns false (caller falls back to ML Kit) if the model fails on this frame.
     */
    private fun extractMatteWithRvm(
        inputTexId: Int,
        presentationTimeUs: Long,
        timeMs: Long,
        activeMatter: RobustVideoMatter,
    ): Boolean {
        val (w, h) = computeMaskDimensions(
            inputWidth,
            inputHeight,
            RobustVideoMatter.INPUT_MAX_DIMENSION_PX,
        )
        val tRead0 = SystemClock.elapsedRealtime()
        ensureRvmTarget(w, h)
        val buffer = rvmBuffer ?: return false
        renderTexToBuffer(inputTexId, rvmFboId, rvmWidth, rvmHeight, fullCropUv, buffer)
        rvmReadbackMs += SystemClock.elapsedRealtime() - tRead0

        // Recurrent memory is only valid across consecutive frames (seek / intro boundary → reset)
        val contiguous = rvmPrevTimeUs != Long.MIN_VALUE &&
            presentationTimeUs > rvmPrevTimeUs &&
            presentationTimeUs - rvmPrevTimeUs <= MAX_STABILIZE_GAP_US
        if (!contiguous) activeMatter.reset()
        buffer.rewind()
        val alpha = activeMatter.process(buffer, rvmWidth, rvmHeight)
        if (alpha == null) {
            rvmFailures++
            rvmPrevTimeUs = Long.MIN_VALUE
            return false
        }
        rvmPrevTimeUs = presentationTimeUs
        val bytes = ByteArray(alpha.size)
        for (i in alpha.indices) {
            val v = (alpha[i] * 255f + 0.5f).toInt()
            bytes[i] = (if (v < 0) 0 else if (v > 255) 255 else v).toByte()
        }
        maskHolder.put(
            presentationTimeUs = presentationTimeUs,
            mask = SubjectMaskFrame(width = rvmWidth, height = rvmHeight, alphaBytes = bytes),
        )
        processedFrameCount++
        if (processedFrameCount == 1 || processedFrameCount % 30 == 0) {
            Log.d(TAG, "RVM matte t=${timeMs}ms ${rvmWidth}x$rvmHeight readback avg=${rvmReadbackMs / processedFrameCount.coerceAtLeast(1)}ms")
        }
        return true
    }

    private fun renderTexToBuffer(
        inputTexId: Int,
        fboId: Int,
        width: Int,
        height: Int,
        cropUv: FloatArray,
        buffer: ByteBuffer,
    ) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatUniform("uFlipY", 1f)
        glProgram.setFloatUniform("uEncodeSrgb", if (useHdr) 1f else 0f)
        glProgram.setFloatsUniform("uCropUv", cropUv)
        glProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        buffer.rewind()
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GlUtil.checkGlError()
        buffer.rewind()
    }

    private fun ensureRvmTarget(targetW: Int, targetH: Int) {
        if (rvmFboId != GL_UNSET && rvmWidth == targetW && rvmHeight == targetH) return
        releaseRvmTarget()
        rvmTexId = GlUtil.createTexture(targetW, targetH, /* useHighPrecisionColorComponents = */ false)
        rvmFboId = GlUtil.createFboForTexture(rvmTexId)
        rvmWidth = targetW
        rvmHeight = targetH
        rvmBuffer = ByteBuffer.allocateDirect(targetW * targetH * 4).order(ByteOrder.nativeOrder())
    }

    private fun releaseRvmTarget() {
        if (rvmFboId != GL_UNSET) {
            runCatching { GlUtil.deleteFbo(rvmFboId) }
            rvmFboId = GL_UNSET
        }
        if (rvmTexId != GL_UNSET) {
            runCatching { GlUtil.deleteTexture(rvmTexId) }
            rvmTexId = GL_UNSET
        }
        rvmBuffer = null
        rvmWidth = 0
        rvmHeight = 0
    }

    private fun extractMaskFromGpuTexture(
        inputTexId: Int,
        presentationTimeUs: Long,
        timeMs: Long,
        activeSegmenter: Segmenter,
    ) {
        val (targetW, targetH) = computeMaskDimensions(
            inputWidth,
            inputHeight,
            SubjectMaskExtractor.MAX_MASK_DIMENSION_PX,
        )
        ensureReadbackTarget(targetW, targetH)
        val buffer = readbackBuffer ?: return
        val bitmap = readbackBitmap ?: return

        // Pass 1: Render full upright frame into reusable 8-bit RGBA FBO
        renderTexToReadbackBitmap(
            inputTexId = inputTexId,
            fboId = maskFboId,
            width = maskWidth,
            height = maskHeight,
            cropUv = fullCropUv,
            buffer = buffer,
            bitmap = bitmap,
        )

        val segMask = Tasks.await(activeSegmenter.process(InputImage.fromBitmap(bitmap, 0)))
        val segW = segMask.width
        val segH = segMask.height
        val expectedPixels = segW * segH
        val segBuf = segMask.buffer
        segBuf.order(ByteOrder.nativeOrder())
        segBuf.rewind()
        val floatBuf = segBuf.asFloatBuffer()
        if (expectedPixels <= 0 || floatBuf.remaining() < expectedPixels) return

        val rawConfidence = FloatArray(expectedPixels)
        floatBuf.get(rawConfidence)
        val empty = SubjectMaskMath.isEmptyRoom(rawConfidence)

        // Only accumulate empty-room background frames from Shot 1 (never from an intro clip)
        if (empty &&
            timeMs >= startTimeMs &&
            !bitmap.isRecycled &&
            bitmap.width == segW &&
            bitmap.height == segH
        ) {
            val pxBuf = emptyFramePixels?.takeIf { it.size == expectedPixels }
                ?: IntArray(expectedPixels).also { emptyFramePixels = it }
            bitmap.getPixels(pxBuf, 0, segW, 0, 0, segW, segH)
            emptyRoomModel.addEmptyFrame(pxBuf, segW, segH)
        }

        val activePlate = if (!empty) emptyRoomModel.readyMeanRgb(segW, segH) else null
        val activeMaxDev = if (!empty) emptyRoomModel.readyMaxDev(segW, segH) else null
        val refined = SubjectMaskExtractor.refineSegmentedConfidence(
            rawConfidence = rawConfidence,
            sourceFrame = bitmap,
            maskW = segW,
            maskH = segH,
            emptyRoomPlateRgb = activePlate,
            emptyRoomMaxDev = activeMaxDev,
        )

        // Pass 2: re-segment square tiles around the speaker, cut straight from the full-res GPU
        // texture, so ML Kit sees them at its native 256x256 without squashing a 9:16 frame. The
        // blended result is a 2x-resolution mask whose edge hugs the silhouette (no background halo)
        // and keeps fast hands/forearms that the coarse pass blurs away.
        var tileCount = 0
        // Only plan tiles around person-shaped regions, so a hallucinated hedge/leaf blob in an
        // empty room is never zoomed into and sharpened into a flickering hole in the title.
        val keep = SubjectMaskMath.personShapeKeepMask(rawConfidence, segW, segH)
        val personRaw = FloatArray(rawConfidence.size) { rawConfidence[it] * keep[it] }
        val frameRgb = IntArray(segW * segH)
        val haveFrameRgb = !bitmap.isRecycled && bitmap.width == segW && bitmap.height == segH
        if (haveFrameRgb) bitmap.getPixels(frameRgb, 0, segW, 0, 0, segW, segH)
        // Learn the empty background from frames with no person-shaped blob (the stricter ML Kit
        // "empty room" test never fires when the model also hallucinates on a hedge)
        if (haveFrameRgb && timeMs >= startTimeMs && keep.all { it == 0f }) {
            backgroundPlate.addEmptyFrame(frameRgb, segW, segH)
        }
        val tiles = if (!empty) {
            TiledSubjectMath.planTiles(personRaw, segW, segH, inputWidth, inputHeight, previousTiles)
        } else {
            emptyList()
        }
        previousTiles = tiles.takeIf { it.isNotEmpty() }
        val finalMask = if (tiles.isNotEmpty()) {
            val size = TiledSubjectMath.TILE_INPUT_PX
            ensureCropTarget(size, size)
            val cBuf = cropReadbackBuffer
            val cBmp = cropReadbackBitmap
            val tileMasks = tiles.map { tile ->
                if (cBuf == null || cBmp == null) return@map null
                personCropUv[0] = tile.left.toFloat() / inputWidth
                personCropUv[1] = tile.top.toFloat() / inputHeight
                personCropUv[2] = tile.side.toFloat() / inputWidth
                personCropUv[3] = tile.side.toFloat() / inputHeight
                renderTexToReadbackBitmap(
                    inputTexId = inputTexId,
                    fboId = cropFboId,
                    width = cropWidth,
                    height = cropHeight,
                    cropUv = personCropUv,
                    buffer = cBuf,
                    bitmap = cBmp,
                )
                val tileSeg = Tasks.await(activeSegmenter.process(InputImage.fromBitmap(cBmp, 0)))
                if (tileSeg.width != size || tileSeg.height != size) return@map null
                val tBuf = tileSeg.buffer
                tBuf.order(ByteOrder.nativeOrder())
                tBuf.rewind()
                val tFloat = tBuf.asFloatBuffer()
                if (tFloat.remaining() < size * size) return@map null
                tileCount++
                FloatArray(size * size).also { tFloat.get(it) }
            }
            if (tileCount > 0) {
                val blended = TiledSubjectMath.composite(
                    tiles = tiles,
                    tileMasks = tileMasks,
                    tileMaskSize = size,
                    rawCoarse = personRaw,
                    refinedCoarse = refined,
                    coarseW = segW,
                    coarseH = segH,
                    frameW = inputWidth,
                    frameH = inputHeight,
                )
                // Veto confident hallucinations on unchanged background (sky/ivy by a shoulder)
                val plate = backgroundPlate.readyMeanRgb(segW, segH)
                if (plate != null && haveFrameRgb) {
                    SubjectMaskMath.suppressEmptyBackgroundMatches(
                        mask = blended,
                        maskW = segW * TiledSubjectMath.OUTPUT_SCALE,
                        maskH = segH * TiledSubjectMath.OUTPUT_SCALE,
                        frameRgb = frameRgb,
                        plateRgb = plate,
                        plateMaxDev = backgroundPlate.readyMaxDev(segW, segH),
                        rawCoarse = personRaw,
                        rgbW = segW,
                        rgbH = segH,
                    )
                } else {
                    blended
                }
            } else {
                null
            }
        } else {
            null
        }

        val outW = if (finalMask != null) segW * TiledSubjectMath.OUTPUT_SCALE else segW
        val outH = if (finalMask != null) segH * TiledSubjectMath.OUTPUT_SCALE else segH
        val unstable = finalMask ?: refined

        // Damp edge shimmer: per-frame segmentation wobbles by a few pixels; take growth instantly
        // (title never drawn over the speaker) and ease shrinkage over a couple of frames.
        val contiguous = prevMaskTimeUs != Long.MIN_VALUE &&
            presentationTimeUs > prevMaskTimeUs &&
            presentationTimeUs - prevMaskTimeUs <= MAX_STABILIZE_GAP_US &&
            prevMaskW == outW && prevMaskH == outH
        val stable = SubjectMaskMath.stabilizeMaskTemporally(
            previous = if (contiguous) prevMask else null,
            current = unstable,
            width = outW,
            height = outH,
        )
        prevMask = stable
        prevMaskW = outW
        prevMaskH = outH
        prevMaskTimeUs = presentationTimeUs

        maskHolder.put(
            presentationTimeUs = presentationTimeUs,
            mask = SubjectMaskFrame(
                width = outW,
                height = outH,
                alphaBytes = SubjectMaskMath.quantizeFeatheredMask(stable),
            ),
        )
        processedFrameCount++
        if (processedFrameCount == 1 || processedFrameCount % 30 == 0) {
            Log.d(
                TAG,
                "GPU mask t=${timeMs}ms ${segW}x$segH empty=$empty bgSamples=${emptyRoomModel.sampleCount} tiles=$tileCount",
            )
        }
    }

    private fun renderTexToReadbackBitmap(
        inputTexId: Int,
        fboId: Int,
        width: Int,
        height: Int,
        cropUv: FloatArray,
        buffer: ByteBuffer,
        bitmap: Bitmap,
    ) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatUniform("uFlipY", 1f)
        glProgram.setFloatUniform("uEncodeSrgb", if (useHdr) 1f else 0f)
        glProgram.setFloatsUniform("uCropUv", cropUv)
        glProgram.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        buffer.rewind()
        GLES20.glReadPixels(
            0,
            0,
            width,
            height,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            buffer,
        )
        GlUtil.checkGlError()

        buffer.rewind()
        bitmap.copyPixelsFromBuffer(buffer)
    }

    private fun ensureReadbackTarget(targetW: Int, targetH: Int) {
        if (maskFboId != GL_UNSET &&
            maskTexId != GL_UNSET &&
            maskWidth == targetW &&
            maskHeight == targetH &&
            readbackBitmap?.isRecycled == false
        ) {
            return
        }
        releaseReadbackTarget()
        maskTexId = GlUtil.createTexture(
            targetW,
            targetH,
            /* useHighPrecisionColorComponents = */ false,
        )
        maskFboId = GlUtil.createFboForTexture(maskTexId)
        maskWidth = targetW
        maskHeight = targetH
        readbackBuffer = ByteBuffer.allocateDirect(targetW * targetH * 4).order(ByteOrder.nativeOrder())
        readbackBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    }

    private fun ensureCropTarget(targetW: Int, targetH: Int) {
        if (cropFboId != GL_UNSET &&
            cropTexId != GL_UNSET &&
            cropWidth == targetW &&
            cropHeight == targetH &&
            cropReadbackBitmap?.isRecycled == false
        ) {
            return
        }
        releaseCropTarget()
        cropTexId = GlUtil.createTexture(
            targetW,
            targetH,
            /* useHighPrecisionColorComponents = */ false,
        )
        cropFboId = GlUtil.createFboForTexture(cropTexId)
        cropWidth = targetW
        cropHeight = targetH
        cropReadbackBuffer = ByteBuffer.allocateDirect(targetW * targetH * 4).order(ByteOrder.nativeOrder())
        cropReadbackBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    }

    private fun releaseReadbackTarget() {
        if (maskFboId != GL_UNSET) {
            runCatching { GlUtil.deleteFbo(maskFboId) }
            maskFboId = GL_UNSET
        }
        if (maskTexId != GL_UNSET) {
            runCatching { GlUtil.deleteTexture(maskTexId) }
            maskTexId = GL_UNSET
        }
        readbackBitmap?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        readbackBitmap = null
        readbackBuffer = null
        emptyFramePixels = null
        maskWidth = 0
        maskHeight = 0
    }

    private fun releaseCropTarget() {
        if (cropFboId != GL_UNSET) {
            runCatching { GlUtil.deleteFbo(cropFboId) }
            cropFboId = GL_UNSET
        }
        if (cropTexId != GL_UNSET) {
            runCatching { GlUtil.deleteTexture(cropTexId) }
            cropTexId = GL_UNSET
        }
        cropReadbackBitmap?.let { bmp -> if (!bmp.isRecycled) bmp.recycle() }
        cropReadbackBitmap = null
        cropReadbackBuffer = null
        cropWidth = 0
        cropHeight = 0
    }

    override fun release() {
        super.release()
        releaseReadbackTarget()
        releaseCropTarget()
        releaseRvmTarget()
        runCatching { glProgram.delete() }
        runCatching { segmenter?.close() }
        runCatching { matter?.close() }
    }

    companion object {
        private const val TAG = "LiveSubjectMaskEffect"
        private const val GL_UNSET = -1
        /** Frames further apart than this (seek / intro clip boundary) restart stabilisation. */
        private const val MAX_STABILIZE_GAP_US = 100_000L
        /** After this many failed RVM frames, use ML Kit for the rest of the export. */
        private const val MAX_RVM_FAILURES = 3

        private fun computeMaskDimensions(videoW: Int, videoH: Int, maxDim: Int): Pair<Int, Int> {
            val longest = max(videoW, videoH).coerceAtLeast(1)
            if (longest <= maxDim) {
                return (videoW and 1.inv()).coerceAtLeast(32) to (videoH and 1.inv()).coerceAtLeast(32)
            }
            val scale = maxDim.toFloat() / longest.toFloat()
            val w = ((videoW * scale).roundToInt() and 1.inv()).coerceAtLeast(32)
            val h = ((videoH * scale).roundToInt() and 1.inv()).coerceAtLeast(32)
            return w to h
        }

        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            uniform float uFlipY;
            uniform vec4 uCropUv;
            varying vec2 vTexSamplingCoord;
            void main() {
              gl_Position = aFramePosition;
              vec2 fullUv = aFramePosition.xy * 0.5 + 0.5;
              vec2 cropTopDown = vec2(
                uCropUv.x + fullUv.x * uCropUv.z,
                uCropUv.y + fullUv.y * uCropUv.w
              );
              vec2 flippedUv = vec2(cropTopDown.x, 1.0 - cropTopDown.y);
              vTexSamplingCoord = mix(fullUv, flippedUv, uFlipY);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uEncodeSrgb;
            varying vec2 vTexSamplingCoord;
            void main() {
              vec4 c = texture2D(uTexSampler, vTexSamplingCoord);
              vec3 rgb = mix(c.rgb, pow(clamp(c.rgb, 0.0, 1.0), vec3(1.0 / 2.2)), uEncodeSrgb);
              gl_FragColor = vec4(rgb, c.a);
            }
        """
    }
}
