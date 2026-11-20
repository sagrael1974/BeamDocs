package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.Dispatchers

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

/**
 * A text stamp next to a signature, resolved by [StampBitmapLoader] and stamped by the real
 * strategies as `PdfSigningRepository.stampCopy` composes them (Fill and Sign Lite, Slice 2). The
 * re-rendered page shows the text inside its box and the signature inside its own, on both paths.
 */
@RunWith(AndroidJUnit4::class)
class TextStampSaveTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val overlay = OverlaySigningStrategy(PdfBoxInitializer(context, PrivacyLogger()), testDispatchers)
    private val raster = RasterSigningStrategy(testDispatchers)
    private val renderer = TextStampRenderer(testDispatchers)
    private val loader = StampBitmapLoader(BlueSignatureRepository(), renderer)
    private val files = mutableListOf<File>()

    private val signature = SignaturePlacement(pageIndex = 0, xPercent = 0.55f, yPercent = 0.7f, widthPercent = 0.3f)
    private val text = SignaturePlacement(pageIndex = 0, xPercent = 0.1f, yPercent = 0.72f, widthPercent = 0.35f)

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
    }

    @After
    fun tearDown() {
        files.forEach(File::delete)
    }

    @Test
    fun text_next_to_a_signature_lands_in_its_box_through_overlay() = runBlocking {
        assertTextAndSignature(encrypted = false, expectedPath = SigningStrategyPath.Overlay)
    }

    @Test
    fun text_next_to_a_signature_lands_in_its_box_through_raster() = runBlocking {
        assertTextAndSignature(encrypted = true, expectedPath = SigningStrategyPath.RasterFallback)
    }

    @Test
    fun measures_the_size_cost_of_a_text_stamp() = runBlocking {
        val longLine = "Zażółć gęślą jaźń ".repeat(5).take(TextStampSpec.MAX_CODE_POINTS).trim()
        val signatureOnly = save(encrypted = false, listOf(signatureStamp()))
        val withDate = save(encrypted = false, listOf(signatureStamp(), textStamp("17.10.2026", TextStampKind.Date)))
        val withLongLine = save(encrypted = false, listOf(signatureStamp(), textStamp(longLine)))
        val withCheck = save(
            encrypted = false,
            listOf(signatureStamp(), textStamp(TextStampSpec.CHECK_MARK, TextStampKind.Check))
        )
        // Synthetic text only; the numbers are recorded in the plan's Status table.
        Log.i(
            SIZE_TAG,
            "signature_only_b=${signatureOnly.output.length()} date_b=${withDate.output.length()} " +
                "long_line_b=${withLongLine.output.length()} check_b=${withCheck.output.length()}"
        )
        assertTrue(withDate.output.length() > signatureOnly.output.length())
    }

    private suspend fun assertTextAndSignature(encrypted: Boolean, expectedPath: SigningStrategyPath) {
        val line = "Größe Ação Zażółć"
        val result = save(encrypted, listOf(signatureStamp(), textStamp(line)))

        assertEquals(expectedPath, result.path)
        val page = renderPage(result.output, 0)
        try {
            val tolerance = page.width * 0.015f + 2f
            val textBox = expectedBox(page, text, renderer.layout(line).aspectRatio)
            val ink = page.boundsOf { r, g, b -> r < 80 && g < 80 && b < 80 }
            assertNotNull("text not found", ink)
            ink!!
            assertTrue("text left ${ink.left} before box ${textBox.left}", ink.left >= textBox.left - tolerance)
            assertTrue("text top ${ink.top} above box ${textBox.top}", ink.top >= textBox.top - tolerance)
            assertTrue("text right ${ink.right} past box ${textBox.right}", ink.right <= textBox.right + tolerance)
            assertTrue("text bottom ${ink.bottom} below box ${textBox.bottom}", ink.bottom <= textBox.bottom + tolerance)
            assertTrue("text fills its box width", ink.right - ink.left >= (textBox.right - textBox.left) * 0.8f)

            val blue = page.boundsOf { r, g, b -> b > 150 && r < 100 && g < 100 }
            assertNotNull("signature not found", blue)
            blue!!
            val signatureBox = expectedBox(page, signature, SIGNATURE_WIDTH.toFloat() / SIGNATURE_HEIGHT)
            assertNear("signature left", signatureBox.left, blue.left, tolerance)
            assertNear("signature top", signatureBox.top, blue.top, tolerance)
            assertNear("signature right", signatureBox.right, blue.right, tolerance)
            assertNear("signature bottom", signatureBox.bottom, blue.bottom, tolerance)
        } finally {
            page.recycle()
        }
    }

    private class SaveResult(val output: File, val path: SigningStrategyPath?)

    /** The resolve-then-stamp step as `PdfSigningRepository.stampCopy` composes it. */
    private suspend fun save(encrypted: Boolean, stamps: List<PlacedStamp>): SaveResult {
        val resolution = loader.resolve(stamps)
        assertTrue("stamps must resolve, got $resolution", resolution is StampResolution.Ready)
        val sources = (resolution as StampResolution.Ready).stamps
        val source = tempFile("text_src").also {
            writeBlankPdf(it, PDRectangle.A4, pageCount = 1, encrypted = encrypted)
        }
        val output = tempFile("text_out")
        var path: SigningStrategyPath? = null
        signIntoOutputOrDelete(
            output = output,
            overlay = { overlay.sign(source, output, sources) },
            raster = { raster.sign(source, output, sources) },
            onPath = { path = it }
        )
        return SaveResult(output, path)
    }

    private fun expectedBox(page: Bitmap, placement: SignaturePlacement, aspect: Float): Bounds {
        val left = placement.xPercent * page.width
        val top = placement.yPercent * page.height
        val width = placement.widthPercent * page.width
        return Bounds(left, top, left + width, top + width / aspect)
    }

    private fun signatureStamp() = PlacedStamp(StampContent.Signature(SIGNATURE_REF), signature)

    private fun textStamp(line: String, kind: TextStampKind = TextStampKind.Text) =
        PlacedStamp(StampContent.Text(line, kind), text)

    private fun tempFile(prefix: String) =
        File(context.cacheDir, "${prefix}_${System.nanoTime()}.pdf").also(files::add)

    /** Serves one solid blue PNG as the signature, so its pixels are told apart from black text. */
    private class BlueSignatureRepository : SavedSignatureRepository {
        private val png: ByteArray = Bitmap.createBitmap(SIGNATURE_WIDTH, SIGNATURE_HEIGHT, Bitmap.Config.ARGB_8888)
            .let { bitmap ->
                bitmap.eraseColor(Color.rgb(20, 20, 220))
                ByteArrayOutputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    bitmap.recycle()
                    out.toByteArray()
                }
            }

        override val savedSignatureFlow: Flow<SignatureItem?> = flowOf(null)
        override suspend fun getDefaultSignature(): SignatureItem? = null
        override suspend fun loadSignatureBytes(ref: String): ByteArray? = png.takeIf { ref == SIGNATURE_REF }
        override suspend fun saveAsDefault(source: SignatureSource): SignatureItem? = null
        override suspend fun prepareTransient(source: SignatureSource): SignatureItem? = null
        override suspend fun promoteToDefault(transient: SignatureItem): SignatureItem? = null
        override suspend fun deleteDefaultSignature() = Unit
        override suspend fun clearTransient() = Unit
        override suspend fun restoreDefaultIfAbsent(png: ByteArray): SavedSignatureRestoreResult =
            throw UnsupportedOperationException("not part of stamping")
    }

    private companion object {
        const val SIGNATURE_REF = "signature-ref"
        const val SIGNATURE_WIDTH = 300
        const val SIGNATURE_HEIGHT = 100
        const val SIZE_TAG = "TextStampSize"
    }
}
