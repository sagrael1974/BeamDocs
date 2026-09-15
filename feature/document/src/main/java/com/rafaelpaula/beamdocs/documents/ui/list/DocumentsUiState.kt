package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

sealed class DocumentsUiState {
    data object Loading : DocumentsUiState()
    data object Empty : DocumentsUiState()
    data class Success(
        val documents: List<DocumentUiModel>,
        val listItems: List<DocumentListItem> = documents.map(DocumentListItem::Document),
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
        val reminderDocumentsById: Map<Long, DocumentUiModel> = emptyMap()
    ) : DocumentsUiState()
    data class Error(@StringRes val messageRes: Int) : DocumentsUiState()
}

data class HomeViewCounts(
    val all: Int = 0,
    val unfiled: Int = 0,
    val recent: Int = 0,
    val thisMonth: Int = 0,
    val receipts: Int = 0,
    val invoices: Int = 0
)
