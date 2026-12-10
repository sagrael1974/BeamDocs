package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyListScope
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSelectionBar

internal fun LazyListScope.folderSelectionBarSection(
    visible: Boolean,
    selectedCount: Int,
    totalCount: Int,
    selectedSingleFolder: FolderItem?,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOptionsClick: (FolderItem) -> Unit
) {
    item(key = "folder_selection_bar") {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = BeamMotion.fast()) +
                expandVertically(animationSpec = BeamMotion.fast()),
            exit = fadeOut(animationSpec = BeamMotion.fast()) +
                shrinkVertically(animationSpec = BeamMotion.fast())
        ) {
            FolderHubSelectionBar(
                selectedCount = selectedCount,
                totalCount = totalCount,
                selectedSingleFolder = selectedSingleFolder,
                onSelectAll = onSelectAll,
                onClearSelection = onClearSelection,
                onOptionsClick = onOptionsClick
            )
        }
    }
}
