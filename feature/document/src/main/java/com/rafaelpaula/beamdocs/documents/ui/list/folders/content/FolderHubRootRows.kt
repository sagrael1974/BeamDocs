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
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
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
                highlighted = folderId != null && folderId == highlightedFolderId,
                showPinnedIndicator = showPinnedIndicator
            ),
            actions = FolderHubRowActions(
                onClick = {
                    handleFolderHubItemClick(
                        item = item,
                        onFolderClick = onFolderClick,
                        onSystemUnfiledClick = onSystemUnfiledClick
                    )
                },
                onOptionsClick = { item.folder?.let(onFolderOptionsClick) }
            )
        )
    }
}

private fun handleFolderHubItemClick(
    item: FolderHubItemUiModel,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit
) {
    item.folder?.let { folder ->
        onFolderClick(folder)
        return
    }
    if (item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
        onSystemUnfiledClick()
    }
}
