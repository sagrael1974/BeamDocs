package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturn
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
 * Local, non-persistent UI state of the documents screen: search modes, dialogs, the folder
 * sort/filter selection and the Dokumenty root segment, chip and reselect guard.
 *
 * Folder sort/filter is owned here because the trigger lives in the top bar pill while the state
 * drives the folder hub content — the two are on opposite sides of the Scaffold.
 */
@Stable
internal class DocumentsScreenState(
    folderSort: FolderUiSort,
    folderShowFilterKeys: List<String>,
    searchStates: DocumentsSearchStates,
    tabRoot: DocumentsTabRootSavedState,
    private val onFolderSortChange: (FolderUiSort) -> Unit,
    private val onFolderShowFilterKeysChange: (List<String>) -> Unit
) {
    var showSortDialog by mutableStateOf(false)
    var showFolderFilterSheet by mutableStateOf(false)
    var moveRequest by mutableStateOf<MoveRequest?>(null)
    private val listSearch = searchStates.listSearch

    /** The nested list's search bar is open. Opening asks its field for focus; closing forgets the field. */
    var isSearchMode: Boolean
        get() = listSearch.value.expanded
        set(value) {
            if (value != listSearch.value.expanded) listSearch.value = if (value) listSearch.value.opened() else InlineSearchState()
        }

    /** As the overlays: a bar restored after a rotation asks for focus again only if its field had it. */
    val listSearchOpenRequestVersion: Int get() = listSearch.value.openRequestVersion

    fun setListSearchFocused(focused: Boolean) {
        listSearch.value = listSearch.value.copy(focused = focused)
    }
    var folderFilterActionAvailable by mutableStateOf(false)

    /** The focus hand-back after any of this screen's searches closes. */
    val searchFocusReturn = SearchFocusReturn()

    /**
     * The page whose folder hero has scrolled off screen, or null (S3-B3c, P8). The one source of
     * "hero on screen": the list writes it ([reportFolderHero]), the interior bar reads it
     * ([isFolderHeroOnScreen]) to name the folder. Keyed by page, so a page never reads another's.
     */
    var folderHeroOffScreenPage by mutableStateOf<DocumentsPageKey?>(null)
        private set

    fun isFolderHeroOnScreen(page: DocumentsPageKey): Boolean = folderHeroOffScreenPage != page

    fun reportFolderHero(page: DocumentsPageKey, onScreen: Boolean) {
        if (!onScreen) {
            folderHeroOffScreenPage = page
        } else if (folderHeroOffScreenPage == page) {
            folderHeroOffScreenPage = null
        }
    }

    var homeSearch by searchStates.home
        private set
    var folderSearch by searchStates.folders
        private set

    var folderSort by mutableStateOf(folderSort)
        private set
    var folderShowFilterKeys by mutableStateOf(folderShowFilterKeys)
        private set

    val folderShowFilters: Set<FolderHubShowFilter>
        get() = folderShowFiltersFromKeys(folderShowFilterKeys)

    /** The Dokumenty root segment; entry-local, kept across Detail, nested lists and tab switches. */
    var documentsSegment by tabRoot.segment
        private set

    /** The "Wszystkie" chip, or null for the whole library; entry-local like [documentsSegment]. */
    var documentsChip by tabRoot.chip
        private set

    /** The last tab reselect this entry has handled; a version at or below it is never replayed. */
    var handledTabReselectVersion by tabRoot.handledReselectVersion
        private set

    /**
     * The fresh reselect the visible root segment still has to act on, or null. Never saved: a
     * page that comes back (Detail, a drill-down, a segment switch) starts without it.
     */
    var rootReselect by mutableStateOf<DocumentsRootReselect?>(null)
        private set

    fun selectDocumentsSegment(segment: DocumentsSegment) {
        if (segment == documentsSegment) return
        documentsSegment = segment
        rootReselect = null
    }

    /** Tapping the selected chip clears it; any other chip replaces it. */
    fun toggleDocumentsChip(chip: DocumentsChip) {
        documentsChip = if (documentsChip == chip) null else chip
    }

    fun clearDocumentsChip() {
        documentsChip = null
    }

    /**
     * Consumes a tab reselect [version] once. A fresh one goes to [visibleRootSegment] (null in a
     * drill-down, where it only counts as handled); an old one, seen again after a return, is ignored.
     */
    fun onTabReselect(version: Int, visibleRootSegment: DocumentsSegment?) {
        if (version <= handledTabReselectVersion) return
        handledTabReselectVersion = version
        rootReselect = visibleRootSegment?.let { DocumentsRootReselect(segment = it, version = version) }
    }

    /** The root page left composition: whatever it had not acted on is dropped, not replayed. */
    fun onRootLeft() {
        rootReselect = null
    }

    fun openHomeSearch() {
        searchFocusReturn.onOpened()
        homeSearch = homeSearch.opened()
    }

    fun collapseHomeSearch() {
        homeSearch = homeSearch.copy(expanded = false)
    }

    fun setHomeSearchFocused(focused: Boolean) {
        homeSearch = homeSearch.copy(focused = focused)
    }

    fun openFolderSearch() {
        searchFocusReturn.onOpened()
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
 * The saved field state of the two overlay searches and of a nested list's search bar, which
 * stays open, like its query, after a rotation or a return from Detail.
 */
internal class DocumentsSearchStates(
    val home: MutableState<InlineSearchState>,
    val folders: MutableState<InlineSearchState>,
    val listSearch: MutableState<InlineSearchState>
)

/** A tab reselect that the root [segment] scrolls to the top for. */
internal data class DocumentsRootReselect(
    val segment: DocumentsSegment,
    val version: Int
)

/** The saved part of the Dokumenty root state. */
internal class DocumentsTabRootSavedState(
    val segment: MutableState<DocumentsSegment>,
    val chip: MutableState<DocumentsChip?>,
    val handledReselectVersion: MutableState<Int>
)

/**
 * [tabReselectionVersion] is read once: a new entry treats every reselect made before it as handled,
 * so it opens at rest on "Wszystkie".
 */
@Composable
internal fun rememberDocumentsScreenState(tabReselectionVersion: Int = 0): DocumentsScreenState {
    var folderSort by rememberSaveable { mutableStateOf(DefaultFolderUiSort) }
    var folderShowFilterKeys by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val searchStates = DocumentsSearchStates(
        home = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) },
        folders = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) },
        listSearch = rememberSaveable(stateSaver = InlineSearchState.Saver) { mutableStateOf(InlineSearchState()) }
    )
    val tabRoot = DocumentsTabRootSavedState(
        segment = rememberSaveable { mutableStateOf(DocumentsSegment.All) },
        chip = rememberSaveable { mutableStateOf<DocumentsChip?>(null) },
        handledReselectVersion = rememberSaveable { mutableStateOf(tabReselectionVersion) }
    )
    return remember {
        DocumentsScreenState(
            folderSort = folderSort,
            folderShowFilterKeys = folderShowFilterKeys,
            searchStates = searchStates,
            tabRoot = tabRoot,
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
