package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * All user actions from DocumentsScreen funneled through a single sealed class.
 * Screen emits actions → Route handles them.
 */
sealed class DocumentsAction {
    data object ScanClick : DocumentsAction()
    data class DocumentClick(val id: Long) : DocumentsAction()
    data class DeleteClick(val id: Long) : DocumentsAction()
    data object SettingsClick : DocumentsAction()
    data object RetryClick : DocumentsAction()
    data class ShareClick(val document: DocumentUiModel) : DocumentsAction()
}
