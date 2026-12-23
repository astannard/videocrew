package com.uppergrades.videoprodpro.domain

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import kotlin.math.abs

/**
 * Robust Video Matting (MobileNetV3, ONNX) for the export's behind-person title mask.
 *
 * Unlike ML Kit's per-image selfie model, RVM is recurrent: it carries four hidden states from
 * frame to frame, so the matte is temporally coherent (far less edge flicker) and produces a true
 * soft alpha that hugs hair/shoulders against busy foliage and sky. Frames MUST be fed in
 * presentation order; call [reset] after any seek or gap.
 *
 * Acceleration: for 540x960 portrait input a fixed-shape copy of the model
 * ([STATIC_PORTRAIT_ASSET], HardSigmoid rewritten + state Expand removed so NNAPI can take ~98% of
 * it) can run on the phone's GPU/NPU via NNAPI. On first use per device/app version the matter
 * benchmarks NNAPI, XNNPACK and plain CPU on a synthetic frame, rejects any backend whose matte
 * disagrees with the CPU reference, and caches the fastest choice in SharedPreferences.
 *
 * Not thread-safe: use from the single GL thread that owns the export effect.
 */
class RobustVideoMatter private constructor(
    private val context: Context,
    private val env: OrtEnvironment,
) : AutoCloseable {

    /**
     * Only the plain CPU backend is used. Measured on a Galaxy S23 (Android 17): CPU 128 ms/frame;
     * NNAPI ran on the slow "nnapi-reference" CPU fallback (859 ms/frame, no vendor driver); and
     * creating an XNNPACK session aborted the process natively (uncatchable). Don't re-add them
     * without an on-device subprocess-isolated check.
     */
    private enum class Backend(val key: String, val staticModel: Boolean) {
        CPU("cpu", false),
    }

    private var session: OrtSession? = null
    private var backend: Backend? = null
    private var sessionW = 0
    private var sessionH = 0

    private var srcFloats: FloatBuffer? = null

    /** Name of the backend in use (for logs), or null before the first frame. */
    val backendName: String? get() = backend?.key

    /** Forget the recurrent memory (next frame is treated as the start of a new clip). */
    fun reset() {
        runCatching { lastResult?.close() }
        lastResult = null
    }

    /** Result of the previous frame; its r1o..r4o tensors are fed straight back in (no copies). */
    private var lastResult: OrtSession.Result? = null
    private var rgbaBytes: ByteArray? = null
    private var planar: FloatArray? = null
    private var alphaOut: FloatArray? = null

    /** Rolling timings (ms) for the log: pack, model, unpack. */
    private var statFrames = 0
    private var statPackMs = 0L
    private var statRunMs = 0L
    private var statUnpackMs = 0L

    /**
     * Runs one frame. [rgba] holds `width * height` tightly-packed RGBA8888 pixels, top row first.
     * Returns the alpha matte (`width * height`, 0 = background, 1 = person), or null on failure.
     * The returned array is reused by the next call: copy what you need before then.
     */
    fun process(rgba: ByteBuffer, width: Int, height: Int): FloatArray? {
        val n = width * height
        if (n <= 0 || rgba.capacity() < n * 4) return null
        if (!ensureSession(width, height)) return null
        val src = srcFloats ?: return null
        val t0 = SystemClock.elapsedRealtime()
        val bytes = rgbaBytes?.takeIf { it.size == n * 4 } ?: ByteArray(n * 4).also { rgbaBytes = it }
        val floats = planar?.takeIf { it.size == n * 3 } ?: FloatArray(n * 3).also { planar = it }
        rgba.rewind()
        rgba.get(bytes, 0, n * 4)
        val inv = 1f / 255f
        val g0 = n
        val b0 = 2 * n
        var j = 0
        for (i in 0 until n) {
            floats[i] = (bytes[j].toInt() and 0xFF) * inv
            floats[g0 + i] = (bytes[j + 1].toInt() and 0xFF) * inv
            floats[b0 + i] = (bytes[j + 2].toInt() and 0xFF) * inv
            j += 4
        }
        src.clear()
        src.put(floats)
        src.rewind()
        val t1 = SystemClock.elapsedRealtime()
        return try {
            val created = ArrayList<OnnxTensor>(6)
            val result: OrtSession.Result
            try {
                val inputs = HashMap<String, OnnxTensor>(6)
                inputs["src"] = OnnxTensor.createTensor(env, src, longArrayOf(1, 3, height.toLong(), width.toLong()))
                    .also { created += it }
                val prev = lastResult
                for (k in 1..4) {
                    val carried = prev?.get("r${k}o")?.orElse(null) as? OnnxTensor
                    inputs["r${k}i"] = carried ?: zeroState(k - 1, false).also { created += it }
                }
                inputs["downsample_ratio"] = OnnxTensor.createTensor(
                    env,
                    FloatBuffer.wrap(floatArrayOf(downsampleRatio(width, height))),
                    longArrayOf(1),
                ).also { created += it }
                result = session!!.run(inputs, setOf("pha", "r1o", "r2o", "r3o", "r4o"))
            } finally {
                created.forEach { runCatching { it.close() } }
            }
            val t2 = SystemClock.elapsedRealtime()
            // The previous result's states were inputs to this run, so only close it now.
            runCatching { lastResult?.close() }
            lastResult = result
            val pha = result.get("pha").orElse(null) as? OnnxTensor ?: return null
            val fb = pha.floatBuffer
            if (fb.remaining() < n) return null
            val alpha = alphaOut?.takeIf { it.size == n } ?: FloatArray(n).also { alphaOut = it }
            fb.get(alpha, 0, n)
            val t3 = SystemClock.elapsedRealtime()
            recordTiming(t1 - t0, t2 - t1, t3 - t2, width, height)
            alpha
        } catch (t: Throwable) {
            Log.w(TAG, "RVM inference failed on ${backend?.key}; resetting recurrent state", t)
            reset()
            null
        }
    }

    private fun recordTiming(packMs: Long, runMs: Long, unpackMs: Long, w: Int, h: Int) {
        statFrames++
        statPackMs += packMs
        statRunMs += runMs
        statUnpackMs += unpackMs
        if (statFrames == 30) {
            Log.i(
                TAG,
                "RVM ${w}x$h avg/frame: pack=${statPackMs / 30}ms model=${statRunMs / 30}ms unpack=${statUnpackMs / 30}ms",
            )
            statFrames = 0; statPackMs = 0; statRunMs = 0; statUnpackMs = 0
        }
    }

    private fun ensureSession(width: Int, height: Int): Boolean {
        if (session != null && sessionW == width && sessionH == height) return true
        closeSession()
        val chosen = chooseBackend(width, height) ?: return false
        session = createSession(chosen) ?: return false
        backend = chosen
        sessionW = width
        sessionH = height
        srcFloats = FloatBuffer.allocate(3 * width * height)
        Log.i(TAG, "RVM backend=${chosen.key} for ${width}x$height")
        return true
    }

    private fun candidates(width: Int, height: Int): List<Backend> {
        val staticOk = width == STATIC_W && height == STATIC_H
        return Backend.entries.filter { !it.staticModel || staticOk }
    }

    private fun chooseBackend(width: Int, height: Int): Backend? {
        candidates(width, height).singleOrNull()?.let { return it }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cacheKey = "backend_${width}x${height}_${appVersion()}_${Build.FINGERPRINT.hashCode()}"
        prefs.getString(cacheKey, null)?.let { saved ->
            Backend.entries.firstOrNull { it.key == saved && it in candidates(width, height) }?.let { return it }
        }

        // Synthetic but structured test frame (gradients + a bright upright blob)
        val n = width * height
        val probe = FloatBuffer.allocate(3 * n)
        for (c in 0 until 3) for (y in 0 until height) for (x in 0 until width) {
            val person = abs(x - width / 2) < width / 6 && y > height / 4
            probe.put(if (person) 0.75f - c * 0.1f else (x + y + c * 37) % 255 / 255f)
        }
        var reference: FloatArray? = null
        var best: Backend? = null
        var bestMs = Long.MAX_VALUE
        for (candidate in candidates(width, height).sortedBy { if (it == Backend.CPU) 0 else 1 }) {
            val s = createSession(candidate) ?: continue
            try {
                var state = arrayOf<OnnxTensor?>(null, null, null, null)
                var last: FloatArray? = null
                val times = ArrayList<Long>()
                repeat(BENCH_RUNS) { run ->
                    probe.rewind()
                    val t0 = SystemClock.elapsedRealtime()
                    val (alpha, next) = runOnce(s, candidate.staticModel, probe, width, height, state)
                        ?: throw IllegalStateException("no output")
                    if (run > 0) times += SystemClock.elapsedRealtime() - t0
                    state.forEach { runCatching { it?.close() } }
                    state = arrayOf(next[0], next[1], next[2], next[3])
                    last = alpha
                }
                state.forEach { runCatching { it?.close() } }
                val out = last ?: continue
                if (out.any { it.isNaN() }) throw IllegalStateException("NaN output")
                val ref = reference
                val meanDiff = if (ref == null) 0f else out.indices.sumOf { abs(out[it] - ref[it]).toDouble() }.toFloat() / out.size
                if (candidate == Backend.CPU) reference = out
                val ms = times.sorted()[times.size / 2]
                Log.i(TAG, "RVM bench ${candidate.key}: ${ms}ms/frame meanAlphaDiffVsCpu=$meanDiff")
                if (meanDiff <= MAX_MEAN_ALPHA_DIFF && ms < bestMs) {
                    best = candidate
                    bestMs = ms
                }
            } catch (t: Throwable) {
                Log.i(TAG, "RVM bench ${candidate.key} unavailable: ${t.javaClass.simpleName}: ${t.message?.take(160)}")
            } finally {
                runCatching { s.close() }
            }
        }
        best?.let { prefs.edit().putString(cacheKey, it.key).apply() }
        return best
    }

    private fun createSession(b: Backend): OrtSession? = try {
        val asset = if (b.staticModel) STATIC_PORTRAIT_ASSET else DYNAMIC_ASSET
        val bytes = context.assets.open(asset).use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            when (b) {
                Backend.CPU -> {
                    setIntraOpNumThreads(RVM_THREADS)
                    setExecutionMode(OrtSession.SessionOptions.ExecutionMode.SEQUENTIAL)
                }
            }
        }
        env.createSession(bytes, opts)
    } catch (t: Throwable) {
        Log.i(TAG, "RVM backend ${b.key} could not be created: ${t.message?.take(160)}")
        null
    }

    /** One inference; returns (alpha, copied next states) or null. Closes its own temporaries. */
    private fun runOnce(
        s: OrtSession,
        staticModel: Boolean,
        src: FloatBuffer,
        width: Int,
        height: Int,
        state: Array<OnnxTensor?>,
    ): Pair<FloatArray, List<OnnxTensor>>? {
        val created = ArrayList<OnnxTensor>(8)
        try {
            val inputs = HashMap<String, OnnxTensor>(6)
            val srcT = OnnxTensor.createTensor(env, src, longArrayOf(1, 3, height.toLong(), width.toLong()))
            created += srcT
            inputs["src"] = srcT
            for (k in 0 until 4) {
                inputs["r${k + 1}i"] = state[k] ?: zeroState(k, staticModel).also { created += it }
            }
            if (!staticModel) {
                val ratio = OnnxTensor.createTensor(
                    env,
                    FloatBuffer.wrap(floatArrayOf(downsampleRatio(width, height))),
                    longArrayOf(1),
                )
                created += ratio
                inputs["downsample_ratio"] = ratio
            }
            val result = s.run(inputs, setOf("pha", "r1o", "r2o", "r3o", "r4o"))
            try {
                val pha = result.get("pha").orElse(null) as? OnnxTensor ?: return null
                val n = width * height
                val fb = pha.floatBuffer
                if (fb.remaining() < n) return null
                val alpha = FloatArray(n).also { fb.get(it) }
                val next = listOf("r1o", "r2o", "r3o", "r4o").map { name ->
                    val t = result.get(name).orElse(null) as OnnxTensor
                    val data = t.floatBuffer
                    val copy = FloatBuffer.allocate(data.remaining()).put(data)
                    copy.rewind()
                    OnnxTensor.createTensor(env, copy, t.info.shape)
                }
                return alpha to next
            } finally {
                result.close()
            }
        } finally {
            created.forEach { runCatching { it.close() } }
        }
    }

    private fun zeroState(k: Int, staticModel: Boolean): OnnxTensor {
        val shape = if (staticModel) STATIC_STATE_SHAPES[k] else longArrayOf(1, 1, 1, 1)
        val count = shape.fold(1L) { a, b -> a * b }.toInt()
        return OnnxTensor.createTensor(env, FloatBuffer.allocate(count), shape)
    }

    private fun appVersion(): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.longVersionCode xor info.lastUpdateTime
    }.getOrDefault(0L)

    private fun closeSession() {
        reset()
        runCatching { session?.close() }
        session = null
        backend = null
    }

    override fun close() {
        closeSession()
    }

    companion object {
        private const val TAG = "RobustVideoMatter"
        private const val PREFS = "rvm_backend"
        const val DYNAMIC_ASSET = "models/rvm_mobilenetv3_fp32.onnx"
        const val STATIC_PORTRAIT_ASSET = "models/rvm_nnapi_540x960.onnx"
        private const val STATIC_W = 540
        private const val STATIC_H = 960
        private const val BENCH_RUNS = 4
        private const val RVM_THREADS = 4
        private const val MAX_MEAN_ALPHA_DIFF = 0.02f

        /** Recurrent state shapes of the fixed 540x960 model (downsample ratio 0.5 baked in). */
        private val STATIC_STATE_SHAPES = arrayOf(
            longArrayOf(1, 16, 240, 135),
            longArrayOf(1, 20, 120, 68),
            longArrayOf(1, 40, 60, 34),
            longArrayOf(1, 64, 30, 17),
        )

        /** Longest side fed to the model; 960 with ratio 0.5 ≈ RVM's recommended internal 480. */
        const val INPUT_MAX_DIMENSION_PX = 960

        /** RVM's guidance: internal (downsampled) resolution of roughly 256-512 px on the long side. */
        fun downsampleRatio(width: Int, height: Int): Float {
            val longest = maxOf(width, height).coerceAtLeast(1)
            return (480f / longest).coerceIn(0.1f, 1f)
        }

        /** Prepares the matter (sessions are created lazily on the first frame), or null if ORT is unavailable. */
        fun createOrNull(context: Context): RobustVideoMatter? = try {
            context.assets.open(DYNAMIC_ASSET).close()
            val env = OrtEnvironment.getEnvironment()
            runCatching { env.setTelemetry(false) }
            RobustVideoMatter(context.applicationContext, env)
        } catch (t: Throwable) {
            Log.w(TAG, "Robust Video Matting unavailable; falling back to ML Kit masks", t)
            null
        }
    }
}
