package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** The content the folder hub maps into rows. */
@Stable
internal data class FolderHubData(
    val documents: List<DocumentUiModel>,
    val folders: List<FolderItem>,
    val reminders: List<DocumentReminderUiModel>,
    val isLoading: Boolean
)

/**
 * Search inputs of the hub. `isActive` is the host's own switch; a non-blank
 * query activates search regardless, which is what keeps the folders root and
 * the search results one list.
 */
@Stable
internal data class FolderHubSearchInput(
    val query: String,
    val uiState: FolderHubSearchUiState,
    val isActive: Boolean,
    val createdFolder: FolderHubCreatedFolderEvent?,
    val tabReselectionVersion: Int,
    /** The Search matches of the current Search by document id (szukaj-b P5); none without a query. */
    val matches: Map<Long, DocumentSearchMatch> = emptyMap()
) {
    /** Never the query or a created folder's name (P5-AC5). */
    override fun toString(): String =
        "[folder-hub-search-input active=$isActive uiState=$uiState matches=${matches.size}]"
}

/** Sort and filter state, owned by the screen and applied to the folder rows. */
@Stable
internal data class FolderHubFilterInput(
    val activeQuickFilter: QuickFilter?,
    val sort: FolderUiSort,
    val showFilters: Set<FolderHubShowFilter>
)

/** Everything the folder hub reports back to its host. */
@Stable
internal data class FolderHubActions(
    val onResetFolderFilters: () -> Unit,
    val onFilterActionAvailableChanged: (Boolean) -> Unit,
    /** Closes the search overlay and clears its query, as the close arrow does. */
    val onSearchClose: () -> Unit,
    val onQuickFilterSelected: (QuickFilter?) -> Unit,
    val onDocumentListFilterSelected: (DocumentListFilter) -> Unit,
    val onDocumentPressStart: (DocumentUiModel) -> Unit,
    val onDocumentAction: (DocumentsAction) -> Unit,
    val thumbnails: ThumbnailCallbacks,
    val onFolderClick: (FolderItem) -> Unit,
    val onFolderOptionsClick: (FolderItem) -> Unit,
    val onCreateFolder: (String) -> Unit,
    val onCreateFolderFromSearch: (String) -> Unit
)
