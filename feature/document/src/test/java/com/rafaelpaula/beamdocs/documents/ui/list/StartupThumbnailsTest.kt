package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When a card shows its final thumbnail, for the start-up splash. */
class StartupThumbnailsTest {

    private var active = true
    private val thumbnails = StartupThumbnails(isActive = { active })

    @Test
    fun aCardWithoutAThumbnailIsSettledAtOnce() {
        thumbnails.card(documentId = 1L, thumbnailRef = null, thumbnailUri = null)

        assertTrue(thumbnails.allSettled(listOf(1L)))
    }

    @Test
    fun aCardWaitsForItsReadableCopyAndThenForTheImage() {
        thumbnails.card(documentId = 1L, thumbnailRef = "ref", thumbnailUri = null)
        assertFalse("copy not resolved yet", thumbnails.allSettled(listOf(1L)))

        thumbnails.card(documentId = 1L, thumbnailRef = "ref", thumbnailUri = "file:///a")
        assertFalse("image not loaded yet", thumbnails.allSettled(listOf(1L)))

        thumbnails.imageSettled("file:///a")
        assertTrue(thumbnails.allSettled(listOf(1L)))
    }

    @Test
    fun anImageSettledBeforeItsCardReportedStillCounts() {
        thumbnails.imageSettled("file:///a")
        thumbnails.card(documentId = 1L, thumbnailRef = "ref", thumbnailUri = "file:///a")

        assertTrue(thumbnails.allSettled(listOf(1L)))
    }

    @Test
    fun aCardThatNeverReportedIsOpen() {
        thumbnails.card(documentId = 1L, thumbnailRef = null, thumbnailUri = null)

        assertFalse(thumbnails.allSettled(listOf(1L, 2L)))
    }

    @Test
    fun onlyTheCardsAskedAboutCount() {
        thumbnails.card(documentId = 1L, thumbnailRef = null, thumbnailUri = null)
        thumbnails.card(documentId = 9L, thumbnailRef = "offscreen", thumbnailUri = null)

        assertTrue(thumbnails.allSettled(listOf(1L)))
        assertTrue("an empty first screen has nothing to wait for", thumbnails.allSettled(emptyList()))
    }

    @Test
    fun afterTheRevealCardsAreIgnored() {
        thumbnails.card(documentId = 1L, thumbnailRef = "ref", thumbnailUri = "file:///a")
        active = false
        thumbnails.imageSettled("file:///a")
        thumbnails.card(documentId = 2L, thumbnailRef = null, thumbnailUri = null)

        assertFalse(thumbnails.allSettled(listOf(1L)))
        assertFalse(thumbnails.allSettled(listOf(2L)))
    }

    @Test
    fun onlyDocumentRowsHaveADocumentId() {
        val row = DocumentListItem.Document(document(id = 42L))

        assertEquals(42L, DocumentListItem.documentIdOf(row.key))
        assertNull(DocumentListItem.documentIdOf("home-recent-documents-heading"))
        assertNull(DocumentListItem.documentIdOf("date-added-2026-10-12"))
        assertNull(DocumentListItem.documentIdOf(42L))
    }

    private fun document(id: Long): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "Document $id.pdf",
            displayName = "Document $id",
            formattedDate = "today",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/tmp/document_$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        )
}
