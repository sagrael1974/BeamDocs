package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineSearchBackHandler
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose
import com.rafaelpaula.beamdocs.documents.ui.list.components.inlineSearchBackStep

/** Route-driven side effects of the documents screen: bulk move, filter entry and root reporting. */
@Composable
internal fun DocumentsScreenEffects(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    bulkMoveRequestVersion: Int,
    onHomeEmptyChanged: (Boolean) -> Unit
) {
    LaunchedEffect(bulkMoveRequestVersion) {
        if (bulkMoveRequestVersion > 0) {
            state.moveRequest = MoveRequest.Bulk
        }
    }

    LaunchedEffect(modes.showHomeEmptyWelcome) {
        onHomeEmptyChanged(modes.showHomeEmptyWelcome)
    }

    LaunchedEffect(binding.topLevelMode, modes.showFoldersRoot) {
        if (binding.topLevelMode != DocumentsTopLevelMode.Folders || !modes.showFoldersRoot) {
            state.folderFilterActionAvailable = false
        }
    }
}

/**
 * Back behaviour of the documents screen, in the order the surfaces unwind (later registered wins):
 * selection, then the open search ([inlineSearchBackStep]: keyboard, then close), then the
 * drill-down or the route back target. ESC reaches the same handlers through the Back dispatcher.
 */
@Composable
internal fun DocumentsScreenBackHandlers(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState
) {
    val homeSearch = binding.homeSearchBinding(state)
    InlineSearchBackHandler(
        enabled = modes.isHomeRoot,
        open = isSearchOverlayVisible(homeSearch),
        onClose = { homeSearch.onClose(SearchClose.Return) }
    )

    val folderSearch = binding.folderSearchBinding(state)
    InlineSearchBackHandler(
        enabled = modes.isFoldersRoot,
        open = isSearchOverlayVisible(folderSearch),
        onClose = { folderSearch.onClose(SearchClose.Return) }
    )

    InlineSearchBackHandler(
        enabled = true,
        open = state.isSearchMode,
        onClose = { binding.closeListSearch(state) }
    )

    BackHandler(enabled = modes.isSelectionMode) {
        state.moveRequest = null
        binding.callbacks.onAction(DocumentsAction.ClearSelection)
    }

    BackHandler(
        enabled = !state.isSearchMode &&
            !modes.isSelectionMode &&
            state.moveRequest == null &&
            (modes.hasActiveHomeDrillDown || binding.canNavigateBackFromDocumentList)
    ) {
        binding.onNavigateBack()
    }
}

/** Resets every list filter; the fallback back target when the route has none of its own. */
internal fun clearDocumentListFilters(onAction: (DocumentsAction) -> Unit) {
    onAction(DocumentsAction.SearchQueryChanged(""))
    onAction(DocumentsAction.SetFilter(FolderFilter.All))
    onAction(DocumentsAction.SetCategoryFilter(null))
    onAction(DocumentsAction.SetQuickFilter(null))
}
