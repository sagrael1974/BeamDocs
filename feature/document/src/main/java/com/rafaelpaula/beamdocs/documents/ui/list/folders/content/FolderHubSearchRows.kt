package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentListGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.components.spacing
import com.rafaelpaula.beamdocs.documents.ui.list.documentListGapBefore
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DocumentSearchStatus
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSearchEmpty
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSearchHint
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSectionHeader
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

internal fun LazyListScope.searchResultRows(
    folderItems: List<FolderHubItemUiModel>,
    documentItems: List<DocumentListItem>,
    query: String,
    documentSearchStatus: DocumentSearchStatus,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    selectedFolderIds: Set<Long>,
    isSelectionMode: Boolean,
    openSwipeFolderId: Long?,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderSelectionChange: (Long) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit,
    onDocumentAction: (DocumentsAction) -> Unit,
    thumbnails: ThumbnailCallbacks,
    highlightedFolderId: Long?,
    createFolderName: String?,
    onCreateFolderFromSearch: (String) -> Unit,
    showGlobalEmpty: Boolean
) {
    if (folderItems.isNotEmpty()) {
        item(key = "folder_search_folders_header") {
            FolderHubSectionHeader(title = stringResource(R.string.folders_search_folders_section))
        }
        folderRows(
            items = folderItems,
            keyPrefix = "search-folder",
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = {},
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
    if (documentSearchStatus == DocumentSearchStatus.BelowMinimumQueryLength) {
        item(key = "folder_search_one_char_hint") {
            FolderHubSearchHint(text = stringResource(R.string.folders_search_documents_min_length_hint))
        }
    } else {
        if (documentItems.isNotEmpty()) {
            item(key = "folder_search_documents_header") {
                FolderHubSectionHeader(title = stringResource(R.string.folders_search_documents_section))
            }
            itemsIndexed(
                items = documentItems,
                key = { _, item -> "search-${item.key}" },
                contentType = { _, item -> item is DocumentListItem.Header }
            ) { index, item ->
                val gapKind = documentListGapBefore(documentItems.getOrNull(index - 1), item)
                val gap = gapKind.spacing
                if (item is DocumentListItem.Header) {
                    DocumentListGroupHeader(
                        header = item,
                        modifier = Modifier
                            .animateItem()
                            .padding(top = gap)
                    )
                    return@itemsIndexed
                }
                val document = (item as DocumentListItem.Document).document
                HomeDocumentCard(
                    document = document,
                    callbacks = DocumentCardCallbacks(
                        onClick = {
                            onDocumentAction(DocumentsAction.DocumentClick(document))
                        },
                        onLongClick = {},
                        onAction = onDocumentAction,
                        onPressStart = { onDocumentPressStart(document) },
                        thumbnails = thumbnails
                    ),
                    reminder = remindersByDocumentId[document.id],
                    showSeparatorAbove = gapKind == DocumentListGap.BetweenRows,
                    modifier = Modifier
                        .animateItem()
                        .padding(top = gap)
                )
            }
        } else if (documentSearchStatus == DocumentSearchStatus.Searching) {
            item(key = "folder_search_documents_searching") {
                FolderHubSearchHint(text = stringResource(R.string.folders_search_documents_searching))
            }
        }
    }
    if (showGlobalEmpty) {
        item(key = "folder_search_global_empty") {
            FolderHubSearchEmpty(
                query = query,
                createFolderName = createFolderName,
                onCreateFolderClick = {
                    onCreateFolderFromSearch(createFolderName ?: query)
                }
            )
        }
    }
}
