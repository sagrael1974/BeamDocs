package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.ui.detail.content.DetailSigningPhase
import com.rafaelpaula.beamdocs.documents.ui.detail.content.detailSigningPhase
import com.rafaelpaula.beamdocs.documents.ui.detail.content.signatureSourcesAfterLoad
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A document card menu opens Detail to sign: the viewer starts on the last page,
 * and a document that cannot be signed never offers a signature source.
 */
class DetailSigningEntryTest {

    @Test
    fun `a document opened to be signed starts on its last page`() {
        assertEquals(4, detailEntryPage(opensOnLastPage = true, pageCount = 5))
        assertEquals(0, detailEntryPage(opensOnLastPage = true, pageCount = 1))
        assertEquals(0, detailEntryPage(opensOnLastPage = true, pageCount = 0))
    }

    @Test
    fun `a document opened to read starts on its first page`() {
        assertEquals(0, detailEntryPage(opensOnLastPage = false, pageCount = 5))
    }

    @Test
    fun `the card thumbnail stands in only when signing opens on the page it pictures`() {
        assertEquals("thumb", signingEntryThumbnailUri("thumb", pageCount = 1))
        assertNull(signingEntryThumbnailUri("thumb", pageCount = 3))
        assertNull(signingEntryThumbnailUri("thumb", pageCount = 0))
        assertNull(signingEntryThumbnailUri(null, pageCount = 1))
    }

    @Test
    fun `nothing is decided about the source sheet while the session loads`() {
        assertNull(signatureSourcesAfterLoad(session(isLoading = true)))
    }

    @Test
    fun `the source sheet opens for a signable document without ink`() {
        assertEquals(true, signatureSourcesAfterLoad(session()))
        assertEquals(false, signatureSourcesAfterLoad(session(hasSignature = true)))
    }

    @Test
    fun `a document that cannot be signed gets no source sheet`() {
        val decision = signatureSourcesAfterLoad(session(isUnavailable = true))

        assertFalse("unavailable document opened the source sheet", decision ?: true)
        assertTrue(decision != null)
    }

    @Test
    fun `save and cancel wait until a signature is on the page`() {
        assertEquals(DetailSigningPhase.ChoosingSource, detailSigningPhase(session(isLoading = true)))
        assertEquals(DetailSigningPhase.ChoosingSource, detailSigningPhase(session()))
        assertEquals(DetailSigningPhase.Placing, detailSigningPhase(session(hasSignature = true)))
    }

    @Test
    fun `a document that cannot be signed goes straight to the explanation`() {
        assertEquals(DetailSigningPhase.Unavailable, detailSigningPhase(session(isUnavailable = true)))
    }

    @Test
    fun `a saved signature still loading does not count as placed`() {
        assertEquals(
            DetailSigningPhase.ChoosingSource,
            detailSigningPhase(session(isLoading = true, hasSignature = true))
        )
    }

    private fun session(
        isLoading: Boolean = false,
        hasSignature: Boolean = false,
        isUnavailable: Boolean = false
    ): InPlaceSigningSession = object : InPlaceSigningSession {
        override val isLoading: Boolean = isLoading
        override val hasSignature: Boolean = hasSignature
        override val isUnavailable: Boolean = isUnavailable
        override fun onPageChanged(pageIndex: Int) = Unit
    }
}
