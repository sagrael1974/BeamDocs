package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRowActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRowState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderGroupPositionFor

internal fun LazyListScope.folderRows(
    items: List<FolderHubItemUiModel>,
    keyPrefix: String = "folder",
    showPinnedIndicator: Boolean = true,
    selectedFolderIds: Set<Long>,
    isSelectionMode: Boolean,
    openSwipeFolderId: Long?,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderSelectionChange: (Long) -> Unit,
    highlightedFolderId: Long? = null
) {
    itemsIndexed(
        items = items,
        key = { _, item -> "$keyPrefix-${item.kind.name}-${item.folder?.id ?: 0L}" }
    ) { index, item ->
        val folderId = item.folder?.id
        FolderHubRow(
            state = FolderHubRowState(
                item = item,
                groupPosition = folderGroupPositionFor(index = index, count = items.size),
                selected = folderId != null && folderId in selectedFolderIds,
                highlighted = folderId != null && folderId == highlightedFolderId,
                selectionMode = isSelectionMode,
                swipeOpen = folderId != null && folderId == openSwipeFolderId,
                showPinnedIndicator = showPinnedIndicator
            ),
            actions = FolderHubRowActions(
                onSwipeOpenChange = { isOpen ->
                    if (folderId != null) {
                        onSwipeFolderChange(if (isOpen) folderId else null)
                    }
                },
                onClick = {
                    handleFolderHubItemClick(
                        item = item,
                        isSelectionMode = isSelectionMode,
                        hasOpenSwipe = openSwipeFolderId != null,
                        onSwipeFolderChange = onSwipeFolderChange,
                        onFolderClick = onFolderClick,
                        onSystemUnfiledClick = onSystemUnfiledClick,
                        onFolderSelectionChange = onFolderSelectionChange
                    )
                },
                onLongClick = {
                    onSwipeFolderChange(null)
                    item.folder?.let { folder -> onFolderSelectionChange(folder.id) }
                },
                onOptionsClick = {
                    onSwipeFolderChange(null)
                    item.folder?.let(onFolderOptionsClick)
                }
            )
        )
    }
}

private fun handleFolderHubItemClick(
    item: FolderHubItemUiModel,
    isSelectionMode: Boolean,
    hasOpenSwipe: Boolean,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderSelectionChange: (Long) -> Unit
) {
    if (!isSelectionMode && hasOpenSwipe) {
        onSwipeFolderChange(null)
        return
    }
    item.folder?.let { folder ->
        if (isSelectionMode) {
            onFolderSelectionChange(folder.id)
        } else {
            onFolderClick(folder)
        }
        return
    }
    if (!isSelectionMode && item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
        onSystemUnfiledClick()
    }
}
