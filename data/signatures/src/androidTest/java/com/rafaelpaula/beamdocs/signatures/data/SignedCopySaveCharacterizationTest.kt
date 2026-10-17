package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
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
import kotlin.math.abs

/**
 * Characterizes today's signature-only save (Fill and Sign Lite, Slice 0B): the stamping half of
 * `PdfSigningRepository.createSignedCopy`, i.e. [signWithFallback] over the real overlay and raster
 * strategies. For each fixture it pins which strategy path ran, the page count, the output page
 * geometry, and where the signature lands when the signed page is rendered again. The registrar's
 * outcome mapping is pinned separately by `SignedCopyRegistrarTest`.
 *
 * This is the "before" of the multi-stamp save path and stays as its regression test: the contract is
 * the same path, page count, geometry and a visually equivalent render, not byte-identical files.
 */
@RunWith(AndroidJUnit4::class)
class SignedCopySaveCharacterizationTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val logger = PrivacyLogger()
    private val overlay = OverlaySigningStrategy(PdfBoxInitializer(context, logger))
    private val raster = RasterSigningStrategy()
    private val files = mutableListOf<File>()

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
    }

    @After
    fun tearDown() {
        files.forEach(File::delete)
    }

    @Test
    fun portrait_page_is_signed_by_overlay_in_place() = runBlocking {
        val result = save(Fixture(PDRectangle.A4), placementOnPage(1))

        assertEquals(SigningStrategyPath.Overlay, result.path)
        assertSameGeometry(result)
        assertSignatureRendered(result, pageIndex = 1)
        assertPageBlank(result.output, pageIndex = 0)
    }

    @Test
    fun landscape_page_is_signed_by_overlay_in_place() = runBlocking {
        val result = save(Fixture(PDRectangle(842f, 595f)), placementOnPage(1))

        assertEquals(SigningStrategyPath.Overlay, result.path)
        assertSameGeometry(result)
        assertSignatureRendered(result, pageIndex = 1)
        assertPageBlank(result.output, pageIndex = 0)
    }

    @Test
    fun page_rotated_90_is_signed_by_overlay_upright() = runBlocking {
        val result = save(Fixture(PDRectangle.A4, rotation = 90), placementOnPage(1))

        assertEquals(SigningStrategyPath.Overlay, result.path)
        assertSameGeometry(result)
        assertSignatureRendered(result, pageIndex = 1)
        assertPageBlank(result.output, pageIndex = 0)
    }

    @Test
    fun encrypted_document_falls_back_to_raster() = runBlocking {
        val result = save(Fixture(PDRectangle.A4, encrypted = true), placementOnPage(1))

        assertEquals(SigningStrategyPath.RasterFallback, result.path)
        PDDocument.load(result.output).use { signed ->
            assertEquals(2, signed.numberOfPages)
            // Raster redraws every page at its visible size in points and drops the encryption.
            assertFalse(signed.isEncrypted)
            for (index in 0 until signed.numberOfPages) {
                val page = signed.getPage(index)
                assertEquals(0, page.rotation)
                assertEquals(595f, page.mediaBox.width, 1f)
                assertEquals(842f, page.mediaBox.height, 1f)
            }
        }
        assertSignatureRendered(result, pageIndex = 1)
        assertPageBlank(result.output, pageIndex = 0)
    }

    private data class Fixture(
        val size: PDRectangle,
        val rotation: Int = 0,
        val encrypted: Boolean = false
    )

    private class SaveResult(
        val source: File,
        val output: File,
        val path: SigningStrategyPath?,
        val placement: SignaturePlacement,
        val signatureAspect: Float
    )

    private fun placementOnPage(pageIndex: Int) =
        SignaturePlacement(pageIndex = pageIndex, xPercent = 0.15f, yPercent = 0.6f, widthPercent = 0.35f)

    /** The stamping step exactly as `PdfSigningRepository.stampSignature` composes it. */
    private suspend fun save(fixture: Fixture, placement: SignaturePlacement): SaveResult {
        val source = tempFile("char_src").also { writeTwoBlankPages(it, fixture) }
        val output = tempFile("char_out")
        val signature = twoToneSignature()
        var path: SigningStrategyPath? = null
        try {
            signWithFallback(
                overlay = { overlay.sign(source, output, signature, placement) },
                raster = { raster.sign(source, output, signature, placement) },
                onPath = { path = it }
            )
        } finally {
            signature.recycle()
        }
        assertTrue("signed output exists", output.length() > 0)
        return SaveResult(source, output, path, placement, SIGNATURE_HEIGHT.toFloat() / SIGNATURE_WIDTH)
    }

    private fun assertSameGeometry(result: SaveResult) {
        PDDocument.load(result.source).use { source ->
            PDDocument.load(result.output).use { signed ->
                assertEquals(source.numberOfPages, signed.numberOfPages)
                for (index in 0 until source.numberOfPages) {
                    val before = source.getPage(index)
                    val after = signed.getPage(index)
                    assertEquals(before.rotation, after.rotation)
                    assertEquals(before.mediaBox.width, after.mediaBox.width, 0.01f)
                    assertEquals(before.mediaBox.height, after.mediaBox.height, 0.01f)
                }
            }
        }
    }

    /**
     * Renders the signed page and checks that the signature's dark half sits in the placed box, at the
     * placed width and the signature's aspect ratio, with its red half to the right (upright, not
     * mirrored or turned).
     */
    private fun assertSignatureRendered(result: SaveResult, pageIndex: Int) {
        val page = renderPage(result.output, pageIndex)
        try {
            val dark = page.boundsOf { r, g, b -> r < 80 && g < 80 && b < 80 }
            val red = page.boundsOf { r, g, b -> r > 150 && g < 100 && b < 100 }
            assertNotNull("signature's dark half not found on page $pageIndex", dark)
            assertNotNull("signature's red half not found on page $pageIndex", red)
            dark!!
            red!!

            val placement = result.placement
            val expectedLeft = placement.xPercent * page.width
            val expectedTop = placement.yPercent * page.height
            val expectedWidth = placement.widthPercent * page.width
            val expectedHeight = expectedWidth * result.signatureAspect
            val tolerance = page.width * TOLERANCE_FRACTION + 2f

            assertNear("left", expectedLeft, dark.left, tolerance)
            assertNear("top", expectedTop, minOf(dark.top, red.top), tolerance)
            assertNear("right", expectedLeft + expectedWidth, red.right, tolerance)
            assertNear("bottom", expectedTop + expectedHeight, maxOf(dark.bottom, red.bottom), tolerance)
            assertNear("seam", expectedLeft + expectedWidth / 2f, dark.right, tolerance)
            assertTrue("dark half must be left of the red half", dark.right <= red.left + tolerance)
        } finally {
            page.recycle()
        }
    }

    private fun assertPageBlank(pdf: File, pageIndex: Int) {
        val page = renderPage(pdf, pageIndex)
        try {
            assertNull("page $pageIndex must stay unsigned", page.boundsOf { r, g, b -> r < 200 || g < 200 || b < 200 })
        } finally {
            page.recycle()
        }
    }

    private fun assertNear(label: String, expected: Float, actual: Float, tolerance: Float) {
        assertTrue(
            "$label: expected $expected ± $tolerance px, got $actual",
            abs(expected - actual) <= tolerance
        )
    }

    private fun renderPage(pdf: File, pageIndex: Int): Bitmap =
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.openPage(pageIndex).use { page ->
                    val width = RENDER_WIDTH
                    val height = (width.toFloat() * page.height / page.width).toInt()
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }

    private class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

    private fun Bitmap.boundsOf(match: (Int, Int, Int) -> Boolean): Bounds? {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = pixels[y * width + x]
                if (match(Color.red(pixel), Color.green(pixel), Color.blue(pixel))) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < 0) return null
        return Bounds(left.toFloat(), top.toFloat(), right + 1f, bottom + 1f)
    }

    private fun writeTwoBlankPages(target: File, fixture: Fixture) {
        PDDocument().use { document ->
            repeat(2) {
                document.addPage(PDPage(fixture.size).apply { rotation = fixture.rotation })
            }
            if (fixture.encrypted) {
                // Empty user password: every reader opens it, but PDFBox reports it as encrypted.
                val policy = StandardProtectionPolicy("owner-only", "", AccessPermission())
                policy.encryptionKeyLength = 128
                document.protect(policy)
            }
            document.save(target)
        }
    }

    /** Left half near-black, right half red: the colours make orientation visible in a render. */
    private fun twoToneSignature(): Bitmap =
        Bitmap.createBitmap(SIGNATURE_WIDTH, SIGNATURE_HEIGHT, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until width) {
                val color = if (x < width / 2) Color.rgb(20, 20, 20) else Color.rgb(220, 20, 20)
                for (y in 0 until height) setPixel(x, y, color)
            }
        }

    private fun tempFile(prefix: String) =
        File(context.cacheDir, "${prefix}_${System.nanoTime()}.pdf").also(files::add)

    private companion object {
        const val SIGNATURE_WIDTH = 240
        const val SIGNATURE_HEIGHT = 80
        const val RENDER_WIDTH = 800
        const val TOLERANCE_FRACTION = 0.015f
    }
}
