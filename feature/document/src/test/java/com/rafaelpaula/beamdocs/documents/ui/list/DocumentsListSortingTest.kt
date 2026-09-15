package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import java.time.Instant
import java.time.ZoneOffset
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

            assertEquals(4, shown.undatedGroupStartIndex())
            assertEquals(DocumentListItem.UndatedDocumentDateHeader, rows(shown, order)[4])
        }
    }

    @Test
    fun `orders that do not group by document date get no no-document-date header`() {
        val groupingOrders = setOf(SortOrder.DOCUMENT_DATE_DESC, SortOrder.DOCUMENT_DATE_ASC)
        for (order in SortOrder.entries.filterNot { it in groupingOrders }) {
            val shown = documents.sortedFor(order).map(DocumentItem::toUiModel)

            assertEquals(false, rows(shown, order).contains(DocumentListItem.UndatedDocumentDateHeader))
        }
    }

    @Test
    fun `a list with every shown document dated gets no header`() {
        val shown = documents
            .filter { it.id in setOf(1L, 3L, 5L, 6L) }
            .sortedFor(SortOrder.DOCUMENT_DATE_DESC)
            .map(DocumentItem::toUiModel)

        assertNull(shown.undatedGroupStartIndex())
    }

    @Test
    fun `a list with nothing dated puts the header above every card`() {
        val shown = documents
            .filter { it.id in setOf(2L, 4L, 7L) }
            .sortedFor(SortOrder.DOCUMENT_DATE_ASC)
            .map(DocumentItem::toUiModel)

        assertEquals(0, shown.undatedGroupStartIndex())
    }

    @Test
    fun `the Recent view re-sorts by date added, so it gets day headings and never the undated header`() {
        val newestUndated = document(id = 20L, createdAt = 2_000L, analysisDate = null)
        val olderDated = document(id = 21L, createdAt = 1_000L, analysisDate = "2026-03-01")

        for (order in listOf(SortOrder.DOCUMENT_DATE_DESC, SortOrder.DOCUMENT_DATE_ASC)) {
            val shown = applyQuickFilter(
                documents = listOf(newestUndated, olderDated).sortedFor(order).map(DocumentItem::toUiModel),
                filter = QuickFilter.Recent,
                nowMillis = 0L
            )

            val rows = rows(shown, order, QuickFilter.Recent)
            assertEquals(listOf(20L, 21L), rows.documents().map(DocumentUiModel::id))
            assertEquals(false, rows.contains(DocumentListItem.UndatedDocumentDateHeader))
            assertEquals(true, rows.first() is DocumentListItem.DateAddedHeader)
        }
    }

    @Test
    fun `a list whose undated documents are not one trailing block gets no header`() {
        val shown = listOf(
            document(id = 40L, createdAt = 3L, analysisDate = null),
            document(id = 41L, createdAt = 2L, analysisDate = "2026-03-01"),
            document(id = 42L, createdAt = 1L, analysisDate = null)
        ).map(DocumentItem::toUiModel)

        assertNull(shown.undatedGroupStartIndex())
        assertEquals(
            listOf(40L, 41L, 42L).map { "document-$it" },
            rows(shown, SortOrder.DOCUMENT_DATE_DESC).map(DocumentListItem::key)
        )
    }

    private fun rows(
        shown: List<DocumentUiModel>,
        order: SortOrder,
        quickFilter: QuickFilter? = null
    ): List<DocumentListItem> = buildDocumentListItems(
        documents = shown,
        grouping = documentListGrouping(order, quickFilter),
        dateContext = DocumentListDateContext.at(Instant.EPOCH, ZoneOffset.UTC)
    )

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
