package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.Dispatchers

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

/**
 * Overlay signing must keep the document's text layer — the whole reason for S5. Builds a
 * native (text) PDF with pdfbox, signs page 2, and asserts the text on the *unsigned*
 * page 1 is still extractable and identical. Runs on device because tom-roush pdfbox is an
 * Android library.
 */
@RunWith(AndroidJUnit4::class)
class OverlayTextLayerTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val marker = "BEAMDOCS_TEXT_LAYER_OK"

    @Before
    fun setUp() {
        PDFBoxResourceLoader.init(context)
    }

    @Test
    fun overlay_preserves_text_layer_on_unsigned_page() = runBlocking {
        val source = File(context.cacheDir, "overlay_src_${System.nanoTime()}.pdf")
        val output = File(context.cacheDir, "overlay_out_${System.nanoTime()}.pdf")
        try {
            writeTwoPageTextPdf(source)

            val strategy = OverlaySigningStrategy(PdfBoxInitializer(context, PrivacyLogger()), testDispatchers)
            // Sign the SECOND page, leaving page 1's text untouched.
            val placement = SignaturePlacement(pageIndex = 1, xPercent = 0.3f, yPercent = 0.6f, widthPercent = 0.3f)

            strategy.sign(source, output, listOf(StampSource(placement) { solidSignatureBitmap() }))

            PDDocument.load(output).use { signed ->
                assertEquals(2, signed.numberOfPages)
                val stripper = PDFTextStripper().apply {
                    startPage = 1
                    endPage = 1
                }
                val text = stripper.getText(signed)
                assertTrue(
                    "expected the unsigned page to still contain \"$marker\", got: $text",
                    text.contains(marker)
                )
            }
        } finally {
            source.delete()
            output.delete()
        }
    }

    @Test
    fun overlay_signs_a_rotated_page_and_keeps_the_text_layer() = runBlocking {
        val source = File(context.cacheDir, "rot_src_${System.nanoTime()}.pdf")
        val output = File(context.cacheDir, "rot_out_${System.nanoTime()}.pdf")
        try {
            writeTwoPageTextPdf(source, signedPageRotation = 90)

            val strategy = OverlaySigningStrategy(PdfBoxInitializer(context, PrivacyLogger()), testDispatchers)
            val placement = SignaturePlacement(pageIndex = 1, xPercent = 0.3f, yPercent = 0.6f, widthPercent = 0.3f)

            // The rotated-page transform path must produce a valid PDF (no crash)...
            strategy.sign(source, output, listOf(StampSource(placement) { solidSignatureBitmap() }))

            PDDocument.load(output).use { signed ->
                assertEquals(2, signed.numberOfPages)
                assertEquals(90, signed.getPage(1).rotation)
                // ...and the unsigned page's text is still intact.
                val stripper = PDFTextStripper().apply { startPage = 1; endPage = 1 }
                assertTrue(stripper.getText(signed).contains(marker))
            }
        } finally {
            source.delete()
            output.delete()
        }
    }

    private fun writeTwoPageTextPdf(target: File, signedPageRotation: Int = 0) {
        PDDocument().use { document ->
            val textPage = PDPage(PDRectangle.A4)
            document.addPage(textPage)
            PDPageContentStream(document, textPage).use { cs ->
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA, 14f)
                cs.newLineAtOffset(72f, 700f)
                cs.showText(marker)
                cs.endText()
            }
            val signedPage = PDPage(PDRectangle.A4)
            signedPage.rotation = signedPageRotation
            document.addPage(signedPage)
            document.save(target)
        }
    }

    private fun solidSignatureBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.argb(255, 20, 20, 20))
        return bitmap
    }
}
