package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

internal enum class DocumentsContentState {
    Loading,

    /** Start before its first read: the Start header without actions over blank content. */
    HomeLoading,
    Empty,
    Success,
    Error
}

/** Which documents surface a view is drawn on, whatever its result or selection. */
internal enum class DocumentsSurface {
    Start,

    /** The Dokumenty tab root (historical name): both segments, "Wszystkie" and the folder hub. */
    FoldersHub,
    DocumentList
}

/**
 * The surface of a view. A nested list ([forceDocumentList]) never shows the Start dashboard; the
 * Dokumenty tab shows its root, either segment, until a folder or filter is chosen.
 */
internal fun documentsSurfaceOf(
    topLevelMode: DocumentsTopLevelMode,
    forceDocumentList: Boolean,
    isAtTopLevelRoot: Boolean
): DocumentsSurface =
    when {
        topLevelMode == DocumentsTopLevelMode.Home && isAtTopLevelRoot && !forceDocumentList -> DocumentsSurface.Start
        topLevelMode == DocumentsTopLevelMode.Folders && isAtTopLevelRoot -> DocumentsSurface.FoldersHub
        else -> DocumentsSurface.DocumentList
    }

/**
 * Which of the mutually exclusive documents surfaces is on screen.
 *
 * The flags were previously derived inline in [DocumentsScreen]; they decide top bar, content and
 * back behaviour together, so they are computed once, in one place, and are testable without
 * Android.
 */
internal data class DocumentsScreenModes(
    val surface: DocumentsSurface,
    val contentState: DocumentsContentState,
    val isSelectionMode: Boolean,
    val isAtTopLevelRoot: Boolean,
    val hasActiveHomeDrillDown: Boolean,
    val isHomeRoot: Boolean,
    val isHomeInlineSearchActive: Boolean,
    val showHomeDashboard: Boolean,
    val showHomeEmptyWelcome: Boolean,
    /** The Dokumenty root header (either segment) is up: at the root, not selecting. */
    val isFoldersRoot: Boolean,

    /** The folder hub segment renders the content. */
    val showFoldersRoot: Boolean,

    /** The "Wszystkie" segment renders the content, also while selecting (switch and chips disabled). */
    val showAllDocumentsRoot: Boolean,
    val hasDocumentsForOverflow: Boolean,

    /**
     * Whether a folder list's bar offers Search (rule M2): not when the drawn result is
     * [DocumentsUiState.Success] with a folder total ([HomeViewCounts.inView]) of 0, as there is
     * nothing to search; loading, error and a no-hit result keep it. It only decides the button:
     * an open Search is never closed by it.
     */
    val folderListOffersSearch: Boolean
)

internal fun documentsScreenModesOf(
    topLevelMode: DocumentsTopLevelMode,
    uiState: DocumentsUiState,
    forceDocumentList: Boolean,
    searchQuery: String,
    selectedIds: Set<Long>,
    currentFilter: FolderFilter,
    categoryFilter: String?,
    quickFilter: QuickFilter?,
    rootSegment: DocumentsSegment
): DocumentsScreenModes {
    val isSelectionMode = selectedIds.isNotEmpty()
    val isAtTopLevelRoot =
        currentFilter is FolderFilter.All && categoryFilter == null && quickFilter == null
    val isHomeRoot = topLevelMode == DocumentsTopLevelMode.Home &&
        isAtTopLevelRoot &&
        !forceDocumentList &&
        !isSelectionMode
    val isHomeInlineSearchActive = isHomeRoot && searchQuery.isNotBlank()
    val surface = documentsSurfaceOf(topLevelMode, forceDocumentList, isAtTopLevelRoot)
    return DocumentsScreenModes(
        surface = surface,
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
        showHomeDashboard = surface == DocumentsSurface.Start && uiState is DocumentsUiState.Success,
        showHomeEmptyWelcome = topLevelMode == DocumentsTopLevelMode.Home &&
            uiState is DocumentsUiState.Empty &&
            !isHomeInlineSearchActive &&
            !isSelectionMode &&
            !forceDocumentList,
        isFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
            !isSelectionMode &&
            isAtTopLevelRoot,
        showFoldersRoot = surface == DocumentsSurface.FoldersHub &&
            rootSegment == DocumentsSegment.Folders &&
            !isSelectionMode &&
            (
                uiState is DocumentsUiState.Success ||
                    uiState is DocumentsUiState.Empty ||
                    uiState is DocumentsUiState.Loading
                ),
        showAllDocumentsRoot = surface == DocumentsSurface.FoldersHub &&
            rootSegment == DocumentsSegment.All &&
            uiState !is DocumentsUiState.Error,
        hasDocumentsForOverflow = (uiState as? DocumentsUiState.Success)
            ?.documents
            .orEmpty()
            .isNotEmpty(),
        folderListOffersSearch =
            !(uiState is DocumentsUiState.Success && uiState.homeViewCounts.inView == 0)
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
