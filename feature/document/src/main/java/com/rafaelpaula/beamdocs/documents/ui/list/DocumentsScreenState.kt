package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DefaultFolderUiSort
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderShowFilterKeysOf
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderShowFiltersFromKeys
import com.rafaelpaula.beamdocs.documents.ui.list.folders.nextFolderShowFilters

/**
 * Local, non-persistent UI state of the documents screen: search modes, dialogs and the folder
 * sort/filter selection.
 *
 * Folder sort/filter is owned here because the trigger lives in the top bar pill while the state
 * drives the folder hub content — the two are on opposite sides of the Scaffold.
 */
@Stable
internal class DocumentsScreenState(
    folderSort: FolderUiSort,
    folderShowFilterKeys: List<String>,
    searchStates: DocumentsSearchStates,
    private val onFolderSortChange: (FolderUiSort) -> Unit,
    private val onFolderShowFilterKeysChange: (List<String>) -> Unit
) {
    var showSortDialog by mutableStateOf(false)
    var showFolderFilterSheet by mutableStateOf(false)
    var moveRequest by mutableStateOf<MoveRequest?>(null)
    var isSearchMode by searchStates.listSearchMode
    var folderFilterActionAvailable by mutableStateOf(false)

    var homeSearch by searchStates.home
        private set
    var favoritesSearch by searchStates.favorites
        private set
    var folderSearch by searchStates.folders
        private set

    var folderSort by mutableStateOf(folderSort)
        private set
    var folderShowFilterKeys by mutableStateOf(folderShowFilterKeys)
        private set

    val folderShowFilters: Set<FolderHubShowFilter>
        get() = folderShowFiltersFromKeys(folderShowFilterKeys)

    fun openHomeSearch() {
        homeSearch = homeSearch.opened()
    }

    fun collapseHomeSearch() {
        homeSearch = homeSearch.copy(expanded = false)
    }

    fun setHomeSearchFocused(focused: Boolean) {
        homeSearch = homeSearch.copy(focused = focused)
    }

    fun openFavoritesSearch() {
        favoritesSearch = favoritesSearch.opened()
    }

    fun collapseFavoritesSearch() {
        favoritesSearch = favoritesSearch.copy(expanded = false)
    }

    fun setFavoritesSearchFocused(focused: Boolean) {
        favoritesSearch = favoritesSearch.copy(focused = focused)
    }

    fun openFolderSearch() {
        folderSearch = folderSearch.opened()
    }

    fun collapseFolderSearch() {
        folderSearch = folderSearch.copy(expanded = false)
    }

    fun setFolderSearchFocused(focused: Boolean) {
        folderSearch = folderSearch.copy(focused = focused)
    }

    fun selectFolderSort(sort: FolderUiSort) {
        folderSort = sort
        onFolderSortChange(sort)
    }

    fun toggleFolderShowFilter(selected: FolderHubShowFilter) {
        applyFolderShowFilterKeys(
            folderShowFilterKeysOf(
                nextFolderShowFilters(current = folderShowFilters, selected = selected)
            )
        )
    }

    fun resetFolderShowFilters() {
        applyFolderShowFilterKeys(emptyList())
    }

    private fun applyFolderShowFilterKeys(keys: List<String>) {
        folderShowFilterKeys = keys
        onFolderShowFilterKeysChange(keys)
    }
}

/** Expanded/focus state of one inline search field, plus the request version that opens it. */
internal data class InlineSearchState(
    val expanded: Boolean = false,
    val focused: Boolean = false,
    val openRequestVersion: Int = 0
) {
    fun opened(): InlineSearchState = copy(expanded = true, openRequestVersion = openRequestVersion + 1)

    companion object {
        /**
         * An open search survives a rotation. A field that had focus asks for it again, so the
         * restored request version is 1 for it and 0 for a field the user had left.
         */
        val Saver: Saver<InlineSearchState, Any> = listSaver<InlineSearchState, Boolean>(
            save = { listOf(it.expanded, it.focused) },
            restore = { saved ->
                val focused = saved[1]
                InlineSearchState(
                    expanded = saved[0],
                    focused = focused,
                    openRequestVersion = if (focused) 1 else 0
                )
            }
        )
    }
}

/**
 * The saved field state of the three overlay searches and of a nested list's search bar, which
 * stays open, like its query, after a rotation or a return from Detail.
 */
internal class DocumentsSearchStates(
    val home: MutableState<InlineSearchState>,
    val favorites: MutableState<InlineSearchState>,
    val folders: MutableState<InlineSearchState>,
    val listSearchMode: MutableState<Boolean>
)

@Composable
internal fun rememberDocumentsScreenState(): DocumentsScreenState {
    var folderSort by rememberSaveable { mutableStateOf(DefaultFolderUiSort) }
    var folderShowFilterKeys by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val searchStates = DocumentsSearchStates(
        home = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) },
        favorites = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) },
        folders = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) },
        listSearchMode = rememberSaveable { mutableStateOf(false) }
    )
    return remember {
        DocumentsScreenState(
            folderSort = folderSort,
            folderShowFilterKeys = folderShowFilterKeys,
            searchStates = searchStates,
            onFolderSortChange = { folderSort = it },
            onFolderShowFilterKeysChange = { folderShowFilterKeys = it }
        )
    }
}

internal sealed class MoveRequest {
    data object Bulk : MoveRequest()
    data class Single(val documentId: Long) : MoveRequest()
}

internal data class MoveDialogSelection(
    val isKnown: Boolean,
    val folderId: Long?
)

internal fun MoveRequest.resolveDialogSelection(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>
): MoveDialogSelection {
    val moveDocuments = when (this) {
        MoveRequest.Bulk -> documents.filter { it.id in selectedIds }
        is MoveRequest.Single -> documents.filter { it.id == documentId }
    }
    if (moveDocuments.isEmpty()) {
        return MoveDialogSelection(isKnown = false, folderId = null)
    }

    val firstFolderId = moveDocuments.first().folderId
    val hasSingleTarget = moveDocuments.all { it.folderId == firstFolderId }
    return MoveDialogSelection(
        isKnown = hasSingleTarget,
        folderId = firstFolderId.takeIf { hasSingleTarget }
    )
}
