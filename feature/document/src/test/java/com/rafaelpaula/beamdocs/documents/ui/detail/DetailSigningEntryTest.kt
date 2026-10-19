package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.ui.detail.content.DetailSigningPhase
import com.rafaelpaula.beamdocs.documents.ui.detail.content.detailSigningPhase
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A document card menu opens Detail to sign: the viewer starts on the last page,
 * and the editor opens on the document, never on a signature source.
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
    fun `a loaded document opens straight into editing, with or without a signature`() {
        assertEquals(DetailSigningPhase.Editing, detailSigningPhase(session()))
    }

    @Test
    fun `the editor waits for the load before it applies`() {
        assertEquals(DetailSigningPhase.Loading, detailSigningPhase(session(isLoading = true)))
    }

    @Test
    fun `a document that cannot be edited goes straight to the explanation`() {
        assertEquals(DetailSigningPhase.Unavailable, detailSigningPhase(session(isUnavailable = true)))
    }

    private fun session(
        isLoading: Boolean = false,
        isUnavailable: Boolean = false
    ): InPlaceSigningSession = object : InPlaceSigningSession {
        override val isLoading: Boolean = isLoading
        override val isUnavailable: Boolean = isUnavailable
        override val canSave: Boolean = false
        override val isSaving: Boolean = false
        override val canAddElement: Boolean = false
        override fun onPageChanged(pageIndex: Int) = Unit
        override val armedTool: SigningAddKind? = null
        override val isEditingText: Boolean = false
        override fun armTool(kind: SigningAddKind) = Unit
        override fun save() = Unit
        override fun close() = Unit
    }
}
