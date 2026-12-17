package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderSearchShowsNoResults
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardDateText
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentMetaMaxLines
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentPagesAndDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Szukaj in B (P2-AC3, SR-08, SR-09, SR-12): the overlay's rows keep today's order, carry no
 * heading and show the date the list is sorted by; nested lists keep their headings and no date;
 * a no-results block belongs to the query it was computed for.
 */
class SearchResultItemsTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private val context = DocumentListDateContext.at(Instant.parse("2026-12-17T10:00:00Z"), warsaw)

    // Added today / yesterday / earlier this year / an earlier year, with and without a document date.
    private val library = listOf(
        item(1, added = "2026-12-17T08:00:00Z", documentDate = "2026-12-16", name = "Gamma", pages = 2),
        item(2, added = "2026-12-16T09:00:00Z", documentDate = null, name = "Alpha", pages = 5),
        item(3, added = "2026-11-02T09:00:00Z", documentDate = "2025-03-01", name = "Delta", pages = 1),
        item(4, added = "2025-10-21T09:00:00Z", documentDate = "2026-12-17", name = "Beta", pages = 3)
    )

    @Test
    fun `under every sort the overlay keeps the list order, adds no heading and dates each card by its sort`() {
        for (order in SortOrder.entries) {
            val shown = library.sortedFor(order).map { it.toUiModel() }
            val grouped = buildDocumentListItems(shown, documentListGrouping(order, null), context)
            val flat = buildSearchResultItems(shown, documentCardDateSource(order, null), context)

            assertEquals(order.name, grouped.documents().map { it.id }, flat.documents().map { it.id })
            assertTrue(order.name, flat.all { it is DocumentListItem.Document })
            val byDocumentDate = order == SortOrder.DOCUMENT_DATE_DESC || order == SortOrder.DOCUMENT_DATE_ASC
            val expected = mapOf(
                1L to if (byDocumentDate) day("2026-12-16", DocumentListRelativeDay.Yesterday) else
                    day("2026-12-17", DocumentListRelativeDay.Today),
                2L to if (byDocumentDate) null else day("2026-12-16", DocumentListRelativeDay.Yesterday),
                3L to if (byDocumentDate) day("2025-03-01", DocumentListRelativeDay.FullDate) else
                    day("2026-11-02", DocumentListRelativeDay.CurrentYear),
                4L to if (byDocumentDate) day("2026-12-17", DocumentListRelativeDay.Today) else
                    day("2025-10-21", DocumentListRelativeDay.FullDate)
            )
            assertEquals(order.name, expected, flat.associate { row -> (row as DocumentListItem.Document).let { it.document.id to it.cardDate } })
        }
    }

    @Test
    fun `the recent quick filter dates by date added whatever sort is selected`() {
        assertEquals(DocumentCardDateSource.DateAdded, documentCardDateSource(SortOrder.DOCUMENT_DATE_DESC, QuickFilter.Recent))
        assertEquals(DocumentCardDateSource.DocumentDate, documentCardDateSource(SortOrder.DOCUMENT_DATE_ASC, null))
        assertEquals(DocumentCardDateSource.DateAdded, documentCardDateSource(SortOrder.NAME_ASC, null))
    }

    @Test
    fun `west of UTC a document date keeps its own day and the date added reads in the local zone`() {
        val newYork = DocumentListDateContext.at(Instant.parse("2026-12-17T15:00:00Z"), ZoneId.of("America/New_York"))
        // Added at 22:00 on 16 December in New York, already the 17th in UTC.
        val document = item(9, added = "2026-12-17T03:00:00Z", documentDate = "2026-12-17", name = "West", pages = 1)
            .toUiModel()

        assertEquals(
            day("2026-12-17", DocumentListRelativeDay.Today),
            documentCardDateOf(document, DocumentCardDateSource.DocumentDate, newYork)
        )
        assertEquals(
            day("2026-12-16", DocumentListRelativeDay.Yesterday),
            documentCardDateOf(document, DocumentCardDateSource.DateAdded, newYork)
        )
    }

    @Test
    fun `nested lists keep their headings and show no date on a card`() {
        val shown = library.sortedFor(SortOrder.DATE_DESC).map { it.toUiModel() }
        val nested = buildDocumentListItems(shown, documentListGrouping(SortOrder.DATE_DESC, null), context)

        assertTrue(nested.any { it is DocumentListItem.Header })
        assertTrue(nested.filterIsInstance<DocumentListItem.Document>().all { it.cardDate == null })
    }

    @Test
    fun `the card date reads in lower case beside the page count`() {
        val pl = Locale.forLanguageTag("pl-PL")
        assertEquals("dzisiaj", documentCardDateText(day("2026-12-17", DocumentListRelativeDay.Today)!!, pl, "Dzisiaj", "Wczoraj"))
        assertEquals("wczoraj", documentCardDateText(day("2026-12-16", DocumentListRelativeDay.Yesterday)!!, pl, "Dzisiaj", "Wczoraj"))
        assertEquals(
            DocumentDayFormat.formatWithinYear(LocalDate.parse("2026-11-02"), pl),
            documentCardDateText(day("2026-11-02", DocumentListRelativeDay.CurrentYear)!!, pl, "Dzisiaj", "Wczoraj")
        )
        assertEquals("4 str. \u00B7 dzisiaj", documentPagesAndDate("4 str.", "dzisiaj"))
        assertEquals("4 str.", documentPagesAndDate("4 str.", null))
    }

    @Test
    fun `Dokumenty shows no-results only for a completed result of the query in the field`() {
        val noHit = FolderHubSearchUiState(rawQuery = "zzq", documentSearchStatus = DocumentSearchStatus.Completed)

        assertTrue(folderSearchShowsNoResults(noHit, "zzq"))
        // A newer keystroke whose result with hits is still being computed: the old block is gone.
        assertFalse(folderSearchShowsNoResults(noHit, "zzqa"))
        assertFalse(folderSearchShowsNoResults(noHit.copy(documentSearchStatus = DocumentSearchStatus.Searching), "zzq"))
    }

    @Test
    fun `Start shows no-results only for a completed result of the query in the field`() {
        val noHit = DocumentsUiState.Success(documents = emptyList(), identity = identity("zzq"))

        assertTrue(startSearchShowsNoResults(noHit, "zzq"))
        // Between the keystroke and the 300 ms debounce the result still belongs to the old query.
        assertFalse(startSearchShowsNoResults(noHit, "zzqa"))
        assertFalse(startSearchShowsNoResults(DocumentsUiState.Loading, "zzq"))
        assertFalse(startSearchShowsNoResults(DocumentsUiState.Empty(identity("zzq")), "zzq"))
    }

    @Test
    fun `Start's OCR hint follows the results shown, never an older blank-query state`() {
        val waiting = library.map { it.toUiModel().copy(ocrStatus = OcrStatus.PENDING) }
        // The first keystroke, before the debounced result: the state still holds the blank query's documents.
        val blankQueryState = DocumentsUiState.Success(documents = waiting, identity = identity(""))
        assertEquals(emptyList<DocumentUiModel>(), startSearchResultDocuments(blankQueryState))

        val result = buildSearchResultItems(waiting.take(2), documentCardDateSource(SortOrder.DATE_DESC, null), context)
        val searched = DocumentsUiState.Success(documents = waiting, searchResultItems = result, identity = identity("a"))
        assertEquals(waiting.take(2).map { it.id }, startSearchResultDocuments(searched).map { it.id })
    }

    @Test
    fun `an ordinary card keeps one meta line and only a dated search result may wrap`() {
        assertEquals(1, documentMetaMaxLines(null))
        assertEquals(2, documentMetaMaxLines("dzisiaj"))
    }

    private fun identity(query: String) = DocumentsResultIdentity.Library(
        topLevelMode = DocumentsTopLevelMode.Home,
        folder = FolderFilter.All,
        quickFilter = null,
        categoryFilter = null,
        searchQuery = query,
        sortOrder = SortOrder.DATE_DESC
    )

    private fun day(value: String, relative: DocumentListRelativeDay): DocumentCardDate? =
        DocumentCardDate(LocalDate.parse(value), relative)

    private fun item(id: Long, added: String, documentDate: String?, name: String, pages: Int) = DocumentItem(
        id = id,
        fileName = "$name.pdf",
        thumbnailUri = null,
        createdAt = Instant.parse(added).toEpochMilli(),
        pageCount = pages,
        analysisDate = documentDate
    )
}
