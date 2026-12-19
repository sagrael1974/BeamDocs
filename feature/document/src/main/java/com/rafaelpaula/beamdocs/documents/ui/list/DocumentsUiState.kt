package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLatestScan
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

sealed class DocumentsUiState {
    data object Loading : DocumentsUiState()
    /** The library holds nothing at all. [identity] as on [Success]. */
    data class Empty(val identity: DocumentsResultIdentity? = null) : DocumentsUiState()
    data class Success(
        val documents: List<DocumentUiModel>,
        val listItems: List<DocumentListItem> = documents.map(DocumentListItem::Document),
        /**
         * [documents] as the search overlay shows them while a query applies: flat, each card with
         * its date (Szukaj in B). Empty without a query; a nested list keeps [listItems].
         */
        val searchResultItems: List<DocumentListItem> = emptyList(),
        val homeViewCounts: HomeViewCounts = HomeViewCounts(),
        val reminderSummary: ReminderSummary? = null,
        val allReminders: List<DocumentReminderUiModel> = emptyList(),
        /**
         * Every document a reminder can point at, keyed by id.
         *
         * The due-date screen renders document cards, and [documents] is filtered
         * by whatever view the user was in before opening it. This map is built
         * from the unfiltered library instead, so a card is available for every
         * reminder regardless of the filter left behind. Only the library stream
         * fills it; the home stream maps a preview slice, where it would be
         * incomplete and unread.
         */
        val reminderDocumentsById: Map<Long, DocumentUiModel> = emptyMap(),
        /** Start's "Ostatni skan" tile; only the home stream fills it, `null` when the library holds no scan. */
        val homeLatestScan: HomeLatestScan? = null,
        /** The query inputs this result was computed from; `null` only outside the streams. */
        val identity: DocumentsResultIdentity? = null,
        /**
         * Where the query matches [documents] (szukaj-b P5), beside them and tagged with the Search
         * they were computed for; `null` without a query. Read them through [searchMatchesFor].
         */
        val searchMatches: DocumentSearchMatches? = null
    ) : DocumentsUiState() {
        /** Redacted: the documents carry titles and recognised text. */
        override fun toString(): String =
            "Success(documents=${documents.size}, searchMatches=${searchMatches != null}, identity=$identity)"
    }
    data class Error(@StringRes val messageRes: Int) : DocumentsUiState()
}

/**
 * The matches a search host may draw for [scope] under the [current] Search: none unless this is a
 * result whose matches were computed for exactly that scope, session and query revision.
 */
fun DocumentsUiState.searchMatchesFor(
    scope: DocumentsResultIdentity?,
    current: DocumentSearchRevision
): Map<Long, DocumentSearchMatch> =
    (this as? DocumentsUiState.Success)?.searchMatches?.forSearch(scope, current).orEmpty()

/** This state with its matches only while [current] is still the Search they were computed for. */
internal fun DocumentsUiState.withSearchMatchesOnlyFor(current: DocumentSearchRevision): DocumentsUiState =
    if (this is DocumentsUiState.Success && searchMatches != null && searchMatches.tag.search != current) {
        copy(searchMatches = null)
    } else {
        this
    }

data class HomeViewCounts(
    val all: Int = 0,
    /** Documents in no folder. On Start it is the whole-library count, not the preview's. */
    val unfiled: Int = 0,
    val recent: Int = 0,
    val thisMonth: Int = 0,
    val receipts: Int = 0,
    val invoices: Int = 0,
    /**
     * Documents of the open folder view ([FolderFilter][com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter]),
     * before the category, the quick filter and the search: a folder's own total, the folder
     * interior hero's count (S3-B3c). Never a fraction of the library.
     */
    val inView: Int = 0
)
