package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopLevelInlineSearchRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.CreateFolderBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubLibraryHeader
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubNoCustomFoldersEmpty
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRootGroupHeader
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSearchEmpty
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSearchHint
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSectionHeader
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSelectionBar
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubShortcutRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderLoadingRows
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

internal object FolderHubRhythm {
    val closeGap = BeamUi.space8
    val headerToContentGap = BeamUi.space12
    val cardGap = BeamUi.space12
    val cardVerticalPadding = BeamUi.space12
    val cardHorizontalPadding = BeamUi.space16
    val folderRowGap = BeamUi.space4
    val folderRowVerticalPadding = BeamUi.space8
    val screenTopPadding = BeamUi.space16
    val sectionGap = BeamUi.space24
    val sectionHeaderHeight = BeamUi.minTouchTarget
    val sectionHeaderActionHeight = 40.dp
    val searchControlHeight = 40.dp
    val folderRowMinHeight = 68.dp
    val folderRevealWidth = 104.dp
    val folderTrailingWidth = BeamUi.minTouchTarget
}

@Composable
fun FolderHubContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    reminders: List<DocumentReminderUiModel>,
    isLoading: Boolean = false,
    searchQuery: String = "",
    searchUiState: FolderHubSearchUiState = FolderHubSearchUiState(rawQuery = searchQuery),
    folderCreatedFromSearch: FolderHubCreatedFolderEvent? = null,
    tabReselectionVersion: Int = 0,
    searchOpenRequestVersion: Int = 0,
    searchActive: Boolean = false,
    activeQuickFilter: QuickFilter? = null,
    onSearchQueryChange: (String) -> Unit = {},
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onDocumentListFilterSelected: (DocumentListFilter) -> Unit,
    onViewAllRemindersClick: () -> Unit = {},
    onDocumentPressStart: (DocumentUiModel) -> Unit = {},
    onDocumentAction: (DocumentsAction) -> Unit = {},
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> },
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFolderFromSearch: (String) -> Unit = {},
    onRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit = {}
) {
    var showCreateFolderSheet by remember { mutableStateOf(false) }
    var folderSort by rememberSaveable { mutableStateOf(FolderUiSort.NEWEST) }
    var folderShowFilterKeys by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val folderShowFilters = remember(folderShowFilterKeys) {
        folderShowFilterKeys
            .mapNotNull { key -> runCatching { FolderHubShowFilter.valueOf(key) }.getOrNull() }
            .toSet()
    }
    val unfiledName = stringResource(R.string.folders_unfiled_title)
    val hub = remember(documents, folders, reminders, unfiledName) {
        FolderHubUiMapper.map(
            documents = documents,
            folders = folders,
            reminders = reminders,
            unfiledName = unfiledName
        )
    }
    val customItems = remember(hub.items) {
        hub.items.filter { it.kind == FolderHubItemKind.CUSTOM_FOLDER }
    }
    val remindersByDocumentId = remember(reminders) {
        reminders.associateBy { it.documentId }
    }
    val savedReminderCount = remember(reminders) { reminders.size }
    val unfiledDocumentCount = hub.summary.unfiledDocuments
    val query = searchQuery.trim()
    val isSearchActive = searchActive || query.isNotBlank()
    val shortcutItems = remember(unfiledDocumentCount, savedReminderCount, isSearchActive) {
        folderHubShortcutItems(
            unfiledDocumentCount = unfiledDocumentCount,
            reminderCount = savedReminderCount,
            isSearchActive = isSearchActive
        )
    }
    val hasRootShortcutRow = remember(unfiledDocumentCount, savedReminderCount) {
        folderHubShortcutItems(
            unfiledDocumentCount = unfiledDocumentCount,
            reminderCount = savedReminderCount,
            isSearchActive = false
        ).isNotEmpty()
    }
    val baseItems = remember(hub.items, customItems, activeQuickFilter, folderShowFilters, isSearchActive) {
        if (isSearchActive) {
            customItems
        } else {
            when (activeQuickFilter) {
                QuickFilter.Unfiled -> hub.items.filter { it.kind == FolderHubItemKind.SYSTEM_UNFILED }
                else -> customFolderItemsForMode(
                    customItems = customItems,
                    showFilters = folderShowFilters,
                    isSearchActive = false
                )
            }
        }
    }
    val customItemsById = remember(customItems) {
        customItems.mapNotNull { item -> item.folder?.id?.let { it to item } }.toMap()
    }
    val visibleFolderItems = remember(baseItems, customItemsById, searchUiState.folderResults, query, folderSort, activeQuickFilter, isSearchActive) {
        if (isSearchActive && query.isNotBlank()) {
            searchUiState.folderResults.mapNotNull { folder -> customItemsById[folder.id] }
        } else {
            val filtered = if (query.isBlank()) {
                baseItems
            } else {
                baseItems.filter { item -> item.name.contains(query, ignoreCase = true) }
            }
            if (activeQuickFilter == QuickFilter.Unfiled && query.isBlank()) {
                filtered
            } else {
                sortFolderCards(filtered, folderSort)
            }
        }
    }
    val visibleDocumentItems = if (isSearchActive) searchUiState.documentResults else emptyList()
    val showSearchGlobalEmpty = isSearchActive &&
        searchUiState.documentSearchStatus == DocumentSearchStatus.Completed &&
        visibleFolderItems.isEmpty() &&
        visibleDocumentItems.isEmpty()
    var selectedFolderIds by remember { mutableStateOf(emptySet<Long>()) }
    var openSwipeFolderId by remember { mutableStateOf<Long?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchFieldFocused by remember { mutableStateOf(false) }
    var highlightedFolderId by remember { mutableStateOf<Long?>(null) }
    val showFolderUtilityHeader = shouldShowFolderRootUtilityHeader(
        isSearchActive = isSearchActive,
        searchExpanded = searchExpanded,
        activeQuickFilter = activeQuickFilter,
        showFilters = folderShowFilters,
        customFolderCount = customItems.size,
        query = query
    )
    val isFoldersRootWithoutCustomFoldersVisible = isFoldersRootWithoutCustomFoldersVisible(
        isLoading = isLoading,
        isSearchActive = isSearchActive,
        activeQuickFilter = activeQuickFilter,
        showFilters = folderShowFilters,
        customFolderCount = customItems.size
    )
    val hasAnyDocuments = hub.summary.totalDocuments > 0
    val searchFocusManager = LocalFocusManager.current
    BackHandler(enabled = searchFieldFocused) {
        searchFocusManager.clearFocus()
    }
    BackHandler(enabled = !searchFieldFocused && (query.isNotBlank() || searchExpanded)) {
        onSearchQueryChange("")
        searchExpanded = false
    }
    LaunchedEffect(isFoldersRootWithoutCustomFoldersVisible) {
        onRootWithoutCustomFoldersVisibleChanged(isFoldersRootWithoutCustomFoldersVisible)
    }
    LaunchedEffect(searchOpenRequestVersion) {
        if (searchOpenRequestVersion > 0) {
            searchExpanded = true
            searchFieldFocused = true
        }
    }
    val selectableFolderIds = remember(visibleFolderItems) {
        visibleFolderItems.mapNotNull { it.folder?.id }.toSet()
    }
    val isFolderSelectionMode = selectedFolderIds.isNotEmpty()
    LaunchedEffect(isSearchActive, selectableFolderIds) {
        selectedFolderIds = selectedFolderIds.intersect(selectableFolderIds)
        if (openSwipeFolderId != null && openSwipeFolderId !in selectableFolderIds) {
            openSwipeFolderId = null
        }
        if (isSearchActive) {
            selectedFolderIds = emptySet()
            openSwipeFolderId = null
        }
    }
    BeamAdaptiveContent { layout ->
        val rootListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val searchListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val listState = if (isSearchActive) searchListState else rootListState
        val latestVisibleFolderItems by rememberUpdatedState(visibleFolderItems)
        val latestListState by rememberUpdatedState(listState)
        val latestUsePinnedSections by rememberUpdatedState(
            shouldUsePinnedFolderSections(
                isSearchActive = isSearchActive,
                activeQuickFilter = activeQuickFilter,
                showFilters = folderShowFilters,
                items = visibleFolderItems
            )
        )
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) {
                openSwipeFolderId = null
            }
        }
        LaunchedEffect(tabReselectionVersion) {
            if (tabReselectionVersion > 0) {
                openSwipeFolderId = null
                listState.animateScrollToItem(0)
            }
        }
        LaunchedEffect(folderCreatedFromSearch?.version) {
            val created = folderCreatedFromSearch ?: return@LaunchedEffect
            searchFocusManager.clearFocus()
            onSearchQueryChange("")
            searchExpanded = false
            withTimeoutOrNull<Unit>(FolderCreateFromSearchTimeoutMillis) {
                var currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                    item.folder?.id == created.folder.id
                }
                while (currentIndex < 0) {
                    delay(FolderCreateFromSearchPollMillis)
                    currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                        item.folder?.id == created.folder.id
                    }
                }
            } ?: return@LaunchedEffect
            latestListState.animateScrollToItem(
                index = folderRootListIndexForFolder(
                    folderId = created.folder.id,
                    visibleItems = latestVisibleFolderItems,
                    hasShortcutRow = hasRootShortcutRow,
                    usePinnedSections = latestUsePinnedSections
                )
            )
            highlightedFolderId = created.folder.id
            delay(FolderCreatedHighlightMillis)
            if (highlightedFolderId == created.folder.id) {
                highlightedFolderId = null
            }
        }
        val listBottomPadding = BeamUi.topLevelBottomShellListPadding
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = layout.screenPaddingHorizontal,
                        top = FolderHubRhythm.screenTopPadding,
                        end = layout.screenPaddingHorizontal
                    )
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = listBottomPadding)
                ) {
                    if (shortcutItems.isNotEmpty()) {
                        item(key = "folder_shortcuts") {
                            FolderHubShortcutRow(
                                shortcuts = shortcutItems,
                                onShortcutClick = { target ->
                                    when (target) {
                                        is FolderHubShortcutTarget.DocumentList ->
                                            onDocumentListFilterSelected(target.filter)
                                        FolderHubShortcutTarget.Reminders ->
                                            onViewAllRemindersClick()
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(FolderHubRhythm.sectionGap))
                        }
                    }
                    item(key = "folder_selection_bar") {
                        AnimatedVisibility(
                            visible = isFolderSelectionMode,
                            enter = fadeIn(animationSpec = BeamMotion.fast()) +
                                expandVertically(animationSpec = BeamMotion.fast()),
                            exit = fadeOut(animationSpec = BeamMotion.fast()) +
                                shrinkVertically(animationSpec = BeamMotion.fast())
                        ) {
                            FolderHubSelectionBar(
                                selectedCount = selectedFolderIds.size,
                                totalCount = selectableFolderIds.size,
                                selectedSingleFolder = selectedFolderIds.singleOrNull()
                                    ?.let { selectedId -> visibleFolderItems.firstOrNull { it.folder?.id == selectedId } }
                                    ?.folder,
                                onSelectAll = { selectedFolderIds = selectableFolderIds },
                                onClearSelection = { selectedFolderIds = emptySet() },
                                onOptionsClick = { folder ->
                                    selectedFolderIds = emptySet()
                                    onFolderOptionsClick(folder)
                                }
                            )
                        }
                    }
                    if (showFolderUtilityHeader) {
                        item {
                            FolderHubLibraryHeader(
                                titleRes = folderLibraryTitleRes(
                                    isSearchActive = isSearchActive,
                                    activeQuickFilter = activeQuickFilter
                                ),
                                activeFilterCount = visibleActiveFolderFilterCount(
                                    filters = folderShowFilters,
                                    isSearchActive = isSearchActive
                                ),
                                onResetFilters = {
                                    folderShowFilterKeys = emptyList()
                                },
                                sort = folderSort,
                                showFilters = folderShowFilters,
                                showSort = !isSearchActive,
                                onSortChange = { folderSort = it },
                                onShowFilterChange = { selectedFilter ->
                                    val nextFilters = nextFolderShowFilters(
                                        current = folderShowFilters,
                                        selected = selectedFilter
                                    )
                                    folderShowFilterKeys = FolderHubShowFilter.entries
                                        .filter { it in nextFilters }
                                        .map { it.name }
                                },
                                onCreateFolderClick = {
                                    showCreateFolderSheet = true
                                }
                            )
                            AnimatedVisibility(
                                visible = searchActive || searchExpanded || searchQuery.isNotBlank(),
                                enter = fadeIn(animationSpec = BeamMotion.fast()) +
                                    expandVertically(animationSpec = BeamMotion.fast()),
                                exit = fadeOut(animationSpec = BeamMotion.fast()) +
                                    shrinkVertically(animationSpec = BeamMotion.fast())
                            ) {
                                Column {
                                    TopLevelInlineSearchRow(
                                        query = searchQuery,
                                        placeholder = stringResource(R.string.folder_search_placeholder),
                                        openRequestVersion = searchOpenRequestVersion,
                                        onQueryChange = onSearchQueryChange,
                                        onFocusChanged = { searchFieldFocused = it }
                                    )
                                    Spacer(modifier = Modifier.height(FolderHubRhythm.headerToContentGap))
                                }
                            }
                        }
                    }
                    if (isLoading) {
                        folderLoadingRows()
                    } else if (isSearchActive) {
                        searchResultRows(
                            folderItems = visibleFolderItems,
                            documentItems = visibleDocumentItems,
                            query = searchQuery,
                            documentSearchStatus = searchUiState.documentSearchStatus,
                            remindersByDocumentId = remindersByDocumentId,
                            selectedFolderIds = selectedFolderIds,
                            isSelectionMode = isFolderSelectionMode,
                            openSwipeFolderId = openSwipeFolderId,
                            onSwipeFolderChange = { folderId -> openSwipeFolderId = folderId },
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick,
                            onFolderSelectionChange = { folderId ->
                                selectedFolderIds = if (folderId in selectedFolderIds) {
                                    selectedFolderIds - folderId
                                } else {
                                    selectedFolderIds + folderId
                                }
                            },
                            onDocumentPressStart = onDocumentPressStart,
                            onDocumentAction = onDocumentAction,
                            onRequestThumbnail = onRequestThumbnail,
                            highlightedFolderId = highlightedFolderId,
                            createFolderName = searchUiState.createFolderName,
                            onCreateFolderFromSearch = onCreateFolderFromSearch,
                            showGlobalEmpty = showSearchGlobalEmpty
                        )
                    } else if (visibleFolderItems.isEmpty()) {
                        item {
                            if (query.isBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.cardGap)
                                ) {
                                    FolderHubNoCustomFoldersEmpty(
                                        hasAnyDocuments = hasAnyDocuments,
                                        onCreateFolderClick = { showCreateFolderSheet = true }
                                    )
                                }
                            } else {
                                FolderHubSearchEmpty(
                                    query = searchQuery,
                                    createFolderName = searchUiState.createFolderName,
                                    onCreateFolderClick = {
                                        onCreateFolderFromSearch(searchUiState.createFolderName ?: searchQuery)
                                    }
                                )
                            }
                        }
                    } else {
                        val onFolderSelectionChange: (Long) -> Unit = { folderId ->
                            selectedFolderIds = if (folderId in selectedFolderIds) {
                                selectedFolderIds - folderId
                            } else {
                                selectedFolderIds + folderId
                            }
                        }
                        folderRootRows(
                            items = visibleFolderItems,
                            usePinnedSections = shouldUsePinnedFolderSections(
                                isSearchActive = isSearchActive,
                                activeQuickFilter = activeQuickFilter,
                                showFilters = folderShowFilters,
                                items = visibleFolderItems
                            ),
                            selectedFolderIds = selectedFolderIds,
                            isSelectionMode = isFolderSelectionMode,
                            openSwipeFolderId = openSwipeFolderId,
                            onSwipeFolderChange = { folderId -> openSwipeFolderId = folderId },
                            onFolderClick = onFolderClick,
                            onSystemUnfiledClick = { onQuickFilterSelected(QuickFilter.Unfiled) },
                            onFolderOptionsClick = onFolderOptionsClick,
                            onFolderSelectionChange = onFolderSelectionChange,
                            highlightedFolderId = highlightedFolderId
                        )
                    }
                }
            }
        }
    }

    if (showCreateFolderSheet) {
        CreateFolderBottomSheet(
            onDismiss = { showCreateFolderSheet = false },
            onConfirm = { folderName ->
                onCreateFolder(folderName)
                showCreateFolderSheet = false
            }
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchResultRows(
    folderItems: List<FolderHubItemUiModel>,
    documentItems: List<DocumentUiModel>,
    query: String,
    documentSearchStatus: DocumentSearchStatus,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    selectedFolderIds: Set<Long>,
    isSelectionMode: Boolean,
    openSwipeFolderId: Long?,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderSelectionChange: (Long) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit,
    onDocumentAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit,
    highlightedFolderId: Long?,
    createFolderName: String?,
    onCreateFolderFromSearch: (String) -> Unit,
    showGlobalEmpty: Boolean
) {
    if (folderItems.isNotEmpty()) {
        item(key = "folder_search_folders_header") {
            FolderHubSectionHeader(title = stringResource(R.string.folders_search_folders_section))
        }
        folderRows(
            items = folderItems,
            keyPrefix = "search-folder",
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = {},
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
    if (documentSearchStatus == DocumentSearchStatus.BelowMinimumQueryLength) {
        item(key = "folder_search_one_char_hint") {
            FolderHubSearchHint(text = stringResource(R.string.folders_search_documents_min_length_hint))
        }
    } else {
        if (documentItems.isNotEmpty()) {
            item(key = "folder_search_documents_header") {
                FolderHubSectionHeader(title = stringResource(R.string.folders_search_documents_section))
            }
            items(
                items = documentItems,
                key = { document -> "search-document-${document.id}" }
            ) { document ->
                HomeDocumentCard(
                    document = document,
                    isSelected = false,
                    isSelectionMode = false,
                    reminder = remindersByDocumentId[document.id],
                    onClick = {
                        onDocumentAction(DocumentsAction.DocumentClick(document))
                    },
                    onLongClick = {},
                    onPressStart = { onDocumentPressStart(document) },
                    onAction = onDocumentAction,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier.animateItem()
                )
            }
        } else if (documentSearchStatus == DocumentSearchStatus.Searching) {
            item(key = "folder_search_documents_searching") {
                FolderHubSearchHint(text = stringResource(R.string.folders_search_documents_searching))
            }
        }
    }
    if (showGlobalEmpty) {
        item(key = "folder_search_global_empty") {
            FolderHubSearchEmpty(
                query = query,
                createFolderName = createFolderName,
                onCreateFolderClick = {
                    onCreateFolderFromSearch(createFolderName ?: query)
                }
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.folderRootRows(
    items: List<FolderHubItemUiModel>,
    usePinnedSections: Boolean,
    selectedFolderIds: Set<Long>,
    isSelectionMode: Boolean,
    openSwipeFolderId: Long?,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderSelectionChange: (Long) -> Unit,
    highlightedFolderId: Long? = null
) {
    if (!usePinnedSections) {
        folderRows(
            items = items,
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
        return
    }

    val sections = splitPinnedFolderSections(items)
    val pinnedItems = sections.pinnedItems
    val regularItems = sections.regularItems
    if (pinnedItems.isNotEmpty()) {
        item(key = "folder_section_pinned") {
            FolderHubRootGroupHeader(title = stringResource(R.string.folders_section_pinned))
        }
        folderRows(
            items = pinnedItems,
            keyPrefix = "pinned-folder",
            showPinnedIndicator = false,
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
    if (regularItems.isNotEmpty()) {
        if (pinnedItems.isNotEmpty()) {
            item(key = "folder_section_other") {
                FolderHubRootGroupHeader(
                    title = stringResource(R.string.folders_section_other),
                    topPadding = FolderHubRhythm.headerToContentGap
                )
            }
        }
        folderRows(
            items = regularItems,
            keyPrefix = "regular-folder",
            selectedFolderIds = selectedFolderIds,
            isSelectionMode = isSelectionMode,
            openSwipeFolderId = openSwipeFolderId,
            onSwipeFolderChange = onSwipeFolderChange,
            onFolderClick = onFolderClick,
            onSystemUnfiledClick = onSystemUnfiledClick,
            onFolderOptionsClick = onFolderOptionsClick,
            onFolderSelectionChange = onFolderSelectionChange,
            highlightedFolderId = highlightedFolderId
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.folderRows(
    items: List<FolderHubItemUiModel>,
    keyPrefix: String = "folder",
    showPinnedIndicator: Boolean = true,
    selectedFolderIds: Set<Long>,
    isSelectionMode: Boolean,
    openSwipeFolderId: Long?,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderSelectionChange: (Long) -> Unit,
    highlightedFolderId: Long? = null
) {
    items(
        items = items,
        key = { item -> "$keyPrefix-${item.kind.name}-${item.folder?.id ?: 0L}" }
    ) { item ->
        val folderId = item.folder?.id
        FolderHubRow(
            item = item,
            selected = folderId != null && folderId in selectedFolderIds,
            highlighted = folderId != null && folderId == highlightedFolderId,
            selectionMode = isSelectionMode,
            swipeOpen = folderId != null && folderId == openSwipeFolderId,
            showPinnedIndicator = showPinnedIndicator,
            onSwipeOpenChange = { isOpen ->
                if (folderId != null) {
                    onSwipeFolderChange(if (isOpen) folderId else null)
                }
            },
            onClick = {
                handleFolderHubItemClick(
                    item = item,
                    isSelectionMode = isSelectionMode,
                    hasOpenSwipe = openSwipeFolderId != null,
                    onSwipeFolderChange = onSwipeFolderChange,
                    onFolderClick = onFolderClick,
                    onSystemUnfiledClick = onSystemUnfiledClick,
                    onFolderSelectionChange = onFolderSelectionChange
                )
            },
            onLongClick = {
                onSwipeFolderChange(null)
                item.folder?.let { folder -> onFolderSelectionChange(folder.id) }
            },
            onOptionsClick = {
                onSwipeFolderChange(null)
                item.folder?.let(onFolderOptionsClick)
            }
        )
    }
}

private fun handleFolderHubItemClick(
    item: FolderHubItemUiModel,
    isSelectionMode: Boolean,
    hasOpenSwipe: Boolean,
    onSwipeFolderChange: (Long?) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onSystemUnfiledClick: () -> Unit,
    onFolderSelectionChange: (Long) -> Unit
) {
    if (!isSelectionMode && hasOpenSwipe) {
        onSwipeFolderChange(null)
        return
    }
    item.folder?.let { folder ->
        if (isSelectionMode) {
            onFolderSelectionChange(folder.id)
        } else {
            onFolderClick(folder)
        }
        return
    }
    if (!isSelectionMode && item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
        onSystemUnfiledClick()
    }
}

internal fun isFoldersRootWithoutCustomFoldersVisible(
    isLoading: Boolean,
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    customFolderCount: Int
): Boolean =
    !isLoading &&
        !isSearchActive &&
        activeQuickFilter == null &&
        showFilters.isEmpty() &&
        customFolderCount == 0

private fun shouldUsePinnedFolderSections(
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    items: List<FolderHubItemUiModel>
): Boolean =
    !isSearchActive &&
        activeQuickFilter == null &&
        showFilters.isEmpty() &&
        splitPinnedFolderSections(items).pinnedItems.isNotEmpty()

internal fun folderRootListIndexForFolder(
    folderId: Long,
    visibleItems: List<FolderHubItemUiModel>,
    hasShortcutRow: Boolean,
    usePinnedSections: Boolean
): Int {
    val contentStartIndex = if (hasShortcutRow) 3 else 2
    if (!usePinnedSections) {
        val folderIndex = visibleItems.indexOfFirst { it.folder?.id == folderId }.coerceAtLeast(0)
        return contentStartIndex + folderIndex
    }

    val sections = splitPinnedFolderSections(visibleItems)
    val pinnedItems = sections.pinnedItems
    val regularItems = sections.regularItems
    val pinnedIndex = pinnedItems.indexOfFirst { it.folder?.id == folderId }
    if (pinnedIndex >= 0) {
        return contentStartIndex + 1 + pinnedIndex
    }

    val regularIndex = regularItems.indexOfFirst { it.folder?.id == folderId }.coerceAtLeast(0)
    val pinnedHeader = if (pinnedItems.isNotEmpty()) 1 else 0
    val otherHeader = if (pinnedItems.isNotEmpty() && regularItems.isNotEmpty()) 1 else 0
    return contentStartIndex + pinnedHeader + pinnedItems.size + otherHeader + regularIndex
}

private const val FolderCreateFromSearchTimeoutMillis = 1_500L
private const val FolderCreateFromSearchPollMillis = 50L
private const val FolderCreatedHighlightMillis = 1_200L
