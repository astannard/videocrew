package com.uppergrades.videoprodpro.domain

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import java.nio.ByteBuffer
import java.nio.FloatBuffer

/**
 * Robust Video Matting (MobileNetV3, ONNX) for the export's behind-person title mask.
 *
 * Unlike ML Kit's per-image selfie model, RVM is recurrent: it carries four hidden states from
 * frame to frame, so the matte is temporally coherent (far less edge flicker) and produces a true
 * soft alpha that hugs hair/shoulders against busy foliage and sky instead of a 5-8 px uncertain
 * fringe. Frames MUST be fed in presentation order; call [reset] after any seek or gap.
 *
 * Not thread-safe: use from the single GL thread that owns the export effect.
 */
class RobustVideoMatter private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) : AutoCloseable {

    private var r1: OnnxTensor? = null
    private var r2: OnnxTensor? = null
    private var r3: OnnxTensor? = null
    private var r4: OnnxTensor? = null
    private var srcFloats: FloatBuffer? = null
    private var srcW = 0
    private var srcH = 0

    /** Forget the recurrent memory (next frame is treated as the start of a new clip). */
    fun reset() {
        listOf(r1, r2, r3, r4).forEach { runCatching { it?.close() } }
        r1 = null; r2 = null; r3 = null; r4 = null
    }

    /**
     * Runs one frame. [rgba] holds `width * height` tightly-packed RGBA8888 pixels, top row first
     * (as read back by glReadPixels into an upright-flipped FBO). Returns the alpha matte
     * (`width * height`, 0 = background, 1 = person), or null on failure.
     */
    fun process(rgba: ByteBuffer, width: Int, height: Int): FloatArray? {
        val n = width * height
        if (n <= 0 || rgba.capacity() < n * 4) return null
        val src = srcFloats?.takeIf { srcW == width && srcH == height }
            ?: FloatBuffer.allocate(3 * n).also {
                srcFloats = it; srcW = width; srcH = height
                reset() // resolution changed: old states no longer match
            }
        src.clear()
        val inv = 1f / 255f
        // Planar CHW: R plane, G plane, B plane
        for (c in 0 until 3) {
            for (i in 0 until n) {
                src.put((rgba.get(i * 4 + c).toInt() and 0xFF) * inv)
            }
        }
        src.rewind()

        val inputs = HashMap<String, OnnxTensor>(6)
        val created = ArrayList<OnnxTensor>(6)
        return try {
            val srcT = OnnxTensor.createTensor(env, src, longArrayOf(1, 3, height.toLong(), width.toLong()))
            created += srcT
            inputs["src"] = srcT
            fun stateOrZero(t: OnnxTensor?): OnnxTensor = t ?: OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(floatArrayOf(0f)),
                longArrayOf(1, 1, 1, 1),
            ).also { created += it }
            inputs["r1i"] = stateOrZero(r1)
            inputs["r2i"] = stateOrZero(r2)
            inputs["r3i"] = stateOrZero(r3)
            inputs["r4i"] = stateOrZero(r4)
            val ratio = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(floatArrayOf(downsampleRatio(width, height))),
                longArrayOf(1),
            )
            created += ratio
            inputs["downsample_ratio"] = ratio

            val result = session.run(inputs, setOf("pha", "r1o", "r2o", "r3o", "r4o"))
            try {
                val pha = result.get("pha").orElse(null) as? OnnxTensor ?: return null
                val alpha = FloatArray(n)
                val fb = pha.floatBuffer
                if (fb.remaining() < n) return null
                fb.get(alpha)
                // Keep the new recurrent states: copy them so they outlive this Result
                val next = listOf("r1o", "r2o", "r3o", "r4o").map { name ->
                    val t = result.get(name).orElse(null) as OnnxTensor
                    val shape = t.info.shape
                    val data = t.floatBuffer
                    val copy = FloatBuffer.allocate(data.remaining()).put(data)
                    copy.rewind()
                    OnnxTensor.createTensor(env, copy, shape)
                }
                reset()
                r1 = next[0]; r2 = next[1]; r3 = next[2]; r4 = next[3]
                alpha
            } finally {
                result.close()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "RVM inference failed; resetting recurrent state", t)
            reset()
            null
        } finally {
            created.forEach { runCatching { it.close() } }
        }
    }

    override fun close() {
        reset()
        runCatching { session.close() }
    }

    companion object {
        private const val TAG = "RobustVideoMatter"
        const val ASSET_PATH = "models/rvm_mobilenetv3_fp32.onnx"

        /** Longest side fed to the model; 960 with ratio 0.5 ≈ RVM's recommended internal 480. */
        const val INPUT_MAX_DIMENSION_PX = 960

        /** RVM's guidance: internal (downsampled) resolution of roughly 256-512 px on the long side. */
        fun downsampleRatio(width: Int, height: Int): Float {
            val longest = maxOf(width, height).coerceAtLeast(1)
            return (480f / longest).coerceIn(0.1f, 1f)
        }

        /** Loads the bundled model, or returns null (caller falls back to ML Kit) if unavailable. */
        fun createOrNull(context: Context): RobustVideoMatter? = try {
            val bytes = context.assets.open(ASSET_PATH).use { it.readBytes() }
            val env = OrtEnvironment.getEnvironment()
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(4)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            RobustVideoMatter(env, env.createSession(bytes, opts))
        } catch (t: Throwable) {
            Log.w(TAG, "Robust Video Matting unavailable; falling back to ML Kit masks", t)
            null
        }
    }
}
