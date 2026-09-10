package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentsListSortingTest {
    private val documents = listOf(
        document(id = 1L, createdAt = 300L, analysisDate = "2026-01-01"),
        document(id = 2L, createdAt = 200L, analysisDate = null),
        document(id = 3L, createdAt = 100L, analysisDate = "2026-05-01"),
        document(id = 4L, createdAt = 400L, analysisDate = "invalid"),
        document(id = 6L, createdAt = 500L, analysisDate = "2026-01-01"),
        document(id = 5L, createdAt = 500L, analysisDate = "2026-01-01"),
        document(id = 7L, createdAt = 200L, analysisDate = "2026-02-30")
    )

    @Test
    fun `newest document date first keeps undated documents at the end`() {
        assertEquals(
            listOf(3L, 5L, 6L, 1L, 4L, 2L, 7L),
            documents.sortedFor(SortOrder.DOCUMENT_DATE_DESC).map(DocumentItem::id)
        )
    }

    @Test
    fun `oldest document date first also keeps undated documents at the end`() {
        assertEquals(
            listOf(5L, 6L, 1L, 3L, 4L, 2L, 7L),
            documents.sortedFor(SortOrder.DOCUMENT_DATE_ASC).map(DocumentItem::id)
        )
    }

    @Test
    fun `an undated document never interleaves with dated ones, however recently it was added`() {
        val recentUndated = document(id = 9L, createdAt = Long.MAX_VALUE, analysisDate = null)
        val oldDated = document(id = 8L, createdAt = 1L, analysisDate = "1990-01-01")

        for (order in listOf(SortOrder.DOCUMENT_DATE_DESC, SortOrder.DOCUMENT_DATE_ASC)) {
            assertEquals(
                listOf(8L, 9L),
                listOf(recentUndated, oldDated).sortedFor(order).map(DocumentItem::id)
            )
        }
    }

    @Test
    fun `a malformed or impossible date counts as missing`() {
        val sorted = documents.sortedFor(SortOrder.DOCUMENT_DATE_DESC).map(DocumentItem::id)

        assertEquals(listOf(4L, 2L, 7L), sorted.takeLast(3))
    }

    @Test
    fun `equal document dates fall back to newest added, then to the lower id`() {
        val sorted = documents.sortedFor(SortOrder.DOCUMENT_DATE_DESC).map(DocumentItem::id)

        assertEquals(listOf(5L, 6L, 1L), sorted.subList(1, 4))
    }

    @Test
    fun `the no-document-date header opens the undated group in both directions`() {
        for (order in listOf(SortOrder.DOCUMENT_DATE_DESC, SortOrder.DOCUMENT_DATE_ASC)) {
            val shown = documents.sortedFor(order).map(DocumentItem::toUiModel)

            assertEquals(4, shown.undatedGroupStartIndex(order))
        }
    }

    @Test
    fun `orders that do not group by document date get no header`() {
        val groupingOrders = setOf(SortOrder.DOCUMENT_DATE_DESC, SortOrder.DOCUMENT_DATE_ASC)
        for (order in SortOrder.entries.filterNot { it in groupingOrders }) {
            val shown = documents.sortedFor(order).map(DocumentItem::toUiModel)

            assertNull(shown.undatedGroupStartIndex(order))
        }
    }

    @Test
    fun `a list with every shown document dated gets no header`() {
        val shown = documents
            .filter { it.id in setOf(1L, 3L, 5L, 6L) }
            .sortedFor(SortOrder.DOCUMENT_DATE_DESC)
            .map(DocumentItem::toUiModel)

        assertNull(shown.undatedGroupStartIndex(SortOrder.DOCUMENT_DATE_DESC))
    }

    @Test
    fun `a list with nothing dated puts the header above every card`() {
        val shown = documents
            .filter { it.id in setOf(2L, 4L, 7L) }
            .sortedFor(SortOrder.DOCUMENT_DATE_ASC)
            .map(DocumentItem::toUiModel)

        assertEquals(0, shown.undatedGroupStartIndex(SortOrder.DOCUMENT_DATE_ASC))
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
