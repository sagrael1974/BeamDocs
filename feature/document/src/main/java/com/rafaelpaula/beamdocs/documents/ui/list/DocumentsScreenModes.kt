package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

internal enum class DocumentsContentState {
    Loading,

    /** Start before its first read: the Start header without actions over blank content. */
    HomeLoading,
    Empty,
    Success,
    Error
}

/**
 * Which of the mutually exclusive documents surfaces is on screen.
 *
 * The flags were previously derived inline in [DocumentsScreen]; they decide top bar, content and
 * back behaviour together, so they are computed once, in one place, and are testable without
 * Android.
 */
internal data class DocumentsScreenModes(
    val contentState: DocumentsContentState,
    val isSelectionMode: Boolean,
    val isAtTopLevelRoot: Boolean,
    val hasActiveHomeDrillDown: Boolean,
    val isHomeRoot: Boolean,
    val isHomeInlineSearchActive: Boolean,
    val showHomeDashboard: Boolean,
    val showHomeEmptyWelcome: Boolean,
    val isFoldersRoot: Boolean,
    val showFoldersRoot: Boolean,
    val isFavoritesRoot: Boolean,
    val hasDocumentsForOverflow: Boolean
)

internal fun documentsScreenModesOf(
    topLevelMode: DocumentsTopLevelMode,
    uiState: DocumentsUiState,
    forceDocumentList: Boolean,
    searchQuery: String,
    selectedIds: Set<Long>,
    currentFilter: FolderFilter,
    categoryFilter: String?,
    quickFilter: QuickFilter?
): DocumentsScreenModes {
    val isSelectionMode = selectedIds.isNotEmpty()
    val isAtTopLevelRoot =
        currentFilter is FolderFilter.All && categoryFilter == null && quickFilter == null
    val isHomeRoot = topLevelMode == DocumentsTopLevelMode.Home &&
        isAtTopLevelRoot &&
        !forceDocumentList &&
        !isSelectionMode
    val isHomeInlineSearchActive = isHomeRoot && searchQuery.isNotBlank()
    return DocumentsScreenModes(
        contentState = when (uiState) {
            is DocumentsUiState.Loading -> when {
                topLevelMode == DocumentsTopLevelMode.Folders -> DocumentsContentState.Empty
                isHomeRoot && !isHomeInlineSearchActive -> DocumentsContentState.HomeLoading
                else -> DocumentsContentState.Loading
            }
            is DocumentsUiState.Empty -> DocumentsContentState.Empty
            is DocumentsUiState.Success -> DocumentsContentState.Success
            is DocumentsUiState.Error -> DocumentsContentState.Error
        },
        isSelectionMode = isSelectionMode,
        isAtTopLevelRoot = isAtTopLevelRoot,
        hasActiveHomeDrillDown = currentFilter !is FolderFilter.All ||
            categoryFilter != null ||
            quickFilter != null,
        isHomeRoot = isHomeRoot,
        isHomeInlineSearchActive = isHomeInlineSearchActive,
        showHomeDashboard = topLevelMode == DocumentsTopLevelMode.Home &&
            uiState is DocumentsUiState.Success &&
            isAtTopLevelRoot &&
            !forceDocumentList,
        showHomeEmptyWelcome = topLevelMode == DocumentsTopLevelMode.Home &&
            uiState is DocumentsUiState.Empty &&
            !isHomeInlineSearchActive &&
            !isSelectionMode &&
            !forceDocumentList,
        isFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
            !isSelectionMode &&
            isAtTopLevelRoot,
        showFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
            !isSelectionMode &&
            isAtTopLevelRoot &&
            (
                uiState is DocumentsUiState.Success ||
                    uiState is DocumentsUiState.Empty ||
                    uiState is DocumentsUiState.Loading
                ),
        isFavoritesRoot = topLevelMode == DocumentsTopLevelMode.Favorites &&
            !isSelectionMode &&
            isAtTopLevelRoot,
        hasDocumentsForOverflow = (uiState as? DocumentsUiState.Success)
            ?.documents
            .orEmpty()
            .isNotEmpty()
    )
}

internal fun shouldHideHeaderToolbarForEmptyFolder(
    isSearchMode: Boolean,
    currentFilter: FolderFilter,
    documentCount: Int
): Boolean =
    !isSearchMode &&
        currentFilter is FolderFilter.Folder &&
        documentCount == 0
