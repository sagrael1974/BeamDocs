package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SignedCopyValidationTest {
    private val signature = stamp(StampContent.Signature("ref"), pageIndex = 0)

    @Test
    fun `every stamp inside the document passes`() {
        val stamps = listOf(signature, text(pageIndex = 2), text(pageIndex = 0))
        assertNull(failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `a later stamp past the last page is an invalid placement`() {
        val stamps = listOf(signature, text(pageIndex = 1), text(pageIndex = 3))
        assertEquals(SignedPdfOutcome.InvalidPlacement, failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `a negative page is an invalid placement`() {
        val stamps = listOf(signature, text(pageIndex = -1))
        assertEquals(SignedPdfOutcome.InvalidPlacement, failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `no stamps is an invalid placement`() {
        assertEquals(SignedPdfOutcome.InvalidPlacement, failureFor(pageCount = 3, stamps = emptyList()))
    }

    @Test
    fun `document checks come before stamp checks`() {
        val outOfRange = listOf(stamp(StampContent.Signature("ref"), pageIndex = 99))
        assertEquals(SignedPdfOutcome.UnreadablePdf, failureFor(pageCount = 0, stamps = outOfRange))
        assertEquals(
            SignedPdfOutcome.TooManyPages,
            failureFor(pageCount = PdfProcessingPolicy.MAX_SIGNING_PAGES + 1, stamps = outOfRange)
        )
    }

    @Test
    fun `a file over the size limit is too large before its pages are read`() {
        var pagesRead = false
        val outcome = SignedCopyValidation.failureFor(PdfProcessingPolicy.MAX_PDF_FILE_BYTES + 1, null, listOf(signature)) {
            pagesRead = true
            3
        }
        assertEquals(SignedPdfOutcome.TooLarge, outcome)
        assertFalse(pagesRead)
        assertNull(failureFor(pageCount = 3, stamps = listOf(signature), fileBytes = PdfProcessingPolicy.MAX_PDF_FILE_BYTES))
        assertEquals(
            SignedPdfOutcome.TooLarge,
            failureFor(pageCount = 3, stamps = emptyList(), layout = moved(3), fileBytes = PdfProcessingPolicy.MAX_PDF_FILE_BYTES + 1)
        )
    }

    @Test
    fun `a layout without stamps is a save up to the document page limit`() {
        val max = PdfProcessingPolicy.MAX_PDF_PAGES
        assertNull(failureFor(pageCount = max, stamps = emptyList(), layout = moved(max)))
        assertEquals(SignedPdfOutcome.TooManyPages, failureFor(pageCount = max + 1, stamps = emptyList(), layout = moved(max + 1)))
    }

    @Test
    fun `a layout with stamps keeps the signing page limit`() {
        val max = PdfProcessingPolicy.MAX_SIGNING_PAGES
        assertNull(failureFor(pageCount = max, stamps = listOf(signature), layout = moved(max)))
        assertEquals(SignedPdfOutcome.TooManyPages, failureFor(pageCount = max + 1, stamps = listOf(signature), layout = moved(max + 1)))
    }

    @Test
    fun `a layout for another page count than the opened source is refused`() {
        assertEquals(SignedPdfOutcome.UnreadablePdf, failureFor(pageCount = 3, stamps = emptyList(), layout = moved(2)))
        assertEquals(SignedPdfOutcome.UnreadablePdf, failureFor(pageCount = 2, stamps = listOf(signature), layout = moved(3)))
    }

    private fun failureFor(
        pageCount: Int,
        stamps: List<PlacedStamp>,
        layout: PageLayout? = null,
        fileBytes: Long = 1024
    ): SignedPdfOutcome? = SignedCopyValidation.failureFor(fileBytes, layout, stamps) { pageCount }

    /** The last page moved to the front. */
    private fun moved(pageCount: Int): PageLayout =
        requireNotNull(PageLayout.of(listOf(pageCount - 1) + (0 until pageCount - 1), List(pageCount) { 0 }))

    private fun text(pageIndex: Int) = stamp(StampContent.Text("x", TextStampKind.Text), pageIndex)

    private fun stamp(content: StampContent, pageIndex: Int) = PlacedStamp(
        content,
        SignaturePlacement(pageIndex = pageIndex, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f)
    )
}
