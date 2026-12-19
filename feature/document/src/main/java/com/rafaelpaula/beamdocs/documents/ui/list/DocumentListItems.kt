package com.rafaelpaula.beamdocs.documents.ui.list

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The local calendar day a document list is presented against.
 *
 * It carries no translated label: a heading's key and its relative day are decided here, off the
 * main thread, while the words are resolved at render time so a language change never waits for a
 * new list emission.
 */
data class DocumentListDateContext(
    val today: LocalDate,
    val zoneId: ZoneId
) {
    fun localDayOf(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    companion object {
        fun at(now: Instant, zoneId: ZoneId): DocumentListDateContext =
            DocumentListDateContext(today = now.atZone(zoneId).toLocalDate(), zoneId = zoneId)
    }
}

/** How a date-added heading reads relative to the reference day. There is no "tomorrow". */
enum class DocumentListRelativeDay {
    Today,
    Yesterday,
    /** A day of the reference year, which reads without the year. */
    CurrentYear,
    FullDate
}

/**
 * `Today` only for the reference day and `Yesterday` only for the previous calendar day - not the
 * last 24 hours. Every other day, including a future one, reads as a date: without the year inside
 * the reference year, with it otherwise.
 */
internal fun relativeDayOf(day: LocalDate, today: LocalDate): DocumentListRelativeDay = when (day) {
    today -> DocumentListRelativeDay.Today
    today.minusDays(1) -> DocumentListRelativeDay.Yesterday
    else -> if (day.year == today.year) DocumentListRelativeDay.CurrentYear else DocumentListRelativeDay.FullDate
}

/** Which headings a saved-document list gets. */
internal enum class DocumentListGrouping {
    None,
    DateAdded,
    UndatedDocumentDate
}

/**
 * The one owner of the grouping rule, read from the order the list is actually shown in.
 *
 * `Recent` re-sorts by date added whatever sort is selected (see [applyQuickFilter]), so it groups
 * by day too. Search only filters, so it inherits the grouping of the order it filters.
 */
internal fun documentListGrouping(sortOrder: SortOrder, quickFilter: QuickFilter?): DocumentListGrouping =
    when {
        quickFilter == QuickFilter.Recent -> DocumentListGrouping.DateAdded
        sortOrder == SortOrder.DATE_DESC || sortOrder == SortOrder.DATE_ASC -> DocumentListGrouping.DateAdded
        sortOrder == SortOrder.DOCUMENT_DATE_DESC || sortOrder == SortOrder.DOCUMENT_DATE_ASC ->
            DocumentListGrouping.UndatedDocumentDate
        else -> DocumentListGrouping.None
    }

/** A ready-to-render row of a saved-document list. Keys never contain a translated label. */
sealed interface DocumentListItem {
    val key: String

    sealed interface Header : DocumentListItem

    /**
     * [cardDate] is the date a flat search result shows on its card (Szukaj in B); null on every
     * list that groups under headings.
     */
    data class Document(
        val document: DocumentUiModel,
        val cardDate: DocumentCardDate? = null
    ) : DocumentListItem {
        override val key: String get() = "$DOCUMENT_KEY_PREFIX${document.id}"
    }

    data class DateAddedHeader(
        val day: LocalDate,
        val relativeDay: DocumentListRelativeDay
    ) : Header {
        override val key: String get() = "date-added-$day"
    }

    data object UndatedDocumentDateHeader : Header {
        override val key: String get() = "without-document-date"
    }

    companion object {
        private const val DOCUMENT_KEY_PREFIX = "document-"

        /** The document behind a [Document] row's list key; null for any other key. */
        fun documentIdOf(key: Any): Long? =
            (key as? String)?.removePrefix(DOCUMENT_KEY_PREFIX)?.takeIf { it != key }?.toLongOrNull()
    }
}

/**
 * Turns the final - already sorted, filtered, searched and limited - order into list rows. It adds
 * headings only; it never reorders, drops or adds a document.
 *
 * A date-added heading is emitted only when the shown days run in one direction. Anything else
 * would repeat a day, and so a lazy-list key, which is a crash rather than a wrong heading.
 */
internal fun buildDocumentListItems(
    documents: List<DocumentUiModel>,
    grouping: DocumentListGrouping,
    dateContext: DocumentListDateContext
): List<DocumentListItem> = when (grouping) {
    DocumentListGrouping.None -> documents.map(DocumentListItem::Document)
    DocumentListGrouping.DateAdded ->
        dateAddedItems(documents, dateContext) ?: documents.map(DocumentListItem::Document)
    DocumentListGrouping.UndatedDocumentDate -> undatedDocumentDateItems(documents)
}

private fun dateAddedItems(
    documents: List<DocumentUiModel>,
    dateContext: DocumentListDateContext
): List<DocumentListItem>? {
    val days = documents.map { dateContext.localDayOf(it.createdAtMillis) }
    val pairs = days.zipWithNext()
    val runsOneWay = pairs.all { (earlier, later) -> earlier >= later } ||
        pairs.all { (earlier, later) -> earlier <= later }
    if (!runsOneWay) return null
    return buildList(documents.size + days.size) {
        documents.forEachIndexed { index, document ->
            val day = days[index]
            if (index == 0 || days[index - 1] != day) {
                add(DocumentListItem.DateAddedHeader(day, relativeDayOf(day, dateContext.today)))
            }
            add(DocumentListItem.Document(document))
        }
    }
}

private fun undatedDocumentDateItems(documents: List<DocumentUiModel>): List<DocumentListItem> {
    val undatedStart = documents.undatedGroupStartIndex()
    return buildList(documents.size + 1) {
        documents.forEachIndexed { index, document ->
            if (index == undatedStart) add(DocumentListItem.UndatedDocumentDateHeader)
            add(DocumentListItem.Document(document))
        }
    }
}

/**
 * The first [limit] documents with the headings that introduce them. A heading whose documents all
 * fall past the limit is dropped with them, so a preview never ends on an empty heading.
 */
internal fun List<DocumentListItem>.takeDocuments(limit: Int): List<DocumentListItem> {
    var remaining = limit
    val kept = ArrayList<DocumentListItem>()
    for (item in this) {
        if (remaining == 0) break
        if (item is DocumentListItem.Document) remaining -= 1
        kept += item
    }
    return kept
}

internal fun List<DocumentListItem>.documents(): List<DocumentUiModel> =
    filterIsInstance<DocumentListItem.Document>().map(DocumentListItem.Document::document)

/** The space above a row of a saved-document list, named by what it separates. */
internal enum class DocumentListGap {
    None,
    BetweenRows,
    HeaderToCard,
    BeforeGroup
}

/**
 * The list rhythm: nothing above the first row, a small gap from a heading to its first row, rows
 * of one group directly under each other and a larger gap before the next group's heading.
 */
internal fun documentListGapBefore(previous: DocumentListItem?, current: DocumentListItem): DocumentListGap =
    when {
        previous == null -> DocumentListGap.None
        current is DocumentListItem.Header -> DocumentListGap.BeforeGroup
        previous is DocumentListItem.Header -> DocumentListGap.HeaderToCard
        else -> DocumentListGap.BetweenRows
    }

/**
 * The date on a search result's card: a day and how it reads relative to today. Like a heading it
 * carries no words; they are resolved at render time.
 */
data class DocumentCardDate(
    val day: LocalDate,
    val relativeDay: DocumentListRelativeDay
)

/** Which date a flat search result shows: the one its list is sorted by. */
internal enum class DocumentCardDateSource {
    DateAdded,
    DocumentDate
}

/**
 * The one owner of the card-date rule (Szukaj in B, 2026-12-17): the document date under the two
 * document-date sorts, the date added under every other sort and under the Recent quick filter,
 * which re-sorts by date added. Dokumenty always sorts by date added and asks for [DateAdded].
 */
internal fun documentCardDateSource(sortOrder: SortOrder, quickFilter: QuickFilter?): DocumentCardDateSource =
    if (documentListGrouping(sortOrder, quickFilter) == DocumentListGrouping.UndatedDocumentDate) {
        DocumentCardDateSource.DocumentDate
    } else {
        DocumentCardDateSource.DateAdded
    }

/**
 * The date added is read in the list's local zone; a document date is its own calendar day and is
 * never shifted by a zone. A document without a document date under [DocumentCardDateSource.DocumentDate]
 * shows no date.
 */
internal fun documentCardDateOf(
    document: DocumentUiModel,
    source: DocumentCardDateSource,
    dateContext: DocumentListDateContext
): DocumentCardDate? {
    val day = when (source) {
        DocumentCardDateSource.DateAdded -> dateContext.localDayOf(document.createdAtMillis)
        // The stored value is the start of the document's own day in UTC; a local zone west of UTC
        // would read it as the day before.
        DocumentCardDateSource.DocumentDate -> document.documentDateMillis?.let {
            Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
        }
    } ?: return null
    return DocumentCardDate(day = day, relativeDay = relativeDayOf(day, dateContext.today))
}

/**
 * The rows of the search overlay: flat, in the order given, each card with its date. It never
 * reorders, drops or adds a document and adds no heading.
 */
internal fun buildSearchResultItems(
    documents: List<DocumentUiModel>,
    source: DocumentCardDateSource,
    dateContext: DocumentListDateContext
): List<DocumentListItem> = documents.map { document ->
    DocumentListItem.Document(document, cardDate = documentCardDateOf(document, source, dateContext))
}

/** Documents plus their prepared rows, so Compose never re-derives the grouping rule. */
internal data class DocumentListData(
    val documents: List<DocumentUiModel>,
    val items: List<DocumentListItem>,
    /** Search matches by document id (szukaj-b P5); only a list showing Search results has any. */
    val searchMatches: Map<Long, DocumentSearchMatch> = emptyMap()
) {
    companion object {
        val Empty = DocumentListData(documents = emptyList(), items = emptyList())
    }
}
