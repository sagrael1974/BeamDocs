package com.rafaelpaula.beamdocs.core.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A list card leaves a sampled, card-sized bitmap under the thumbnail's key; the
 * Detail opening placeholder asks for a larger one. These pin that the placeholder
 * misses memory after the card alone, and hits it once the warm-up has run.
 */
@OptIn(DelicateCoilApi::class)
@RunWith(AndroidJUnit4::class)
class ThumbnailWarmupInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var thumbnail: File
    private lateinit var loader: ImageLoader

    @Before
    fun setUp() {
        thumbnail = File(context.cacheDir, "opening-warmup-thumbnail.png")
        val bitmap = Bitmap.createBitmap(ThumbnailWidthPx, ThumbnailHeightPx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.GRAY)
        thumbnail.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        loader = beamImageLoaderBuilder(context).diskCache(null).build()
        SingletonImageLoader.setUnsafe(loader)
    }

    @After
    fun tearDown() {
        loader.shutdown()
        SingletonImageLoader.reset()
        thumbnail.delete()
    }

    @Test
    fun placeholderMissesMemoryAfterOnlyTheCardLoaded() = runBlocking {
        load(CardSize, Scale.FILL)

        assertNotEquals(DataSource.MEMORY_CACHE, load(PlaceholderSize, Scale.FIT).dataSource)
    }

    @Test
    fun placeholderHitsMemoryAfterTheWarmUp() = runBlocking {
        load(CardSize, Scale.FILL)

        val warmUp = warmUpThumbnailAtOriginalSize(context, thumbnail.path)
        assertNotNull(warmUp)
        warmUp!!.job.await()

        assertEquals(DataSource.MEMORY_CACHE, load(PlaceholderSize, Scale.FIT).dataSource)
    }

    private suspend fun load(size: Size, scale: Scale): SuccessResult {
        val result = loader.execute(
            ImageRequest.Builder(context)
                .data(thumbnail.path)
                .size(size)
                .scale(scale)
                // AsyncImage asks for INEXACT unless a caller pins EXACT.
                .precision(Precision.INEXACT)
                .build()
        )
        check(result !is ErrorResult) { "Thumbnail load failed: ${(result as ErrorResult).throwable}" }
        return result as SuccessResult
    }

    private companion object {
        // The stored thumbnail is 400 px wide (PdfFileManager.THUMBNAIL_WIDTH_PX).
        const val ThumbnailWidthPx = 400
        const val ThumbnailHeightPx = 566
        val CardSize = Size(150, 212)
        val PlaceholderSize = Size(1000, 1415)
    }
}
