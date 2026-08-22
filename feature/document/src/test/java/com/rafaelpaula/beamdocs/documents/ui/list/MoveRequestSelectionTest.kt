package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveRequestSelectionTest {

    private val documents = listOf(
        document(id = 1L, folderId = 10L),
        document(id = 2L, folderId = 10L),
        document(id = 3L, folderId = 20L),
        document(id = 4L, folderId = null)
    )

    @Test
    fun `single move preselects the current folder of the document`() {
        val selection = MoveRequest.Single(documentId = 3L)
            .resolveDialogSelection(documents = documents, selectedIds = emptySet())

        assertTrue(selection.isKnown)
        assertEquals(20L, selection.folderId)
    }

    @Test
    fun `bulk move preselects the shared folder of the selection`() {
        val selection = MoveRequest.Bulk
            .resolveDialogSelection(documents = documents, selectedIds = setOf(1L, 2L))

        assertTrue(selection.isKnown)
        assertEquals(10L, selection.folderId)
    }

    @Test
    fun `bulk move across folders preselects nothing`() {
        val selection = MoveRequest.Bulk
            .resolveDialogSelection(documents = documents, selectedIds = setOf(1L, 3L))

        assertFalse(selection.isKnown)
        assertNull(selection.folderId)
    }

    @Test
    fun `unfiled selection is a known target without a folder`() {
        val selection = MoveRequest.Single(documentId = 4L)
            .resolveDialogSelection(documents = documents, selectedIds = emptySet())

        assertTrue(selection.isKnown)
        assertNull(selection.folderId)
    }

    @Test
    fun `a request for documents that are gone preselects nothing`() {
        val selection = MoveRequest.Single(documentId = 99L)
            .resolveDialogSelection(documents = documents, selectedIds = emptySet())

        assertFalse(selection.isKnown)
        assertNull(selection.folderId)
    }

    private fun document(id: Long, folderId: Long?): DocumentUiModel =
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
            extractedText = null,
            folderId = folderId
        )
}
