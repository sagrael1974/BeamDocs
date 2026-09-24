package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class DocumentListItemsTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private val context = DocumentListDateContext.at(Instant.parse("2026-09-15T10:00:00Z"), warsaw)

    @Test
    fun `an empty list has no rows in any grouping`() {
        for (grouping in DocumentListGrouping.entries) {
            assertEquals(emptyList<DocumentListItem>(), buildDocumentListItems(emptyList(), grouping, context))
        }
    }

    @Test
    fun `one document gets exactly one heading`() {
        assertEquals(
            listOf("date-added-2026-09-15", "document-1"),
            keys(listOf(document(1, "2026-09-15T08:00:00Z")), DocumentListGrouping.DateAdded)
        )
    }

    @Test
    fun `documents of one local day share a heading and the next day opens its own`() {
        val documents = listOf(
            document(1, "2026-09-15T09:00:00Z"),
            // 00:30 on 15 September in Warsaw, although still the 14th in UTC.
            document(2, "2026-09-14T22:30:00Z"),
            // 23:30 on 14 September in Warsaw.
            document(3, "2026-09-14T21:30:00Z")
        )

        assertEquals(
            listOf("date-added-2026-09-15", "document-1", "document-2", "date-added-2026-09-14", "document-3"),
            keys(documents, DocumentListGrouping.DateAdded)
        )
    }

    @Test
    fun `oldest first opens with the oldest day and keeps equal timestamps in the given order`() {
        val documents = listOf(
            document(5, "2026-09-13T08:00:00Z"),
            document(6, "2026-09-13T08:00:00Z"),
            document(7, "2026-09-15T08:00:00Z")
        )

        assertEquals(
            listOf("date-added-2026-09-13", "document-5", "document-6", "date-added-2026-09-15", "document-7"),
            keys(documents, DocumentListGrouping.DateAdded)
        )
    }

    @Test
    fun `grouping never reorders, drops or adds a document`() {
        val start = Instant.parse("2026-09-15T10:00:00Z")
        val newestFirst = (1L..40L).map { id -> document(id, start.minusSeconds(id * 20_000L)) }
        val oldestFirst = newestFirst.reversed()

        for (documents in listOf(newestFirst, oldestFirst)) {
            for (grouping in DocumentListGrouping.entries) {
                val rows = buildDocumentListItems(documents, grouping, context)
                assertEquals(documents.map { it.id }, rows.documents().map { it.id })
                assertEquals(rows.size, rows.map(DocumentListItem::key).toSet().size)
            }
        }
    }

    @Test
    fun `days that do not run in one direction get no day headings rather than a repeated key`() {
        val documents = listOf(
            document(1, "2026-09-15T09:00:00Z"),
            document(2, "2026-09-13T09:00:00Z"),
            document(3, "2026-09-15T08:00:00Z")
        )

        assertEquals(
            listOf("document-1", "document-2", "document-3"),
            keys(documents, DocumentListGrouping.DateAdded)
        )
    }

    @Test
    fun `filtering before grouping leaves no heading without documents`() {
        val library = listOf(
            document(1, "2026-09-15T09:00:00Z"),
            document(2, "2026-09-14T09:00:00Z"),
            document(3, "2026-09-13T09:00:00Z")
        )
        val searchResults = library.filterNot { it.id == 2L }

        assertEquals(
            listOf("date-added-2026-09-15", "document-1", "date-added-2026-09-13", "document-3"),
            keys(searchResults, DocumentListGrouping.DateAdded)
        )
    }

    @Test
    fun `recent keeps its limit and groups by date added under a name sort`() {
        val start = Instant.parse("2026-09-15T10:00:00Z")
        val library = (1L..14L).map { id -> document(id, start.minusSeconds(id * 30_000L), name = "Z-$id") }
        val shown = applyQuickFilter(
            documents = library.sortedBy { it.fileName },
            filter = QuickFilter.Recent,
            nowMillis = start.toEpochMilli()
        )

        val rows = buildDocumentListItems(
            documents = shown,
            grouping = documentListGrouping(SortOrder.NAME_ASC, QuickFilter.Recent),
            dateContext = context
        )

        assertEquals((1L..RECENT_LIMIT.toLong()).toList(), rows.documents().map { it.id })
        assertTrue(rows.first() is DocumentListItem.DateAddedHeader)
    }

    @Test
    fun `recent groups by date added whatever sort is selected`() {
        for (order in SortOrder.entries) {
            assertEquals(DocumentListGrouping.DateAdded, documentListGrouping(order, QuickFilter.Recent))
        }
    }

    @Test
    fun `only date-added orders get day headings and only document-date orders keep the undated heading`() {
        val otherFilters = listOf(null, QuickFilter.Unfiled, QuickFilter.ThisMonth, QuickFilter.Receipts, QuickFilter.Invoices)
        for (filter in otherFilters) {
            assertEquals(DocumentListGrouping.DateAdded, documentListGrouping(SortOrder.DATE_DESC, filter))
            assertEquals(DocumentListGrouping.DateAdded, documentListGrouping(SortOrder.DATE_ASC, filter))
            assertEquals(DocumentListGrouping.UndatedDocumentDate, documentListGrouping(SortOrder.DOCUMENT_DATE_DESC, filter))
            assertEquals(DocumentListGrouping.UndatedDocumentDate, documentListGrouping(SortOrder.DOCUMENT_DATE_ASC, filter))
            assertEquals(DocumentListGrouping.None, documentListGrouping(SortOrder.NAME_ASC, filter))
            assertEquals(DocumentListGrouping.None, documentListGrouping(SortOrder.NAME_DESC, filter))
            assertEquals(DocumentListGrouping.None, documentListGrouping(SortOrder.PAGE_COUNT_DESC, filter))
        }
    }

    @Test
    fun `document-date ordering keeps the undated heading and adds no day heading`() {
        val documents = listOf(
            document(1, "2026-09-15T09:00:00Z", formattedDocumentDate = "15. Sep 2026"),
            document(2, "2026-09-14T09:00:00Z", formattedDocumentDate = null)
        )

        assertEquals(
            listOf("document-1", "without-document-date", "document-2"),
            keys(documents, DocumentListGrouping.UndatedDocumentDate)
        )
    }

    @Test
    fun `document-date ordering with every document dated has no heading`() {
        val documents = listOf(
            document(1, "2026-09-15T09:00:00Z", formattedDocumentDate = "15. Sep 2026"),
            document(2, "2026-09-14T09:00:00Z", formattedDocumentDate = "1. Jan 2026")
        )

        assertEquals(listOf("document-1", "document-2"), keys(documents, DocumentListGrouping.UndatedDocumentDate))
    }

    @Test
    fun `the heading day is the day added, never the document date`() {
        val documents = listOf(
            document(1, "2026-09-15T09:00:00Z", formattedDocumentDate = "1. Jan 2020")
        )

        val header = buildDocumentListItems(documents, DocumentListGrouping.DateAdded, context).first()

        assertEquals(DocumentListItem.DateAddedHeader(LocalDate.of(2026, 9, 15), DocumentListRelativeDay.Today), header)
    }

    @Test
    fun `today and yesterday are calendar days and future days read as a date`() {
        val today = LocalDate.of(2026, 9, 15)

        assertEquals(DocumentListRelativeDay.Today, relativeDayOf(today, today))
        assertEquals(DocumentListRelativeDay.Yesterday, relativeDayOf(today.minusDays(1), today))
        assertEquals(DocumentListRelativeDay.CurrentYear, relativeDayOf(today.minusDays(2), today))
        assertEquals(DocumentListRelativeDay.CurrentYear, relativeDayOf(today.plusDays(1), today))
    }

    @Test
    fun `only a day of another year keeps its year`() {
        val today = LocalDate.of(2026, 1, 2)

        assertEquals(DocumentListRelativeDay.CurrentYear, relativeDayOf(LocalDate.of(2026, 12, 31), today))
        assertEquals(DocumentListRelativeDay.FullDate, relativeDayOf(LocalDate.of(2025, 12, 30), today))
        assertEquals(DocumentListRelativeDay.FullDate, relativeDayOf(LocalDate.of(2027, 1, 2), today))
    }

    @Test
    fun `yesterday means the previous calendar day, not the last 24 hours`() {
        // 00:30 on 15 September in Warsaw.
        val justAfterMidnight = DocumentListDateContext.at(Instant.parse("2026-09-14T22:30:00Z"), warsaw)

        assertEquals(
            listOf(DocumentListRelativeDay.Today, DocumentListRelativeDay.Yesterday, DocumentListRelativeDay.CurrentYear),
            listOf(
                // One hour ago, but today.
                "2026-09-14T22:00:00Z",
                // Two hours ago and already yesterday.
                "2026-09-14T20:30:00Z",
                // Twenty-five hours ago: two calendar days back.
                "2026-09-13T21:30:00Z"
            ).map { createdAt ->
                relativeDayOf(justAfterMidnight.localDayOf(Instant.parse(createdAt).toEpochMilli()), justAfterMidnight.today)
            }
        )
    }

    @Test
    fun `yesterday crosses month, year and leap-day boundaries`() {
        assertEquals(DocumentListRelativeDay.Yesterday, relativeDayOf(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 1)))
        assertEquals(DocumentListRelativeDay.Yesterday, relativeDayOf(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)))
        assertEquals(DocumentListRelativeDay.Yesterday, relativeDayOf(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 1)))
        assertEquals(DocumentListRelativeDay.CurrentYear, relativeDayOf(LocalDate.of(2028, 2, 28), LocalDate.of(2028, 3, 1)))
    }

    @Test
    fun `local days stay correct across both daylight-saving changes`() {
        val autumn = DocumentListDateContext.at(Instant.parse("2026-10-25T12:00:00Z"), warsaw)
        val autumnDocuments = listOf(
            // 00:30 CEST on 25 October, the 25-hour day.
            document(1, "2026-10-24T22:30:00Z"),
            // 23:30 CEST on 24 October.
            document(2, "2026-10-24T21:30:00Z")
        )
        assertEquals(
            listOf("date-added-2026-10-25", "document-1", "date-added-2026-10-24", "document-2"),
            keys(autumnDocuments, DocumentListGrouping.DateAdded, autumn)
        )

        val spring = DocumentListDateContext.at(Instant.parse("2026-03-29T12:00:00Z"), warsaw)
        val springDocuments = listOf(
            // 03:30 CEST on 29 March, after the skipped hour.
            document(3, "2026-03-29T01:30:00Z"),
            // 00:30 CET on 29 March.
            document(4, "2026-03-28T23:30:00Z"),
            // 23:30 CET on 28 March.
            document(5, "2026-03-28T22:30:00Z")
        )
        assertEquals(
            listOf("date-added-2026-03-29", "document-3", "document-4", "date-added-2026-03-28", "document-5"),
            keys(springDocuments, DocumentListGrouping.DateAdded, spring)
        )
    }

    @Test
    fun `a zone change can move a document to another local day`() {
        val documents = listOf(document(1, "2026-09-14T23:30:00Z"))
        val utc = DocumentListDateContext.at(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)

        assertEquals("date-added-2026-09-15", keys(documents, DocumentListGrouping.DateAdded, context).first())
        assertEquals("date-added-2026-09-14", keys(documents, DocumentListGrouping.DateAdded, utc).first())
    }

    @Test
    fun `a new reference day changes the relative day but keeps the heading key`() {
        val documents = listOf(document(1, "2026-09-15T08:00:00Z"))
        val nextDay = context.copy(today = context.today.plusDays(1))

        val before = buildDocumentListItems(documents, DocumentListGrouping.DateAdded, context).first()
            as DocumentListItem.DateAddedHeader
        val after = buildDocumentListItems(documents, DocumentListGrouping.DateAdded, nextDay).first()
            as DocumentListItem.DateAddedHeader

        assertEquals(before.key, after.key)
        assertEquals(DocumentListRelativeDay.Today, before.relativeDay)
        assertEquals(DocumentListRelativeDay.Yesterday, after.relativeDay)
    }

    @Test
    fun `full-date labels follow the locale they are rendered with`() {
        val day = LocalDate.of(2026, 9, 13)

        assertEquals("13. Sep 2026", DocumentDayFormat.format(day, Locale.US))
        assertEquals("13. wrz 2026", DocumentDayFormat.format(day, Locale.forLanguageTag("pl-PL")))
        assertEquals("13. Sept.", DocumentDayFormat.formatWithinYear(day, Locale.GERMANY))
        assertEquals("13. wrz", DocumentDayFormat.formatWithinYear(day, Locale.forLanguageTag("pl-PL")))
    }

    @Test
    fun `a preview limit keeps only the headings of the documents it keeps`() {
        val rows = buildDocumentListItems(
            documents = listOf(
                document(1, "2026-09-15T09:00:00Z"),
                document(2, "2026-09-15T08:00:00Z"),
                document(3, "2026-09-14T09:00:00Z")
            ),
            grouping = DocumentListGrouping.DateAdded,
            dateContext = context
        )

        assertEquals(emptyList<String>(), rows.takeDocuments(0).map(DocumentListItem::key))
        assertEquals(
            listOf("date-added-2026-09-15", "document-1", "document-2"),
            rows.takeDocuments(2).map(DocumentListItem::key)
        )
        assertEquals(rows, rows.takeDocuments(3))
        assertEquals(rows, rows.takeDocuments(10))
    }

    @Test
    fun `the list rhythm separates cards, headings and groups`() {
        val rows = buildDocumentListItems(
            documents = listOf(
                document(1, "2026-09-15T09:00:00Z"),
                document(2, "2026-09-15T08:00:00Z"),
                document(3, "2026-09-14T09:00:00Z")
            ),
            grouping = DocumentListGrouping.DateAdded,
            dateContext = context
        )

        assertEquals(
            listOf(
                DocumentListGap.None,
                DocumentListGap.HeaderToCard,
                DocumentListGap.BetweenRows,
                DocumentListGap.BeforeGroup,
                DocumentListGap.HeaderToCard
            ),
            rows.mapIndexed { index, row -> documentListGapBefore(rows.getOrNull(index - 1), row) }
        )
    }

    private fun keys(
        documents: List<DocumentUiModel>,
        grouping: DocumentListGrouping,
        dateContext: DocumentListDateContext = context
    ): List<String> = buildDocumentListItems(documents, grouping, dateContext).map(DocumentListItem::key)

    private fun document(
        id: Long,
        createdAt: String,
        formattedDocumentDate: String? = null
    ): DocumentUiModel = document(id, Instant.parse(createdAt)).copy(formattedDocumentDate = formattedDocumentDate)

    private fun document(id: Long, createdAt: Instant, name: String = "Document $id"): DocumentUiModel =
        DocumentItem(
            id = id,
            fileName = "$name.pdf",
            fileUri = "secure/document-$id.bdpdf",
            thumbnailUri = null,
            createdAt = createdAt.toEpochMilli(),
            pageCount = 1,
            analysisDate = null
        ).toUiModel()
}
