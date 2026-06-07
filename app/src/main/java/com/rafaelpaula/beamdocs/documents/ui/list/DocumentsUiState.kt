package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

sealed class DocumentsUiState {
    data object Loading : DocumentsUiState()
    data object Empty : DocumentsUiState()
    data class Success(
        val documents: List<DocumentUiModel>,
        val homeViewCounts: HomeViewCounts = HomeViewCounts(),
        val homeReminders: List<DocumentReminderUiModel> = emptyList(),
        val allReminders: List<DocumentReminderUiModel> = emptyList()
    ) : DocumentsUiState()
    data class Error(@StringRes val messageRes: Int) : DocumentsUiState()
}

data class HomeViewCounts(
    val all: Int = 0,
    val unfiled: Int = 0,
    val toSign: Int = 0,
    val recent: Int = 0,
    val thisMonth: Int = 0,
    val receipts: Int = 0,
    val invoices: Int = 0
)
