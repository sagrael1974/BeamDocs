package com.rafaelpaula.beamdocs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.decode.DataSource
import coil3.imageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A readable thumbnail copy can be rewritten at the same path. The app's own image loader (the
 * singleton [ScannerApp] provides) must then show the new file, not the bitmap it cached for the
 * old one: its file cache key carries the last-modified time. Synthetic files only.
 */
@RunWith(AndroidJUnit4::class)
class ThumbnailCacheKeyInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var thumbnail: File

    @Before
    fun setUp() {
        assertTrue("the test runs on the app's application", context is ScannerApp)
        thumbnail = File(context.cacheDir, "cache-key-thumbnail-${System.nanoTime()}.png")
    }

    @After
    fun tearDown() {
        thumbnail.delete()
    }

    @Test
    fun aThumbnailRewrittenAtTheSamePathLoadsTheNewFile() = runBlocking {
        writeThumbnail(Color.RED, lastModified = FirstMtimeMs)
        assertEquals(Color.RED, centerPixel(load()))
        val repeated = load()
        assertEquals("the identical request is served from memory", DataSource.MEMORY_CACHE, repeated.dataSource)
        assertEquals(Color.RED, centerPixel(repeated))

        writeThumbnail(Color.BLUE, lastModified = SecondMtimeMs)

        val rewritten = load()
        assertNotEquals(DataSource.MEMORY_CACHE, rewritten.dataSource)
        assertEquals(Color.BLUE, centerPixel(rewritten))
    }

    private fun writeThumbnail(color: Int, lastModified: Long) {
        val bitmap = Bitmap.createBitmap(ThumbnailSizePx, ThumbnailSizePx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        thumbnail.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        assertTrue(thumbnail.setLastModified(lastModified))
        assertEquals(lastModified, thumbnail.lastModified())
    }

    /** The request a thumbnail slot makes: the absolute path as a String, nothing else. */
    private suspend fun load(): SuccessResult {
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(thumbnail.absolutePath)
                // Software bitmaps, so the test can read a pixel.
                .allowHardware(false)
                .build()
        )
        check(result !is ErrorResult) { "Thumbnail load failed: ${(result as ErrorResult).throwable}" }
        return result as SuccessResult
    }

    private fun centerPixel(result: SuccessResult): Int {
        val bitmap = result.image.toBitmap()
        return bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    }

    private companion object {
        const val ThumbnailSizePx = 64
        // Whole seconds, so a file system with coarse timestamps keeps them exactly.
        const val FirstMtimeMs = 1_700_000_000_000L
        const val SecondMtimeMs = 1_700_000_100_000L
    }
}
