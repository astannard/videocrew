package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Test
import kotlin.random.Random

class FastCutoutTest {

    private fun personMask(w: Int, h: Int, cx: Float): SubjectMaskFrame {
        val bytes = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x - cx * w) / (w * 0.12f)
            val dy = (y - h * 0.62f) / (h * 0.35f)
            val d = dx * dx + dy * dy
            val a = when {
                d < 0.8f -> 255
                d < 1.0f -> ((1.0f - d) / 0.2f * 255).toInt()
                else -> 0
            }
            bytes[y * w + x] = a.toByte()
        }
        return SubjectMaskFrame(w, h, bytes)
    }

    private fun title(w: Int, h: Int): IntArray {
        val r = Random(7)
        return IntArray(w * h) {
            if (r.nextFloat() < 0.4f) 0x00112233 else (r.nextInt(1, 256) shl 24) or r.nextInt(0, 0xFFFFFF)
        }
    }

    private fun check(shadow: SubjectMaskMath.SubjectCastShadowConfig?, rect: NormalizedOverlayRect, cx: Float) {
        val w = 900; val h = 300
        val base = title(w, h)
        val mask = personMask(270, 480, cx)
        val ref = IntArray(w * h)
        val fast = IntArray(w * h)
        SubjectMaskMath.applySubjectCutoutToTitlePixels(base, ref, w, h, mask, rect, shadow, optimize = false)
        SubjectMaskMath.applySubjectCutoutToTitlePixels(base, fast, w, h, mask, rect, shadow, optimize = true)
        assertArrayEquals(ref, fast)
    }

    private val rect = NormalizedOverlayRect(0.05f, 0.30f, 0.95f, 0.50f)

    @Test fun identicalWithoutShadow() = check(null, rect, 0.5f)

    @Test fun identicalWithIsotropicShadow() = check(
        SubjectMaskMath.SubjectCastShadowConfig.forTitle(
            HookTitleConfig(placeBehindPerson = true, castSubjectShadow = true, castShadowDistance = 0.8f, castShadowAngleDeg = 225f),
            null,
        ),
        rect,
        0.3f,
    )

    @Test fun identicalWithLegacyShadow() = check(
        SubjectMaskMath.SubjectCastShadowConfig.fromRoomLighting(null), rect, 0.7f,
    )

    @Test fun identicalWhenPersonIsOutsideTitle() = check(
        SubjectMaskMath.SubjectCastShadowConfig.forTitle(HookTitleConfig(), null),
        NormalizedOverlayRect(0.05f, 0.02f, 0.95f, 0.12f),
        0.5f,
    )
}
