package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListHeaderBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsHeaderToolbar
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsList
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** The plain document list, optionally preceded by the sort/filter header toolbar. */
@Composable
internal fun DocumentListSurface(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    header: DocumentsListHeaderBinding,
    showNextStepHint: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (header.visible) {
            DocumentsHeaderToolbar(
                sortOrder = header.sortOrder,
                currentFilter = filters.currentFilter,
                activeQuickFilter = filters.quickFilter,
                selectedDocumentCount = documents.size,
                counts = header.counts,
                folders = header.folders,
                onSortClick = header.onSortClick,
                showOverflowMenu = header.showOverflowMenu,
                importPdfEnabled = header.importAction.enabled,
                onImportPdfClick = header.importAction.onClick,
                enabled = header.enabled
            )
        }

        DocumentsListSection(
            documents = documents,
            selectedIds = selectedIds,
            filters = filters,
            layout = layout,
            callbacks = callbacks,
            remindersByDocumentId = remindersByDocumentId,
            showNextStepHint = showNextStepHint,
            modifier = Modifier.weight(1f)
        )
    }
}

/** The shared list body without any header, used by every document surface. */
@Composable
internal fun DocumentsListSection(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel> = emptyMap(),
    showNextStepHint: Boolean = false,
    modifier: Modifier = Modifier
) {
    DocumentsList(
        documents = documents,
        selectedIds = selectedIds,
        remindersByDocumentId = remindersByDocumentId,
        searchQuery = filters.searchQuery,
        documentListFilter = filters.documentListFilter,
        currentFilter = filters.currentFilter,
        quickFilter = filters.quickFilter,
        hasActiveViewFilter = filters.hasActiveViewFilter,
        onAction = callbacks.onAction,
        onDocumentPressStart = callbacks.onDocumentPressStart,
        onRequestThumbnail = callbacks.onRequestThumbnail,
        showNextStepHint = showNextStepHint,
        listState = layout.listState,
        bottomContentPadding = layout.bottomContentPadding,
        horizontalContentPadding = layout.horizontalContentPadding,
        onDocumentMenuExpandedChange = callbacks.onDocumentMenuExpandedChange,
        modifier = modifier
    )
}
