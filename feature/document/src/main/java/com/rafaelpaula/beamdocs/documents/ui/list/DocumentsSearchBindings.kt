package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose

internal fun DocumentsScreenBinding.homeSearchBinding(
    state: DocumentsScreenState
): InlineSearchBinding =
    InlineSearchBinding(
        query = filters.searchQuery,
        state = state.homeSearch,
        onOpen = state::openHomeSearch,
        onQueryChange = { callbacks.onAction(DocumentsAction.SearchQueryChanged(it)) },
        onFocusChanged = state::setHomeSearchFocused,
        onClose = { close ->
            state.collapseHomeSearch()
            callbacks.onAction(DocumentsAction.SearchQueryChanged(""))
            state.searchFocusReturn.onClosed(close)
        }
    )

/** Folders keep their own query holder; only the field state lives on the screen. */
internal fun DocumentsScreenBinding.folderSearchBinding(
    state: DocumentsScreenState
): InlineSearchBinding =
    InlineSearchBinding(
        query = folderSearch.query,
        state = state.folderSearch,
        onOpen = state::openFolderSearch,
        onQueryChange = folderSearch.onQueryChange,
        onFocusChanged = state::setFolderSearchFocused,
        onClose = { close ->
            state.collapseFolderSearch()
            folderSearch.onQueryChange("")
            state.searchFocusReturn.onClosed(close)
        }
    )

/** The one open of a nested list's search bar: enters search mode and drops an old focus return. */
internal fun DocumentsScreenState.openListSearch() {
    searchFocusReturn.onOpened()
    isSearchMode = true
}

/**
 * The one close of a nested list's search bar (a folder interior, Wszystkie / Ostatnie): leaves
 * search mode, clears the query and reports the close for the focus return. Arrow, Back and ESC
 * run it.
 */
internal fun DocumentsScreenBinding.closeListSearch(state: DocumentsScreenState) {
    state.isSearchMode = false
    callbacks.onAction(DocumentsAction.SearchQueryChanged(""))
    state.searchFocusReturn.onClosed(SearchClose.Return)
}
