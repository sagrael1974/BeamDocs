package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentDate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem

internal fun List<DocumentItem>.sortedFor(order: SortOrder): List<DocumentItem> = when (order) {
    SortOrder.DATE_DESC -> sortedByDescending { it.createdAt }
    SortOrder.DATE_ASC -> sortedBy { it.createdAt }
    SortOrder.DOCUMENT_DATE_DESC -> sortedByDocumentDate(newestFirst = true)
    SortOrder.DOCUMENT_DATE_ASC -> sortedByDocumentDate(newestFirst = false)
    SortOrder.NAME_ASC -> sortedBy { it.fileName }
    SortOrder.NAME_DESC -> sortedByDescending { it.fileName }
    SortOrder.PAGE_COUNT_DESC -> sortedByDescending { it.pageCount }
}

/**
 * Where the "no document date" header goes in a list already grouped by document date: the first
 * undated document, or null when nothing shown lacks a date or the undated documents shown do not
 * form one trailing block.
 *
 * Reads the list as shown, after filtering, and trusts only that order: a quick filter may re-sort
 * after [sortedFor] (Recent orders by date added), and a header must never sit above a dated
 * document. `formattedDocumentDate` is null exactly when [DocumentDate.parseEpochMillis] rejects
 * the date, which is the predicate [sortedFor] groups by. Whether the list groups by document date
 * at all is [documentListGrouping]'s decision.
 */
internal fun List<DocumentUiModel>.undatedGroupStartIndex(): Int? {
    val start = indexOfFirst { it.formattedDocumentDate == null }
    if (start < 0) return null
    val undatedBlockEndsTheList = (start until size).all { this[it].formattedDocumentDate == null }
    return start.takeIf { undatedBlockEndsTheList }
}

/**
 * Dated documents in the requested direction, then every missing or invalid date in both
 * directions. Equal dates and the undated group read newest added first, then by id, so the
 * result never depends on the order the repository returned.
 */
private fun List<DocumentItem>.sortedByDocumentDate(newestFirst: Boolean): List<DocumentItem> {
    val dated = ArrayList<Pair<Long, DocumentItem>>(size)
    val undated = ArrayList<DocumentItem>()
    forEach { document ->
        val dateMillis = DocumentDate.parseEpochMillis(document.analysisDate)
        if (dateMillis != null) dated += dateMillis to document else undated += document
    }
    val byDate = if (newestFirst) {
        compareByDescending<Pair<Long, DocumentItem>> { it.first }
    } else {
        compareBy { it.first }
    }
    return dated.sortedWith(byDate.thenBy(newestAddedThenId) { it.second }).map { it.second } +
        undated.sortedWith(newestAddedThenId)
}

private val newestAddedThenId: Comparator<DocumentItem> =
    compareByDescending<DocumentItem> { it.createdAt }.thenBy { it.id }
