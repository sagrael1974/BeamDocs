package com.rafaelpaula.beamdocs.signatures.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateSignedCopyStrategyTest {

    @Test
    fun `overlay success does not run the raster fallback`() = runBlocking {
        var rasterRan = false
        var path: SigningStrategyPath? = null

        signWithFallback(
            overlay = { /* succeeds */ },
            raster = { rasterRan = true },
            onPath = { path = it }
        )

        assertFalse(rasterRan)
        assertEquals(SigningStrategyPath.Overlay, path)
    }

    @Test
    fun `overlay failure falls back to raster and reports the fallback path`() = runBlocking {
        var rasterRan = false
        var path: SigningStrategyPath? = null

        signWithFallback(
            overlay = { throw IllegalStateException("pdfbox blew up") },
            raster = { rasterRan = true },
            onPath = { path = it }
        )

        assertTrue(rasterRan)
        assertEquals(SigningStrategyPath.RasterFallback, path)
    }

    @Test(expected = CancellationException::class)
    fun `cancellation is not swallowed as a fallback`() = runBlocking {
        signWithFallback(
            overlay = { throw CancellationException("cancelled") },
            raster = { /* must not run */ },
            onPath = { }
        )
    }
}
