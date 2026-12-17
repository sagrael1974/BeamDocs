package com.rafaelpaula.beamdocs.documents.ui.list

internal fun DocumentsScreenBinding.homeSearchBinding(
    state: DocumentsScreenState
): InlineSearchBinding =
    InlineSearchBinding(
        query = filters.searchQuery,
        state = state.homeSearch,
        onOpen = state::openHomeSearch,
        onQueryChange = { callbacks.onAction(DocumentsAction.SearchQueryChanged(it)) },
        onFocusChanged = state::setHomeSearchFocused,
        onClose = {
            state.collapseHomeSearch()
            callbacks.onAction(DocumentsAction.SearchQueryChanged(""))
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
        onClose = {
            state.collapseFolderSearch()
            folderSearch.onQueryChange("")
        }
    )
