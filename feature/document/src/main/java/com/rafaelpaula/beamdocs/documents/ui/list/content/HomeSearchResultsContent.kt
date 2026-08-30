package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsFilterBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineDocumentSearchRow
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeTopBar
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** Home root while an inline search query is active: home header, search field, plain results. */
@Composable
internal fun HomeSearchResultsContent(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    search: InlineSearchBinding,
    filters: DocumentsFilterBinding,
    layout: DocumentsListLayout,
    callbacks: DocumentsListCallbacks,
    importAction: DocumentsImportAction
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = layout.horizontalContentPadding,
                end = layout.horizontalContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            HomeTopBar(
                onSearchClick = search.onOpen,
                selectionCount = selectedIds.size,
                onClearSelection = { callbacks.onAction(DocumentsAction.ClearSelection) },
                showImportAction = selectedIds.isEmpty(),
                importPdfEnabled = importAction.enabled,
                onImportPdfClick = importAction.onClick
            )
            InlineDocumentSearchRow(search = search)
        }
        DocumentsListSection(
            documents = documents,
            selectedIds = selectedIds,
            filters = filters,
            layout = layout,
            callbacks = callbacks,
            remindersByDocumentId = remindersByDocumentId,
            modifier = Modifier.weight(1f)
        )
    }
}
