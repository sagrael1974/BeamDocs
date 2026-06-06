package com.rafaelpaula.beamdocs.scanner.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class ScanCleanupPolicyTest {

    @Test
    fun `render size stays within max pixels`() {
        val size = ScanCleanupPolicy.renderSizeForPage(
            pageWidth = 6000,
            pageHeight = 4000
        )

        assertNotNull(size)
        size!!
        assertTrue(size.pixelCount <= ScanCleanupPolicy.MAX_PIXELS)
        assertTrue(max(size.width, size.height) <= ScanCleanupPolicy.MAX_LONG_EDGE)
    }

    @Test
    fun `render size is calculated per page aspect ratio`() {
        val portrait = ScanCleanupPolicy.renderSizeForPage(600, 900)
        val wide = ScanCleanupPolicy.renderSizeForPage(1200, 600)

        assertNotNull(portrait)
        assertNotNull(wide)
        portrait!!
        wide!!
        assertTrue(portrait.height > portrait.width)
        assertTrue(wide.width > wide.height)
        assertTrue(abs((portrait.width.toFloat() / portrait.height) - (600f / 900f)) < 0.02f)
        assertTrue(abs((wide.width.toFloat() / wide.height) - (1200f / 600f)) < 0.02f)
    }

    @Test
    fun `render size skips pages below useful quality floor`() {
        val size = ScanCleanupPolicy.renderSizeForPage(
            pageWidth = 120,
            pageHeight = 200
        )

        assertNull(size)
    }

    @Test
    fun `render size preserves minimum useful short edge when accepted`() {
        val size = ScanCleanupPolicy.renderSizeForPage(
            pageWidth = 420,
            pageHeight = 700
        )

        assertNotNull(size)
        size!!
        assertTrue(min(size.width, size.height) >= ScanCleanupPolicy.MIN_SHORT_EDGE)
    }

    @Test
    fun `tone mapping lightens gray background`() {
        val original = 190

        val mapped = ScanCleanupPolicy.mapLuminance(original)

        assertTrue(mapped > original)
    }

    @Test
    fun `tone mapping keeps dark text dark`() {
        val mapped = ScanCleanupPolicy.mapLuminance(28)

        assertTrue(mapped < 45)
    }

    @Test
    fun `tone mapping does not force mid tones to binary values`() {
        val mapped = ScanCleanupPolicy.mapLuminance(128)

        assertTrue(mapped in 95..175)
        assertEquals(mapped, ScanCleanupPolicy.mapLuminance(128))
    }
}
