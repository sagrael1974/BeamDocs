package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemKind
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRootGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRowActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRowState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderGroupPositionFor
import com.rafaelpaula.beamdocs.documents.ui.list.folders.splitPinnedFolderSections

internal fun LazyListScope.folderRootRows(
    items: List<FolderHubItemUiModel>,
    usePinnedSections: Boolean,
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
    val sections = splitPinnedFolderSections(items)
    if (!usePinnedSections || !sections.hasBothGroups) {
        folderRows(
            items = items,
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
        return
    }

    val pinnedItems = sections.pinnedItems
    val regularItems = sections.regularItems
    if (pinnedItems.isNotEmpty()) {
        item(key = "folder_section_pinned") {
            FolderHubRootGroupHeader(title = stringResource(R.string.folders_section_pinned))
        }
        folderRows(
            items = pinnedItems,
            keyPrefix = "pinned-folder",
            showPinnedIndicator = false,
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
    if (regularItems.isNotEmpty()) {
        if (pinnedItems.isNotEmpty()) {
            item(key = "folder_section_other") {
                FolderHubRootGroupHeader(
                    title = stringResource(R.string.folders_section_other),
                    topPadding = BeamUi.space12
                )
            }
        }
        folderRows(
            items = regularItems,
            keyPrefix = "regular-folder",
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
}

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
