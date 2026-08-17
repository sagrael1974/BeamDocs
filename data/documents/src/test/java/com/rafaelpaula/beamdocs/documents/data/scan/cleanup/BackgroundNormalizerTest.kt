package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundNormalizerTest {

    @Test
    fun `normalizer lifts shadowed background toward target paper`() {
        val normalizer = BackgroundNormalizer()
        val luminance = IntArray(8 * 8) { 165 }

        val normalized = normalizer.normalize(luminance, width = 8, height = 8)

        assertTrue(normalized.average() > luminance.average())
        assertTrue(normalized.average() >= 230.0)
    }

    @Test
    fun `normalizer keeps dark text dark in shadowed region`() {
        val normalizer = BackgroundNormalizer()
        val luminance = IntArray(8 * 8) { 165 }
        luminance[27] = 42

        val normalized = normalizer.normalize(luminance, width = 8, height = 8)

        assertTrue(normalized[27] < 75)
    }
}
