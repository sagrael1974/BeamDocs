package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class CleanupPolicyTest {

    @Test
    fun `render size stays within bitmap and pixel limits`() {
        val policy = CleanupPolicy()

        val size = policy.renderSizeForPage(pageWidth = 6000, pageHeight = 4000)

        assertNotNull(size)
        size!!
        assertTrue(size.pixelCount <= policy.maxPixelCount)
        assertTrue(size.width <= policy.maxBitmapWidth)
        assertTrue(size.height <= policy.maxBitmapHeight)
    }

    @Test
    fun `render size is calculated per page aspect ratio`() {
        val policy = CleanupPolicy()

        val portrait = policy.renderSizeForPage(600, 900)
        val wide = policy.renderSizeForPage(1200, 600)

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
        val size = CleanupPolicy().renderSizeForPage(pageWidth = 120, pageHeight = 200)

        assertNull(size)
    }

    @Test
    fun `render size preserves minimum useful short edge when accepted`() {
        val policy = CleanupPolicy()

        val size = policy.renderSizeForPage(pageWidth = 420, pageHeight = 700)

        assertNotNull(size)
        size!!
        assertTrue(min(size.width, size.height) >= policy.minShortEdge)
        assertTrue(max(size.width, size.height) <= max(policy.maxBitmapWidth, policy.maxBitmapHeight))
    }
}
