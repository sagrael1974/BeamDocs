package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentsListSortingTest {
    @Test
    fun `document date sorting falls back to added timestamp`() {
        val documents = listOf(
            document(id = 1L, createdAt = 300L, analysisDate = "2026-01-01"),
            document(id = 2L, createdAt = 200L, analysisDate = null),
            document(id = 3L, createdAt = 100L, analysisDate = "2026-05-01"),
            document(id = 4L, createdAt = 400L, analysisDate = "invalid")
        )

        assertEquals(
            listOf(3L, 1L, 4L, 2L),
            documents.sortedFor(SortOrder.DOCUMENT_DATE_DESC).map(DocumentItem::id)
        )
        assertEquals(
            listOf(2L, 4L, 1L, 3L),
            documents.sortedFor(SortOrder.DOCUMENT_DATE_ASC).map(DocumentItem::id)
        )
    }

    private fun document(id: Long, createdAt: Long, analysisDate: String?) = DocumentItem(
        id = id,
        fileName = "Document $id.pdf",
        fileUri = "secure/document-$id.bdpdf",
        thumbnailUri = null,
        createdAt = createdAt,
        pageCount = 1,
        analysisDate = analysisDate
    )
}
