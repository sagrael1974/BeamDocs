package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.Dispatchers

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

/**
 * Several stamps through one save (Fill and Sign Lite, Slice 1): each stamp lands on its own page at
 * its own box, overlapping stamps stack in list order, the raster fallback draws every stamp, every
 * stamp bitmap is recycled, and a stamp that fails leaves no output file behind.
 */
@RunWith(AndroidJUnit4::class)
class MultiStampSigningTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val overlay = OverlaySigningStrategy(PdfBoxInitializer(context, PrivacyLogger()), testDispatchers)
    private val raster = RasterSigningStrategy(testDispatchers)
    private val files = mutableListOf<File>()
    private val decoded = mutableListOf<Bitmap>()

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
    }

    @After
    fun tearDown() {
        files.forEach(File::delete)
    }

    @Test
    fun two_stamps_on_one_page_land_in_their_boxes_through_overlay() = runBlocking {
        assertTwoStampsOnOnePage(encrypted = false, expectedPath = SigningStrategyPath.Overlay)
    }

    @Test
    fun two_stamps_on_one_page_land_in_their_boxes_through_raster() = runBlocking {
        assertTwoStampsOnOnePage(encrypted = true, expectedPath = SigningStrategyPath.RasterFallback)
    }

    @Test
    fun stamps_on_two_pages_through_overlay() = runBlocking {
        assertStampsOnTwoPages(encrypted = false, expectedPath = SigningStrategyPath.Overlay)
    }

    @Test
    fun stamps_on_two_pages_through_raster() = runBlocking {
        assertStampsOnTwoPages(encrypted = true, expectedPath = SigningStrategyPath.RasterFallback)
    }

    @Test
    fun overlapping_stamps_stack_in_list_order_through_overlay() = runBlocking {
        assertListOrderWins(encrypted = false)
    }

    @Test
    fun overlapping_stamps_stack_in_list_order_through_raster() = runBlocking {
        assertListOrderWins(encrypted = true)
    }

    @Test
    fun a_failing_second_stamp_leaves_no_output_and_recycles_the_first() = runBlocking {
        val source = tempFile("multi_src").also { writeBlankPdf(it, PDRectangle.A4, pageCount = 2) }
        val output = tempFile("multi_out")
        val stamps = listOf(
            stamp(BLACK, placement(0, 0.1f, 0.1f)),
            StampSource(placement(1, 0.5f, 0.5f)) { throw IllegalStateException("stamp did not decode") }
        )

        val failure = runCatching {
            signIntoOutputOrDelete(
                output = output,
                overlay = { overlay.sign(source, output, stamps) },
                raster = { raster.sign(source, output, stamps) },
                onPath = { }
            )
        }.exceptionOrNull()

        assertTrue("the stamp failure must propagate, got $failure", failure is IllegalStateException)
        assertFalse("no partial signed copy may remain", output.exists())
        assertAllDecodedRecycled()
    }

    private suspend fun assertTwoStampsOnOnePage(encrypted: Boolean, expectedPath: SigningStrategyPath) {
        val black = placement(1, 0.1f, 0.1f)
        val blue = placement(1, 0.55f, 0.7f)
        val result = save(encrypted, listOf(stamp(BLACK, black), stamp(BLUE, blue)))

        assertEquals(expectedPath, result.path)
        assertPageCount(result.output, 2)
        withRenderedPage(result.output, 1) { page ->
            assertBox(page, black, page.boundsOf(::isBlack), "black")
            assertBox(page, blue, page.boundsOf(::isBlue), "blue")
        }
        withRenderedPage(result.output, 0) { page -> assertNull(page.boundsOf(::isInk)) }
        assertAllDecodedRecycled()
    }

    private suspend fun assertStampsOnTwoPages(encrypted: Boolean, expectedPath: SigningStrategyPath) {
        val first = placement(0, 0.2f, 0.3f)
        val second = placement(1, 0.4f, 0.6f)
        val result = save(encrypted, listOf(stamp(BLACK, first), stamp(BLUE, second)))

        assertEquals(expectedPath, result.path)
        assertPageCount(result.output, 2)
        withRenderedPage(result.output, 0) { page ->
            assertBox(page, first, page.boundsOf(::isBlack), "black on page 1")
            assertNull("blue belongs to page 2", page.boundsOf(::isBlue))
        }
        withRenderedPage(result.output, 1) { page ->
            assertBox(page, second, page.boundsOf(::isBlue), "blue on page 2")
            assertNull("black belongs to page 1", page.boundsOf(::isBlack))
        }
        assertAllDecodedRecycled()
    }

    private suspend fun assertListOrderWins(encrypted: Boolean) {
        val lower = placement(0, 0.2f, 0.2f)
        val upper = placement(0, 0.3f, 0.25f)
        // Inside both boxes: lower spans x 0.2-0.6, y from 0.2; upper spans x 0.3-0.7, y from 0.25.
        val overlapX = 0.45f
        val overlapY = 0.3f

        val redOnTop = save(encrypted, listOf(stamp(BLACK, lower), stamp(RED, upper)))
        withRenderedPage(redOnTop.output, 0) { page ->
            assertTrue("the later red stamp must cover the black one", isRed(page.pixelAt(overlapX, overlapY)))
        }
        val blackOnTop = save(encrypted, listOf(stamp(RED, upper), stamp(BLACK, lower)))
        withRenderedPage(blackOnTop.output, 0) { page ->
            assertTrue("the later black stamp must cover the red one", isBlack(page.pixelAt(overlapX, overlapY)))
        }
        assertAllDecodedRecycled()
    }

    private class SaveResult(val output: File, val path: SigningStrategyPath?)

    /** The stamping step as `PdfSigningRepository.stampCopy` composes it. */
    private suspend fun save(encrypted: Boolean, stamps: List<StampSource>): SaveResult {
        val source = tempFile("multi_src").also {
            writeBlankPdf(it, PDRectangle.A4, pageCount = 2, encrypted = encrypted)
        }
        val output = tempFile("multi_out")
        var path: SigningStrategyPath? = null
        signIntoOutputOrDelete(
            output = output,
            overlay = { overlay.sign(source, output, stamps) },
            raster = { raster.sign(source, output, stamps) },
            onPath = { path = it }
        )
        return SaveResult(output, path)
    }

    private fun assertPageCount(pdf: File, expected: Int) {
        PDDocument.load(pdf).use { assertEquals(expected, it.numberOfPages) }
    }

    private fun assertBox(page: Bitmap, placement: SignaturePlacement, bounds: Bounds?, label: String) {
        assertNotNull("$label stamp not found", bounds)
        bounds!!
        val tolerance = page.width * TOLERANCE_FRACTION + 2f
        val width = placement.widthPercent * page.width
        val left = placement.xPercent * page.width
        val top = placement.yPercent * page.height
        assertNear("$label left", left, bounds.left, tolerance)
        assertNear("$label top", top, bounds.top, tolerance)
        assertNear("$label right", left + width, bounds.right, tolerance)
        assertNear("$label bottom", top + width * STAMP_HEIGHT / STAMP_WIDTH, bounds.bottom, tolerance)
    }

    private fun assertAllDecodedRecycled() {
        assertTrue("every stamp bitmap must be recycled", decoded.isNotEmpty() && decoded.all { it.isRecycled })
    }

    private inline fun withRenderedPage(pdf: File, pageIndex: Int, block: (Bitmap) -> Unit) {
        val page = renderPage(pdf, pageIndex)
        try {
            block(page)
        } finally {
            page.recycle()
        }
    }

    private fun Bitmap.pixelAt(xFraction: Float, yFraction: Float): Int =
        getPixel((xFraction * width).toInt(), (yFraction * height).toInt())

    private fun stamp(color: Int, placement: SignaturePlacement) = StampSource(placement) {
        Bitmap.createBitmap(STAMP_WIDTH, STAMP_HEIGHT, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(color) }
            .also(decoded::add)
    }

    private fun placement(pageIndex: Int, x: Float, y: Float) =
        SignaturePlacement(pageIndex = pageIndex, xPercent = x, yPercent = y, widthPercent = 0.4f)

    private fun tempFile(prefix: String) =
        File(context.cacheDir, "${prefix}_${System.nanoTime()}.pdf").also(files::add)

    private fun isBlack(pixel: Int) = isBlack(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
    private fun isRed(pixel: Int) = isRed(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
    private fun isBlack(r: Int, g: Int, b: Int) = r < 80 && g < 80 && b < 80
    private fun isRed(r: Int, g: Int, b: Int) = r > 150 && g < 100 && b < 100
    private fun isBlue(r: Int, g: Int, b: Int) = b > 150 && r < 100 && g < 100
    private fun isInk(r: Int, g: Int, b: Int) = r < 200 || g < 200 || b < 200

    private companion object {
        const val STAMP_WIDTH = 200
        const val STAMP_HEIGHT = 80
        const val TOLERANCE_FRACTION = 0.015f
        val BLACK = Color.rgb(20, 20, 20)
        val RED = Color.rgb(220, 20, 20)
        val BLUE = Color.rgb(20, 20, 220)
    }
}
