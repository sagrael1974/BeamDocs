package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFocusManager
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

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

    LaunchedEffect(binding.filters.documentListFilter) {
        if (binding.filters.documentListFilter != null) {
            state.isSearchMode = false
        }
    }

    LaunchedEffect(modes.showHomeEmptyWelcome) {
        onHomeEmptyChanged(modes.showHomeEmptyWelcome)
    }

    LaunchedEffect(binding.topLevelMode, modes.showFoldersRoot) {
        if (binding.topLevelMode != DocumentsTopLevelMode.Folders || !modes.showFoldersRoot) {
            binding.onFoldersRootWithoutCustomFoldersVisibleChanged(false)
            state.folderFilterActionAvailable = false
        }
    }
}

/**
 * Back behaviour of the documents screen, in the order the surfaces unwind: search focus, search
 * field, search mode, selection, then the drill-down or the route back target.
 */
@Composable
internal fun DocumentsScreenBackHandlers(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState
) {
    val focusManager = LocalFocusManager.current
    val searchQuery = binding.filters.searchQuery
    val onAction = binding.callbacks.onAction

    BackHandler(enabled = modes.isHomeRoot && state.homeSearch.focused) {
        focusManager.clearFocus()
    }

    BackHandler(
        enabled = modes.isHomeRoot &&
            !state.homeSearch.focused &&
            (state.homeSearch.expanded || searchQuery.isNotBlank())
    ) {
        state.collapseHomeSearch()
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = modes.isFavoritesRoot && state.favoritesSearch.focused) {
        focusManager.clearFocus()
    }

    BackHandler(
        enabled = modes.isFavoritesRoot &&
            !state.favoritesSearch.focused &&
            (state.favoritesSearch.expanded || searchQuery.isNotBlank())
    ) {
        state.collapseFavoritesSearch()
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = state.isSearchMode) {
        state.isSearchMode = false
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = modes.isSelectionMode) {
        state.moveRequest = null
        onAction(DocumentsAction.ClearSelection)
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
