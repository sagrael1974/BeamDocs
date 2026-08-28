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
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListPresentation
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
    presentation: DocumentsListPresentation
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (header.visible) {
            DocumentsHeaderToolbar(
                header = header,
                currentFilter = filters.currentFilter,
                activeQuickFilter = filters.quickFilter,
                selectedDocumentCount = documents.size
            )
        }

        DocumentsListSection(
            documents = documents,
            selectedIds = selectedIds,
            filters = filters,
            layout = layout,
            callbacks = callbacks,
            remindersByDocumentId = remindersByDocumentId,
            presentation = presentation,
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
    presentation: DocumentsListPresentation = DocumentsListPresentation(),
    modifier: Modifier = Modifier
) {
    DocumentsList(
        documents = documents,
        selectedIds = selectedIds,
        filters = filters,
        layout = layout,
        callbacks = callbacks,
        remindersByDocumentId = remindersByDocumentId,
        presentation = presentation,
        modifier = modifier
    )
}
