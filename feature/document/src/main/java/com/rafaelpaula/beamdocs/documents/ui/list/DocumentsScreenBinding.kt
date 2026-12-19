package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInterior
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal

/**
 * Everything the documents surfaces need from the route, grouped so the screen internals stay
 * within the composable parameter limit instead of threading twenty arguments through every level.
 */
@Stable
internal data class DocumentsScreenBinding(
    val topLevelMode: DocumentsTopLevelMode,
    val forceDocumentList: Boolean,
    val sortOrder: SortOrder,
    val folders: List<FolderItem>,
    val filters: DocumentsFilterBinding,
    val importAction: DocumentsImportAction,
    val folderSearch: FolderHubSearchBinding,
    val callbacks: DocumentsListCallbacks,
    val canNavigateBackFromDocumentList: Boolean,
    val onNavigateBack: () -> Unit,
    val startupReveal: DocumentsStartupReveal = DocumentsStartupReveal.None,
    /** The presented page's Search matches ([DocumentsPresentedPage.searchMatches]); set by [presenting]. */
    val searchMatches: Map<Long, DocumentSearchMatch> = emptyMap()
) {
    /** Never the query, a folder name or a match: modes and counts only (P5-AC5). */
    override fun toString(): String =
        "[documents-screen-binding mode=$topLevelMode folders=${folders.size} matches=${searchMatches.size}]"
}

/**
 * The matches a Search host draws on its result cards (szukaj-b P5): the presented page's, and none
 * while no query applies, so a list outside Search never draws a highlight or a recognised-text line.
 */
internal val DocumentsScreenBinding.searchResultMatches: Map<Long, DocumentSearchMatch>
    get() = if (filters.searchQuery.isBlank()) emptyMap() else searchMatches

/**
 * What the shared list body renders beyond the documents themselves: the named card surface and
 * the organization hint, which is a list-level concern computed from the folder set.
 */
@Stable
internal data class DocumentsListPresentation(
    val card: DocumentCardPresentation = DocumentCardPresentation.Standard,
    val showNextStepHint: Boolean = false,
    /** The hero and heading of a list scoped to one folder (S3-B3c); `null` on every other list. */
    val interior: FolderInterior? = null
)

/** The active view filter and ordering, as the document surfaces read them. */
@Stable
internal data class DocumentsFilterBinding(
    val searchQuery: String,
    val documentListFilter: DocumentListFilter?,
    val currentFilter: FolderFilter,
    val categoryFilter: String?,
    val quickFilter: QuickFilter?,
    val sortOrder: SortOrder
) {
    val hasActiveViewFilter: Boolean
        get() = currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null
}

@Stable
internal data class DocumentsImportAction(
    val enabled: Boolean,
    val onClick: () -> Unit
)

/**
 * Import PDF and sort, the two list-level actions. The list top bar and the header toolbar offer
 * them from the same overflow menu; the toolbar shows the sort pill instead when the menu is hidden.
 */
@Stable
internal data class DocumentsListActions(
    val overflowVisible: Boolean,
    val importAction: DocumentsImportAction,
    val onSortClick: () -> Unit
)

@Stable
internal data class DocumentsListCallbacks(
    val onAction: (DocumentsAction) -> Unit,
    val onDocumentPressStart: (DocumentUiModel) -> Unit,
    val thumbnails: ThumbnailCallbacks,
    val onDocumentMenuExpandedChange: (Boolean) -> Unit
)

/**
 * Scroll state and adaptive paddings shared by every list surface of the screen. In the content
 * frame's layout, [isSearchMode] is the inline Search flag [listState] was chosen with
 * ([rememberContentListState]); a folder's hero and heading read it, never the live flag. The search
 * overlay's layout carries the live flag beside the page's saved state; nothing reads its
 * [isSearchMode] (the overlay builds no folder interior).
 */
@Stable
internal data class DocumentsListLayout(
    val listState: LazyListState,
    val isSearchMode: Boolean,
    val horizontalContentPadding: Dp,
    val bottomContentPadding: Dp
)

/** Folder hub search input owned by the route, not by [DocumentsScreenState]. */
@Stable
internal data class FolderHubSearchBinding(
    val query: String,
    val uiState: FolderHubSearchUiState,
    val createdFromSearch: FolderHubCreatedFolderEvent?,
    val tabReselectionVersion: Int,
    val onQueryChange: (String) -> Unit,
    /** Dokumenty's Search session and query revision; a match is drawn only for the current one. */
    val searchRevision: DocumentSearchRevision = DocumentSearchRevision.Initial
) {
    /** Never the query or a created folder's name (P5-AC5). */
    override fun toString(): String = "[folder-hub-search-binding uiState=$uiState revision=$searchRevision]"
}

/** One inline search field: its query, its expand/focus state and the callbacks driving it. */
@Stable
internal data class InlineSearchBinding(
    val query: String,
    val state: InlineSearchState,
    val onOpen: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onFocusChanged: (Boolean) -> Unit,
    /**
     * The field's one close: collapses it, clears the query and reports [SearchClose] for the focus
     * return. The arrow, Back and ESC run it with [SearchClose.Return]; a folder hit with Navigation.
     */
    val onClose: (SearchClose) -> Unit
)

/** Header toolbar above the plain document list. */
@Stable
internal data class DocumentsListHeaderBinding(
    val visible: Boolean,
    val sortOrder: SortOrder,
    val counts: HomeViewCounts,
    val folders: List<FolderItem>,
    val actions: DocumentsListActions,
    val enabled: Boolean
)
