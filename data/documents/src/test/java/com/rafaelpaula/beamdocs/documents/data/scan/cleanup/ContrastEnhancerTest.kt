package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastEnhancerTest {

    @Test
    fun `contrast keeps dark text dark`() {
        val enhancer = ContrastEnhancer()
        val luminance = IntArray(9) { 180 }
        luminance[4] = 32

        val enhanced = enhancer.enhance(luminance, width = 3, height = 3)

        assertTrue(enhanced[4] < 55)
    }

    @Test
    fun `contrast does not force midtones to binary values`() {
        val enhancer = ContrastEnhancer()
        val luminance = IntArray(9) { 128 }

        val enhanced = enhancer.enhance(luminance, width = 3, height = 3)

        assertTrue(enhanced[4] in 95..175)
    }

    @Test
    fun `contrast preserves thin dark line signal`() {
        val enhancer = ContrastEnhancer()
        val luminance = IntArray(25) { 190 }
        for (y in 0 until 5) {
            luminance[y * 5 + 2] = 60
        }

        val enhanced = enhancer.enhance(luminance, width = 5, height = 5)

        val darkLinePixels = (0 until 5).count { y -> enhanced[y * 5 + 2] <= 80 }
        assertTrue(darkLinePixels >= 4)
    }
}
