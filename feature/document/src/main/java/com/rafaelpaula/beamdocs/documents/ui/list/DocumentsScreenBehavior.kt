package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineSearchBackHandler
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturnExpiry
import com.rafaelpaula.beamdocs.documents.ui.list.components.inlineSearchBackStep

/** Route-driven side effects of the documents screen: bulk move, filter entry, root reporting and the end of a search's focus return. */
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

    SearchFocusReturnExpiry(state.searchFocusReturn)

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
 * Back behaviour of the documents screen. Every step of an open search or a selection comes from
 * [inlineSearchBackStep]: keyboard, then selection, then close (Rafael, 2026-12-17). The selection
 * handler is registered last and wins while documents are selected, so it asks the same rule with
 * the open search as input; then the drill-down or the route back target. ESC reaches the same
 * handlers through the Back dispatcher.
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

    InlineSearchBackHandler(
        enabled = modes.isSelectionMode,
        open = isSearchOverlayVisible(homeSearch) || isSearchOverlayVisible(folderSearch) || state.isSearchMode,
        onClose = {},
        selected = true,
        onClearSelection = {
            state.moveRequest = null
            binding.callbacks.onAction(DocumentsAction.ClearSelection)
        }
    )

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
