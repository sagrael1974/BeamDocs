package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignedCopyValidationTest {
    private val signature = stamp(StampContent.Signature("ref"), pageIndex = 0)

    @Test
    fun `every stamp inside the document passes`() {
        val stamps = listOf(signature, text(pageIndex = 2), text(pageIndex = 0))
        assertNull(SignedCopyValidation.failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `a later stamp past the last page is an invalid placement`() {
        val stamps = listOf(signature, text(pageIndex = 1), text(pageIndex = 3))
        assertEquals(SignedPdfOutcome.InvalidPlacement, SignedCopyValidation.failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `a negative page is an invalid placement`() {
        val stamps = listOf(signature, text(pageIndex = -1))
        assertEquals(SignedPdfOutcome.InvalidPlacement, SignedCopyValidation.failureFor(pageCount = 3, stamps = stamps))
    }

    @Test
    fun `no stamps is an invalid placement`() {
        assertEquals(SignedPdfOutcome.InvalidPlacement, SignedCopyValidation.failureFor(pageCount = 3, stamps = emptyList()))
    }

    @Test
    fun `document checks come before stamp checks`() {
        val outOfRange = listOf(stamp(StampContent.Signature("ref"), pageIndex = 99))
        assertEquals(SignedPdfOutcome.UnreadablePdf, SignedCopyValidation.failureFor(pageCount = 0, stamps = outOfRange))
        assertEquals(
            SignedPdfOutcome.TooManyPages,
            SignedCopyValidation.failureFor(pageCount = PdfProcessingPolicy.MAX_SIGNING_PAGES + 1, stamps = outOfRange)
        )
    }

    private fun text(pageIndex: Int) = stamp(StampContent.Text("x", TextStampKind.Text), pageIndex)

    private fun stamp(content: StampContent, pageIndex: Int) = PlacedStamp(
        content,
        SignaturePlacement(pageIndex = pageIndex, xPercent = 0.1f, yPercent = 0.1f, widthPercent = 0.2f)
    )
}
