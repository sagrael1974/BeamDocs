package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineSearchBackHandler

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
 * Back behaviour of the documents screen, in the order the surfaces unwind: the inline search
 * field (its focus, then the field), search mode, selection, then the drill-down or the route
 * back target.
 */
@Composable
internal fun DocumentsScreenBackHandlers(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState
) {
    val onAction = binding.callbacks.onAction

    val homeSearch = binding.homeSearchBinding(state)
    InlineSearchBackHandler(
        enabled = modes.isHomeRoot,
        focused = homeSearch.state.focused,
        expanded = homeSearch.state.expanded,
        query = homeSearch.query,
        onClose = homeSearch.onClose
    )

    val favoritesSearch = binding.favoritesSearchBinding(state)
    InlineSearchBackHandler(
        enabled = modes.isFavoritesRoot,
        focused = favoritesSearch.state.focused,
        expanded = favoritesSearch.state.expanded,
        query = favoritesSearch.query,
        onClose = favoritesSearch.onClose
    )

    val folderSearch = binding.folderSearchBinding(state)
    InlineSearchBackHandler(
        enabled = modes.isFoldersRoot,
        focused = folderSearch.state.focused,
        expanded = folderSearch.state.expanded,
        query = folderSearch.query,
        onClose = folderSearch.onClose
    )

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
