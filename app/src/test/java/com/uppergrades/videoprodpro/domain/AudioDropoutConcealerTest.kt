package com.uppergrades.videoprodpro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class AudioDropoutConcealerTest {
    private val sr = 48_000

    private fun signal(n: Int, gapStart: Int, gapLen: Int): DoubleArray {
        val rnd = Random(7)
        return DoubleArray(n) { i ->
            if (i in gapStart until gapStart + gapLen) 0.0
            else 0.02 * (rnd.nextDouble() - 0.5) + 0.05 * sin(2 * PI * 220 * i / sr)
        }
    }

    private fun run(input: DoubleArray): DoubleArray {
        val c = AudioDropoutConcealer(sr, 1)
        val f = DoubleArray(1)
        return DoubleArray(input.size) { i -> f[0] = input[i]; c.process(f); f[0] }
    }

    private fun rms(a: DoubleArray, from: Int, to: Int): Double {
        var e = 0.0
        for (i in from until to) e += a[i] * a[i]
        return sqrt(e / (to - from))
    }

    @Test
    fun fillsShortDigitalDropoutWithRoomTone() {
        val gapStart = sr * 2
        val gapLen = (sr * 0.4).toInt()
        val input = signal(sr * 4, gapStart, gapLen)
        val out = run(input)
        val gapRms = rms(out, gapStart + 500, gapStart + gapLen)
        val before = rms(input, gapStart - sr / 2, gapStart)
        assertTrue("gap should be filled (rms=$gapRms)", gapRms > before * 0.05)
        assertTrue("fill should not be louder than the audio around it", gapRms <= before * 1.05)
        // Audio away from the gap is untouched
        for (i in 0 until gapStart) assertEquals(input[i], out[i], 0.0)
        for (i in gapStart + gapLen + 2_000 until input.size) assertEquals(input[i], out[i], 0.0)
    }

    @Test
    fun leavesSilentClipSilent() {
        val out = run(DoubleArray(sr * 2))
        assertTrue(out.all { it == 0.0 })
    }

    @Test
    fun longSilenceIsTreatedAsIntentional() {
        val input = signal(sr * 6, sr, sr * 4)
        val out = run(input)
        // Well past the 1.5 s fill cap the output returns to true silence
        assertEquals(0.0, rms(out, sr * 3, sr * 5), 0.0)
    }
}
