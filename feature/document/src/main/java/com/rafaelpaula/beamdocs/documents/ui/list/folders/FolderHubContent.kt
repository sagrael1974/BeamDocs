package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.preferences.FolderViewMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.components.CompactPillControl
import com.rafaelpaula.beamdocs.core.ui.components.PremiumRow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private object FolderHubRhythm {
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
    val smartPrimaryChipMinWidth = 112.dp
    val smartPrimaryChipMaxWidth = 144.dp
    val smartSecondaryChipMinWidth = 88.dp
    val smartSecondaryChipMaxWidth = 116.dp
    val smartPrimaryMarkSize = 24.dp
    val smartSecondaryMarkSize = 18.dp
    val smartRailFadeWidth = 28.dp
    val smartRailVisualHeight = 40.dp
    val folderRowMinHeight = 68.dp
    val folderGridTileMinHeight = 96.dp
    val createFolderRowMinHeight = 64.dp
    val createFolderIconContainer = 36.dp
    val folderRevealWidth = 104.dp
    val folderTrailingWidth = BeamUi.minTouchTarget
    const val customFolderHintThreshold = 3
}

private const val FolderGridColumns = 2

@Composable
fun FolderHubContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    reminders: List<DocumentReminderUiModel>,
    folderViewMode: FolderViewMode,
    isLoading: Boolean = false,
    searchQuery: String = "",
    searchUiState: FolderHubSearchUiState = FolderHubSearchUiState(rawQuery = searchQuery),
    folderCreatedFromSearch: FolderHubCreatedFolderEvent? = null,
    tabReselectionVersion: Int = 0,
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
    onFolderViewModeChange: (FolderViewMode) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFolderFromSearch: (String) -> Unit = {}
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
    val foldersName = stringResource(R.string.folders)
    val remindersName = stringResource(R.string.reminders_screen_title)
    val hub = remember(documents, folders, reminders, unfiledName, foldersName, remindersName) {
        FolderHubUiMapper.map(
            documents = documents,
            folders = folders,
            reminders = reminders,
            unfiledName = unfiledName,
            foldersName = foldersName,
            remindersName = remindersName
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
    val organizerHeroState = organizerHeroStateFor(unfiledDocumentCount = unfiledDocumentCount)
    val query = searchQuery.trim()
    val isSearchActive = searchActive || query.isNotBlank()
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
    val isEmptyRootState = !isSearchActive && activeQuickFilter == null && folderShowFilters.isEmpty() && customItems.isEmpty() && query.isBlank()
    val hasAnyDocuments = hub.summary.totalDocuments > 0
    var selectedFolderIds by remember { mutableStateOf(emptySet<Long>()) }
    var openSwipeFolderId by remember { mutableStateOf<Long?>(null) }
    var searchFieldFocused by remember { mutableStateOf(false) }
    var highlightedFolderId by remember { mutableStateOf<Long?>(null) }
    val searchFocusManager = LocalFocusManager.current
    BackHandler(enabled = searchFieldFocused) {
        searchFocusManager.clearFocus()
    }
    BackHandler(enabled = !searchFieldFocused && query.isNotBlank()) {
        onSearchQueryChange("")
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
        val latestFolderViewMode by rememberUpdatedState(folderViewMode)
        val latestRootFolderStartIndex by rememberUpdatedState(
            folderRootListIndexForFolder(
                folderIndex = 0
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
            val index = withTimeoutOrNull<Int>(FolderCreateFromSearchTimeoutMillis) {
                var currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                    item.folder?.id == created.folder.id
                }
                while (currentIndex < 0) {
                    delay(FolderCreateFromSearchPollMillis)
                    currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                        item.folder?.id == created.folder.id
                    }
                }
                currentIndex
            } ?: return@LaunchedEffect
            val listRowIndex = if (latestFolderViewMode == FolderViewMode.GRID) {
                index / FolderGridColumns
            } else {
                index
            }
            latestListState.animateScrollToItem(index = latestRootFolderStartIndex + listRowIndex)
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
                    if (shouldShowOrganizerHero(isSearchActive = isSearchActive, isLoading = isLoading)) {
                        item(key = "folder_organizer_summary") {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.folders_unfiled_summary,
                                    unfiledDocumentCount,
                                    unfiledDocumentCount
                                ),
                                style = BeamType.cardMeta,
                                color = BeamColors.current.textSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(FolderHubRhythm.headerToContentGap))
                            FolderHubOrganizerHero(
                                state = organizerHeroState,
                                onSortNowClick = {
                                    onDocumentListFilterSelected(DocumentListFilter.UNASSIGNED)
                                }
                            )
                            if (!isLoading && savedReminderCount > 0) {
                                Spacer(modifier = Modifier.height(FolderHubRhythm.closeGap))
                                FolderHubReminderCompactRow(
                                    reminders = reminders,
                                    onClick = onViewAllRemindersClick
                                )
                            }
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
                            folderViewMode = folderViewMode,
                            onSearchExpand = {
                                searchFieldFocused = true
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
                            onViewModeToggle = {
                                onFolderViewModeChange(folderViewMode.toggle())
                            },
                            onCreateFolderClick = {
                                showCreateFolderSheet = true
                            }
                        )
                        AnimatedVisibility(
                            visible = searchActive || searchQuery.isNotBlank() || searchFieldFocused,
                            enter = fadeIn(animationSpec = BeamMotion.fast()) +
                                expandVertically(animationSpec = BeamMotion.fast()),
                            exit = fadeOut(animationSpec = BeamMotion.fast()) +
                                shrinkVertically(animationSpec = BeamMotion.fast())
                        ) {
                            Column {
                                FolderHubSearchRow(
                                    query = searchQuery,
                                    searchFieldFocused = searchFieldFocused,
                                    requestFocusOnShow = searchFieldFocused,
                                    onQueryChange = onSearchQueryChange,
                                    onFocusChanged = { searchFieldFocused = it }
                                )
                                Spacer(modifier = Modifier.height(FolderHubRhythm.headerToContentGap))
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
                        if (folderViewMode == FolderViewMode.GRID) {
                            folderGridRows(
                                items = visibleFolderItems,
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
                        } else {
                            folderRows(
                                items = visibleFolderItems,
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
                        if (!isSearchActive && activeQuickFilter == null && folderShowFilters.isEmpty()) {
                            if (customItems.isNotEmpty() && customItems.size < FolderHubRhythm.customFolderHintThreshold) {
                                item(key = "custom_folder_growth_hint") {
                                    FolderHubCustomFolderHint()
                                }
                            }
                        }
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

private fun androidx.compose.foundation.lazy.LazyListScope.folderRows(
    items: List<FolderHubItemUiModel>,
    keyPrefix: String = "folder",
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

private fun androidx.compose.foundation.lazy.LazyListScope.folderGridRows(
    items: List<FolderHubItemUiModel>,
    keyPrefix: String = "folder_grid",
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
        items = items.chunked(FolderGridColumns),
        key = { rowItems ->
            rowItems.joinToString(
                separator = "-",
                prefix = "$keyPrefix-"
            ) { item -> "${item.kind.name}-${item.folder?.id ?: 0L}" }
        }
    ) { rowItems ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = FolderHubRhythm.folderRowGap),
            horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.cardGap)
        ) {
            rowItems.forEach { item ->
                val folderId = item.folder?.id
                FolderHubGridTile(
                    item = item,
                    selected = folderId != null && folderId in selectedFolderIds,
                    highlighted = folderId != null && folderId == highlightedFolderId,
                    modifier = Modifier.weight(1f),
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
            repeat(FolderGridColumns - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FolderHubGridTile(
    item: FolderHubItemUiModel,
    selected: Boolean,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    FolderHubItemSurface(
        item = item,
        minHeight = FolderHubRhythm.folderGridTileMinHeight,
        selected = selected,
        highlighted = highlighted,
        revealProgress = 0f,
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        onOptionsClick = onOptionsClick
    )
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

@Composable
private fun FolderHubSearchRow(
    query: String,
    searchFieldFocused: Boolean,
    requestFocusOnShow: Boolean,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    val palette = BeamColors.current
    val focusRequester = remember { FocusRequester() }
    val searchLabel = stringResource(R.string.folder_search_placeholder)
    LaunchedEffect(requestFocusOnShow) {
        if (requestFocusOnShow) {
            focusRequester.requestFocus()
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val searchInteractionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(BeamUi.minTouchTarget)
                .clickable(
                    interactionSource = searchInteractionSource,
                    indication = null,
                    onClick = { focusRequester.requestFocus() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FolderHubRhythm.searchControlHeight)
                    .clip(RoundedCornerShape(BeamRadius.lg))
                    .background(palette.surface)
                    .border(
                        width = BeamUi.borderHairline,
                        color = if (searchFieldFocused) palette.focusedBorder else palette.borderSoft,
                        shape = RoundedCornerShape(BeamRadius.lg)
                    )
                    .padding(start = BeamUi.space12, end = BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Search,
                    contentDescription = null,
                    tint = palette.textSub,
                    modifier = Modifier
                        .size(BeamUi.iconSm)
                        .clearAndSetSemantics {}
                )
                Spacer(Modifier.width(BeamUi.space8))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .semantics {
                            contentDescription = searchLabel
                        },
                    singleLine = true,
                    textStyle = BeamType.buttonLabel.copy(color = palette.text),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(palette.primary),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.folder_search_placeholder),
                                    style = BeamType.cardMeta,
                                    color = palette.textTertiary.copy(alpha = if (palette.isDark) 0.88f else 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(animationSpec = BeamMotion.fast()),
                    exit = fadeOut(animationSpec = BeamMotion.fast())
                ) {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            focusRequester.requestFocus()
                        },
                        modifier = Modifier.size(FolderHubRhythm.searchControlHeight)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Close,
                            contentDescription = stringResource(R.string.cd_search_clear),
                            tint = palette.textSub,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderHubFilterButton(
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>,
    onSortChange: (FolderUiSort) -> Unit,
    onShowFilterChange: (FolderHubShowFilter) -> Unit
) {
    var showSheet by remember { mutableStateOf(false) }
    val palette = BeamColors.current
    val filterLabel = stringResource(R.string.folder_filter_sort)
    Box(
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .clickable(
                role = Role.Button,
                onClick = { showSheet = true }
            )
            .semantics {
                contentDescription = filterLabel
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(FolderHubRhythm.searchControlHeight),
            color = palette.surface,
            contentColor = palette.textSub,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(
                width = BeamUi.borderHairline,
                color = palette.borderSoft
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = BeamIcons.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle = { BeamBottomSheetDragHandle() },
            shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
            containerColor = palette.surfaceHigh,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .padding(top = BeamUi.space4)
                    .padding(bottom = BeamUi.space24),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Text(
                    text = stringResource(R.string.folder_sort_filter_sheet_title),
                    style = BeamType.sectionTitle,
                    fontWeight = FontWeight.SemiBold
                )
                FolderHubSheetSectionTitle(text = stringResource(R.string.folder_sort_filter_section_sort))
                FolderUiSort.entries.forEach { option ->
                    FolderHubSheetSortRow(
                        label = stringResource(option.labelRes()),
                        selected = option == sort,
                        onClick = { onSortChange(option) }
                    )
                }
                Spacer(modifier = Modifier.height(BeamUi.space4))
                FolderHubSheetSectionTitle(text = stringResource(R.string.folder_sort_filter_section_show))
                FolderHubShowFilter.entries.forEach { option ->
                    FolderHubSheetFilterRow(
                        label = stringResource(option.labelRes()),
                        checked = option in showFilters,
                        onClick = { onShowFilterChange(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubSheetSectionTitle(text: String) {
    Text(
        text = text,
        style = BeamType.caption,
        fontWeight = FontWeight.SemiBold,
        color = BeamColors.current.textSub,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space8)
    )
}

@Composable
private fun FolderHubSheetSortRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        onClick = onClick,
        color = if (selected) stateLayer.selectedContainer else Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.md),
        border = if (selected) {
            BorderStroke(BeamUi.borderHairline, stateLayer.selectedBorder)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = BeamType.buttonLabel,
                color = if (selected) palette.text else palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FolderHubSheetFilterRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        onClick = onClick,
        color = if (checked) stateLayer.selectedContainer else Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.md),
        border = if (checked) {
            BorderStroke(BeamUi.borderHairline, stateLayer.selectedBorder)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = BeamType.buttonLabel,
                color = if (checked) palette.text else palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun FolderHubShowFilter.labelRes(): Int =
    when (this) {
        FolderHubShowFilter.PINNED_ONLY -> R.string.folder_show_filter_pinned_only
        FolderHubShowFilter.WITH_REMINDERS -> R.string.folder_show_filter_with_reminders
        FolderHubShowFilter.EMPTY_FOLDERS -> R.string.folder_show_filter_empty_folders
    }

private fun androidx.compose.foundation.lazy.LazyListScope.folderLoadingRows() {
    items(count = 4, key = { index -> "folder_loading_$index" }) { index ->
        FolderHubLoadingRow(index = index)
    }
}

@Composable
private fun FolderHubLibraryHeader(
    titleRes: Int,
    activeFilterCount: Int,
    onResetFilters: () -> Unit,
    folderViewMode: FolderViewMode,
    onSearchExpand: () -> Unit,
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>,
    showSort: Boolean,
    onSortChange: (FolderUiSort) -> Unit,
    onShowFilterChange: (FolderHubShowFilter) -> Unit,
    onViewModeToggle: () -> Unit,
    onCreateFolderClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = BeamUi.space4),
        horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = FolderHubRhythm.sectionHeaderHeight),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(titleRes),
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (activeFilterCount > 0) {
                TextButton(
                    onClick = onResetFilters,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.heightIn(min = 28.dp)
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.folders_active_filters_status,
                            activeFilterCount,
                            activeFilterCount
                        ),
                        style = BeamType.caption,
                        color = BeamColors.current.textSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        FolderHubToolButton(
            icon = BeamIcons.Search,
            contentDescription = stringResource(R.string.folder_search_placeholder),
            onClick = onSearchExpand
        )
        if (showSort) {
            FolderHubFilterButton(
                sort = sort,
                showFilters = showFilters,
                onSortChange = onSortChange,
                onShowFilterChange = onShowFilterChange
            )
        }
        FolderHubToolButton(
            icon = if (folderViewMode == FolderViewMode.LIST) BeamIcons.Selection else BeamIcons.Reorder,
            contentDescription = stringResource(
                if (folderViewMode == FolderViewMode.LIST) {
                    R.string.cd_folder_view_grid
                } else {
                    R.string.cd_folder_view_list
                }
            ),
            onClick = onViewModeToggle
        )
        FolderHubAddFolderButton(onClick = onCreateFolderClick)
    }
}

@Composable
private fun FolderHubToolButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .size(FolderHubRhythm.sectionHeaderActionHeight)
                .semantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                },
            color = palette.surface,
            contentColor = palette.textSub,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}

@Composable
private fun FolderHubSectionHeader(
    title: String
) {
    Text(
        text = title,
        style = BeamType.cardTitle,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .semantics { heading() }
            .padding(top = BeamUi.space8, bottom = FolderHubRhythm.headerToContentGap)
    )
}

@Composable
private fun FolderHubOrganizerHero(
    state: FolderOrganizerHeroState,
    onSortNowClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.xl),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(FolderHubRhythm.cardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(BeamRadius.lg),
                    color = if (state.hasPrimaryAction) palette.primaryCont else palette.surfaceMuted,
                    contentColor = if (state.hasPrimaryAction) palette.primary else palette.iconSecondary,
                    border = if (state.hasPrimaryAction) {
                        null
                    } else {
                        BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.hasPrimaryAction) BeamIcons.Archive else BeamIcons.Check,
                            contentDescription = null,
                            modifier = Modifier
                                .size(BeamUi.iconMd)
                                .clearAndSetSemantics {}
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = if (state.hasPrimaryAction) {
                            pluralStringResource(
                                R.plurals.folders_organizer_hero_waiting_title,
                                state.unfiledDocumentCount,
                                state.unfiledDocumentCount
                            )
                        } else {
                            stringResource(R.string.folders_organizer_hero_done_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            if (state.hasPrimaryAction) {
                                R.string.folders_organizer_hero_waiting_body
                            } else {
                                R.string.folders_organizer_hero_done_body
                            }
                        ),
                        style = BeamType.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (state.hasPrimaryAction) {
                Button(
                    onClick = onSortNowClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.folders_organizer_hero_sort_now),
                        style = BeamType.buttonLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubReminderCompactRow(
    reminders: List<DocumentReminderUiModel>,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val today = remember { LocalDate.now() }
    val statusText = attentionReminderStatus(reminders = reminders, today = today).localizedText()
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = palette.surfaceMuted,
        contentColor = palette.textSub,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = FolderHubRhythm.cardHorizontalPadding, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconSm)
                    .clearAndSetSemantics {}
            )
            Text(
                text = stringResource(R.string.folders_reminder_compact_status, statusText),
                style = BeamType.cardMeta,
                color = palette.textSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = BeamIcons.ChevronRight,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier
                    .size(BeamUi.iconSm)
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun FolderAttentionStatus.localizedText(): String =
    pluralRes?.let { res ->
        pluralStringResource(res, quantity, quantity, secondaryQuantity)
    } ?: stringResource(checkNotNull(stringRes))

internal data class FolderAttentionStatus(
    val icon: ImageVector,
    @StringRes val stringRes: Int? = null,
    @PluralsRes val pluralRes: Int? = null,
    val quantity: Int = 0,
    val secondaryQuantity: Int = 0
)

internal fun attentionReminderStatus(
    reminders: List<DocumentReminderUiModel>,
    today: LocalDate
): FolderAttentionStatus {
    val nearest = reminders.minByOrNull { it.dueDateIso }
    val dueDate = nearest?.dueDateIso?.toLocalDateOrNull()
    val status = dueDate?.toAttentionReminderStatus(today) ?: nearest?.status
    return when (status) {
        ReminderStatus.OVERDUE -> FolderAttentionStatus(
            icon = BeamIcons.Warning,
            stringRes = R.string.folders_attention_status_due_overdue
        )
        ReminderStatus.TODAY -> FolderAttentionStatus(
            icon = BeamIcons.Reminder,
            stringRes = R.string.folders_attention_status_due_today
        )
        ReminderStatus.TOMORROW -> FolderAttentionStatus(
            icon = BeamIcons.Reminder,
            stringRes = R.string.folders_attention_status_due_tomorrow
        )
        ReminderStatus.UPCOMING -> FolderAttentionStatus(
            icon = BeamIcons.Reminder,
            pluralRes = R.plurals.folders_attention_status_due_in_days,
            quantity = dueDate?.let { ChronoUnit.DAYS.between(today, it).toInt().coerceAtLeast(2) } ?: 2
        )
        ReminderStatus.LATER, null -> FolderAttentionStatus(
            icon = BeamIcons.Reminder,
            stringRes = R.string.folders_attention_status_due_later
        )
    }
}

internal fun attentionUnfiledStatus(
    unfiledDocuments: List<DocumentUiModel>,
    today: LocalDate,
    zoneId: ZoneId
): FolderAttentionStatus {
    val oldest = unfiledDocuments
        .filter { it.createdAtMillis > 0L }
        .minByOrNull { it.createdAtMillis }
    val oldestDate = oldest?.createdAtMillis?.toLocalDate(zoneId)
    val ageDays = oldestDate?.let { ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0) } ?: 0
    return if (ageDays == 0) {
        FolderAttentionStatus(
            icon = BeamIcons.Document,
            pluralRes = R.plurals.folders_attention_status_unfiled_today,
            quantity = unfiledDocuments.size
        )
    } else {
        FolderAttentionStatus(
            icon = BeamIcons.Document,
            pluralRes = R.plurals.folders_attention_status_unfiled_age_days,
            quantity = unfiledDocuments.size,
            secondaryQuantity = ageDays
        )
    }
}

private fun LocalDate.toAttentionReminderStatus(today: LocalDate): ReminderStatus =
    when {
        isBefore(today) -> ReminderStatus.OVERDUE
        isEqual(today) -> ReminderStatus.TODAY
        isEqual(today.plusDays(1)) -> ReminderStatus.TOMORROW
        !isAfter(today.plusDays(7)) -> ReminderStatus.UPCOMING
        else -> ReminderStatus.LATER
    }

private fun String.toLocalDateOrNull(): LocalDate? =
    runCatching { LocalDate.parse(this) }.getOrNull()

private fun Long.toLocalDate(zoneId: ZoneId): LocalDate =
    Instant.ofEpochMilli(this).atZone(zoneId).toLocalDate()

@Composable
private fun FolderHubSmartRailSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        FolderHubSkeletonBlock(
            modifier = Modifier
                .width(FolderHubRhythm.smartPrimaryChipMaxWidth)
                .height(BeamUi.chipHeight)
        )
        FolderHubSkeletonBlock(
            modifier = Modifier
                .width(FolderHubRhythm.smartPrimaryChipMinWidth)
                .height(BeamUi.chipHeight)
        )
        FolderHubSkeletonBlock(
            modifier = Modifier
                .width(FolderHubRhythm.smartSecondaryChipMinWidth)
                .height(BeamUi.chipHeight)
        )
    }
}

@Composable
private fun FolderHubLoadingRow(index: Int) {
    val palette = BeamColors.current
    val titleWidth = when (index % 3) {
        0 -> 0.76f
        1 -> 0.58f
        else -> 0.68f
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = FolderHubRhythm.folderRowGap),
        color = Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.30f else 0.26f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FolderHubRhythm.folderRowMinHeight)
                .padding(
                    horizontal = FolderHubRhythm.cardHorizontalPadding,
                    vertical = FolderHubRhythm.folderRowVerticalPadding
                ),
            horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderHubSkeletonBlock(
                modifier = Modifier.size(36.dp),
                radius = BeamRadius.md
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap)
            ) {
                FolderHubSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(titleWidth)
                        .height(BeamUi.space16)
                )
                FolderHubSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(0.42f)
                        .height(BeamUi.space12)
                )
            }
            FolderHubSkeletonBlock(
                modifier = Modifier
                    .width(FolderHubRhythm.folderTrailingWidth)
                    .height(BeamUi.minTouchTarget),
                radius = BeamRadius.pill
            )
        }
    }
}

@Composable
private fun FolderHubSkeletonBlock(
    modifier: Modifier,
    radius: Dp = BeamRadius.sm
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.48f else 0.82f))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateFolderBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = BeamColors.current
    var folderName by remember { mutableStateOf("") }
    val trimmedName = folderName.trim()
    val isError = folderName.length > MAX_FOLDER_NAME_LENGTH
    val canCreateFolder = trimmedName.isNotEmpty() && !isError
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
                .padding(top = BeamUi.space4)
                .padding(bottom = BeamUi.space32),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Text(
                text = stringResource(R.string.new_folder_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = folderName,
                onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) folderName = it },
                label = { Text(stringResource(R.string.folder_name_label)) },
                singleLine = true,
                isError = isError,
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                isError -> stringResource(R.string.error_folder_name_too_long)
                                trimmedName.isEmpty() -> stringResource(R.string.rename_empty_error)
                                else -> stringResource(R.string.smart_create_folder)
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(BeamUi.space8))
                        Text(
                            text = "${folderName.length}/$MAX_FOLDER_NAME_LENGTH",
                            textAlign = TextAlign.End
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.pill)
                ) {
                    Text(text = stringResource(R.string.cancel))
                }
                Button(
                    onClick = { onConfirm(trimmedName) },
                    enabled = canCreateFolder,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                        disabledContainerColor = palette.surfaceMuted,
                        disabledContentColor = palette.textMuted
                    )
                ) {
                    Text(text = stringResource(R.string.smart_create_folder))
                }
            }
        }
    }
}

@Composable
private fun CreateFolderListRow(
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val containerColor by animateColorAsState(
        targetValue = if (isPressed) palette.pressedSurface else palette.surface,
        animationSpec = BeamMotion.fast(),
        label = "create_folder_row_container"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = FolderHubRhythm.cardGap)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        color = containerColor,
        contentColor = palette.primary,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(
            BeamUi.borderThin,
            palette.borderSoft
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FolderHubRhythm.createFolderRowMinHeight)
                .padding(horizontal = FolderHubRhythm.cardHorizontalPadding, vertical = FolderHubRhythm.cardVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(FolderHubRhythm.createFolderIconContainer)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .border(
                        width = BeamUi.borderHairline,
                        color = if (palette.isDark) palette.primary.copy(alpha = 0.56f) else palette.borderSoft,
                        shape = RoundedCornerShape(BeamRadius.pill)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.FolderPlus,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier
                        .size(BeamUi.iconMd)
                        .clearAndSetSemantics {}
                )
            }
            Text(
                text = stringResource(R.string.new_folder_title),
                style = BeamType.buttonLabel,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FolderHubSmartRail(
    collections: List<FolderSmartCollectionUiModel>,
    documentCount: Int,
    onAllSelected: () -> Unit,
    onTargetSelected: (FolderSmartCollectionTarget) -> Unit
) {
    val scrollState = rememberScrollState()
    val palette = BeamColors.current
    Column(verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)) {
        Box(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                FolderNavigationChip(
                    label = stringResource(R.string.documents_header),
                    count = documentCount,
                    onClick = onAllSelected
                )
                collections.forEach { collection ->
                    FolderNavigationChip(
                        collection = collection,
                        onClick = { onTargetSelected(collection.target) }
                    )
                }
                // Reserve the fade width so the last shortcut is never obscured at rest.
                Spacer(modifier = Modifier.width(FolderHubRhythm.smartRailFadeWidth))
            }
            if (scrollState.maxValue > scrollState.value) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(FolderHubRhythm.smartRailFadeWidth)
                        .height(BeamUi.minTouchTarget)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.bg
                                )
                            )
                        )
                )
            }
            if (scrollState.value > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(FolderHubRhythm.smartRailFadeWidth)
                        .height(BeamUi.minTouchTarget)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    palette.bg,
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun FolderNavigationChip(
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FolderNavigationChipSurface(
        label = label,
        count = count,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun FolderNavigationChip(
    collection: FolderSmartCollectionUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FolderNavigationChipSurface(
        label = stringResource(collection.labelRes),
        count = collection.count,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun FolderNavigationChipSurface(
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    CompactPillControl(
        onClick = onClick,
        modifier = modifier,
        visualHeight = FolderHubRhythm.smartRailVisualHeight,
        description = "$label, ${pluralStringResource(R.plurals.folder_document_count, count, count)}",
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = label,
            style = BeamType.caption.copy(letterSpacing = 0.04.em),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = "($count)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        Icon(
            imageVector = BeamIcons.ChevronRight,
            contentDescription = null,
            tint = palette.textSub,
            modifier = Modifier
                .size(BeamUi.iconSm)
                .clearAndSetSemantics {}
        )
    }
}

@Composable
private fun FolderHubActivityPanel(
    rows: List<FolderActivityUiModel>,
    onTargetSelected: (FolderActivityTarget) -> Unit
) {
    if (rows.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BeamColors.current.surfaceMuted.copy(alpha = if (BeamColors.current.isDark) 0.40f else 0.46f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamColors.current.borderSoft.copy(alpha = 0.44f))
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = FolderHubRhythm.cardHorizontalPadding,
                vertical = FolderHubRhythm.cardVerticalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap)
        ) {
            Text(
                text = stringResource(R.string.folders_activity_title),
                style = BeamType.caption.copy(letterSpacing = 0.04.em),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            rows.take(3).forEachIndexed { index, row ->
                FolderHubActivityRow(
                    row = row,
                    onClick = {
                        row.target?.let(onTargetSelected)
                    }
                )
                if (index < rows.take(3).lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(BeamUi.borderHairline)
                            .background(BeamColors.current.borderSoft.copy(alpha = 0.16f))
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubActivityRow(
    row: FolderActivityUiModel,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val target = row.target
    val containerColor by animateColorAsState(
        targetValue = if (isPressed && target != null) {
            BeamColors.current.pressedSurface
        } else {
            Color.Transparent
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_activity_row_container"
    )
    val rowModifier = if (target != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick
        )
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .clip(RoundedCornerShape(BeamRadius.md))
            .background(containerColor)
            .then(rowModifier)
            .padding(vertical = BeamUi.space4),
        horizontalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FolderDocumentMark(
            type = row.kind.toDocumentMarkType(),
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { alpha = 0.50f }
                .clearAndSetSemantics {}
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap)
        ) {
            Text(
                text = row.title,
                style = BeamType.caption,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(row.actionRes, row.place, row.timeLabel),
                style = BeamType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderHubAddFolderButton(
    onClick: () -> Unit
) {
    FolderHubToolButton(
        icon = BeamIcons.Add,
        contentDescription = stringResource(R.string.cd_create_folder),
        onClick = onClick
    )
}

@Composable
private fun FolderHubSelectionBar(
    selectedCount: Int,
    totalCount: Int,
    selectedSingleFolder: FolderItem?,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOptionsClick: (FolderItem) -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    var overflowExpanded by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = FolderHubRhythm.sectionGap),
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = stateLayer.selectedContainer,
                contentColor = palette.primary,
                shape = RoundedCornerShape(BeamRadius.pill),
                border = BorderStroke(
                    BeamUi.borderHairline,
                    stateLayer.selectedBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = BeamIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Text(
                        text = stringResource(R.string.selection_count, selectedCount),
                        style = BeamType.chipLabel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onClearSelection,
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
            ) {
                Text(
                    text = stringResource(R.string.folder_selection_clear),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selectedCount < totalCount) {
                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier.size(BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = BeamIcons.Selection,
                        contentDescription = stringResource(R.string.folder_selection_select_all)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { overflowExpanded = true },
                    modifier = Modifier.size(BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = BeamIcons.MoreVertical,
                        contentDescription = stringResource(R.string.folder_selection_more)
                    )
                }
                BeamDropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false }
                ) {
                    BeamMenuRow(
                        icon = BeamIcons.MoreVertical,
                        label = stringResource(R.string.folder_selection_options),
                        enabled = selectedSingleFolder != null,
                        onClick = {
                            overflowExpanded = false
                            selectedSingleFolder?.let(onOptionsClick)
                        }
                    )
                    BeamMenuRow(
                        icon = BeamIcons.Selection,
                        label = stringResource(R.string.folder_selection_select_all),
                        enabled = selectedCount < totalCount,
                        onClick = {
                            overflowExpanded = false
                            onSelectAll()
                        }
                    )
                    BeamMenuRow(
                        icon = BeamIcons.Close,
                        label = stringResource(R.string.folder_selection_clear),
                        onClick = {
                            overflowExpanded = false
                            onClearSelection()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubRow(
    item: FolderHubItemUiModel,
    selected: Boolean,
    highlighted: Boolean,
    selectionMode: Boolean,
    swipeOpen: Boolean,
    onSwipeOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val isCustomFolder = item.kind == FolderHubItemKind.CUSTOM_FOLDER
    FolderHubSwipeRevealRow(
        enabled = isCustomFolder && !selectionMode,
        isOpen = swipeOpen,
        onOpenChange = onSwipeOpenChange,
        onOptionsClick = onOptionsClick,
        modifier = Modifier.padding(bottom = FolderHubRhythm.folderRowGap)
    ) { revealProgress, closeReveal, revealOpen ->
        FolderHubItemSurface(
            item = item,
            minHeight = FolderHubRhythm.folderRowMinHeight,
            selected = selected,
            highlighted = highlighted,
            revealProgress = revealProgress,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (revealOpen) {
                    closeReveal()
                } else {
                    onClick()
                }
            },
            onLongClick = onLongClick,
            onOptionsClick = onOptionsClick
        )
    }
}

@Composable
private fun FolderHubSwipeRevealRow(
    enabled: Boolean,
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Float, () -> Unit, Boolean) -> Unit
) {
    val revealWidth = FolderHubRhythm.folderRevealWidth
    val revealOverlap = BeamUi.space16
    val revealSurfaceWidth = revealWidth + revealOverlap
    val revealWidthPx = with(LocalDensity.current) { revealWidth.toPx() }
    val updatedIsOpen by rememberUpdatedState(isOpen)
    val updatedOnOpenChange by rememberUpdatedState(onOpenChange)
    val updatedOnOptionsClick by rememberUpdatedState(onOptionsClick)
    var offsetPx by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragStartedOpen by remember { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = if (enabled) offsetPx else 0f,
        animationSpec = BeamMotion.fast(),
        label = "folder_swipe_reveal_offset"
    )
    val revealProgress = if (revealWidthPx > 0f) {
        (-animatedOffsetPx / revealWidthPx).coerceIn(0f, 1f)
    } else {
        0f
    }
    val revealVisibleWidth = if (revealProgress > 0f) {
        revealSurfaceWidth * revealProgress
    } else {
        0.dp
    }
    val revealContentAlpha = ((revealProgress - 0.10f) / 0.90f).coerceIn(0f, 1f)
    val palette = BeamColors.current
    val closeReveal = {
        offsetPx = 0f
        updatedOnOpenChange(false)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(enabled, revealWidthPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragStartedOpen = updatedIsOpen
                        if (updatedIsOpen) {
                            offsetPx = -revealWidthPx
                        }
                        updatedOnOpenChange(true)
                    },
                    onDragEnd = {
                        isDragging = false
                        val shouldOpen = offsetPx <= -revealWidthPx * 0.60f
                        offsetPx = if (shouldOpen) {
                            -revealWidthPx
                        } else {
                            0f
                        }
                        updatedOnOpenChange(shouldOpen)
                    },
                    onDragCancel = {
                        isDragging = false
                        offsetPx = if (dragStartedOpen) -revealWidthPx else 0f
                        updatedOnOpenChange(dragStartedOpen)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx = (offsetPx + dragAmount).coerceIn(-revealWidthPx, 0f)
                    }
                )
            }
    ) {
        content(revealProgress, closeReveal, isOpen || revealProgress > 0.02f)
        Surface(
            onClick = {
                offsetPx = 0f
                updatedOnOpenChange(false)
                updatedOnOptionsClick()
            },
            enabled = revealProgress > 0.88f,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(revealVisibleWidth)
                .heightIn(min = FolderHubRhythm.folderRowMinHeight),
            color = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.86f else 0.72f),
            contentColor = palette.primary,
            shape = RoundedCornerShape(
                topStart = 0.dp,
                topEnd = BeamRadius.lg,
                bottomEnd = BeamRadius.lg,
                bottomStart = 0.dp
            ),
            border = null
        ) {
            Box(
                modifier = Modifier
                    .width(revealSurfaceWidth)
                    .heightIn(min = FolderHubRhythm.folderRowMinHeight)
                    .graphicsLayer { alpha = revealContentAlpha },
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    modifier = Modifier
                        .width(revealWidth)
                        .padding(horizontal = BeamUi.space12, vertical = FolderHubRhythm.folderRowVerticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = BeamIcons.MoreVertical,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                    Text(
                        text = stringResource(R.string.folder_swipe_options),
                        style = BeamType.caption,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    LaunchedEffect(enabled, isOpen, revealWidthPx) {
        if (!enabled) {
            offsetPx = 0f
        } else if (!isDragging) {
            offsetPx = if (isOpen) -revealWidthPx else 0f
        }
    }
}

@Composable
private fun FolderSelectionIndicator(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) palette.primary else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_container"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.primary else palette.borderSoft,
        animationSpec = BeamMotion.fast(),
        label = "folder_selection_indicator_border"
    )
    Surface(
        modifier = modifier.size(24.dp),
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        if (selected) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                modifier = Modifier
                    .padding(BeamUi.space4)
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun rememberFolderCardSurfaceState(
    isPressed: Boolean,
    isHovered: Boolean,
    isFocused: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean = false,
    containerLabel: String,
    borderLabel: String,
    scaleLabel: String
): FolderCardSurfaceState {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val containerColor by animateColorAsState(
        targetValue = when {
            isPressed -> stateLayer.pressedContainer
            isSelected -> stateLayer.selectedContainer
            isHighlighted -> stateLayer.selectedContainer
            isFocused -> stateLayer.selectedContainer
            isHovered -> palette.surfaceMuted
            else -> palette.surface
        },
        animationSpec = BeamMotion.fast(),
        label = containerLabel
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> stateLayer.focusedBorder
            isSelected -> stateLayer.selectedBorder
            isHighlighted -> stateLayer.selectedBorder
            isHovered -> palette.borderSoft
            else -> Color.Transparent
        },
        animationSpec = BeamMotion.fast(),
        label = borderLabel
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.992f else 1f,
        animationSpec = BeamMotion.springCritical(),
        label = scaleLabel
    )
    return FolderCardSurfaceState(
        containerColor = containerColor,
        borderColor = borderColor,
        scale = scale
    )
}

@Composable
private fun rememberSmartCollectionSurfaceState(
    isPressed: Boolean,
    isHovered: Boolean,
    isFocused: Boolean,
    isSelected: Boolean,
    isPrimary: Boolean
): SmartCollectionSurfaceState {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val containerColor by animateColorAsState(
        targetValue = when {
            isPressed -> stateLayer.pressedContainer
            isSelected -> stateLayer.selectedContainer
            isHovered && isPrimary -> stateLayer.primaryHoveredContainer
            isPrimary -> stateLayer.primaryRestingContainer
            else -> Color.Transparent
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_smart_chip_container"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> stateLayer.focusedBorder
            isSelected -> stateLayer.selectedBorder
            isPrimary -> stateLayer.primaryBorder
            else -> stateLayer.neutralBorder
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_smart_chip_border"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isSelected -> palette.primary
            isPrimary -> palette.text
            else -> stateLayer.secondaryContent
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_smart_chip_content"
    )
    val metaColor by animateColorAsState(
        targetValue = when {
            isSelected -> palette.primary.copy(alpha = 0.72f)
            isPrimary -> stateLayer.secondaryMeta
            else -> stateLayer.tertiaryMeta
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_smart_chip_meta"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.992f else 1f,
        animationSpec = BeamMotion.springCritical(),
        label = "folder_smart_chip_scale"
    )
    return SmartCollectionSurfaceState(
        shape = RoundedCornerShape(if (isPrimary) BeamRadius.lg else BeamRadius.md),
        containerColor = containerColor,
        borderColor = borderColor,
        contentColor = contentColor,
        metaColor = metaColor,
        indicatorColor = palette.primary,
        scale = scale
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderHubItemSurface(
    item: FolderHubItemUiModel,
    minHeight: Dp,
    selected: Boolean,
    highlighted: Boolean,
    revealProgress: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    val isPinned = item.isPinned && !isSystemFolder
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val folderVisual = rememberFolderVisual(item)
    val folderAccentContent = folderVisual.contentColor
    val surfaceState = rememberFolderCardSurfaceState(
        isPressed = isPressed,
        isHovered = isHovered,
        isFocused = isFocused,
        isSelected = selected,
        isHighlighted = highlighted,
        containerLabel = "folder_hub_card_container",
        borderLabel = "folder_hub_card_border",
        scaleLabel = "folder_hub_card_scale"
    )
    val trailingRadius by animateDpAsState(
        targetValue = if (!isSystemFolder && revealProgress > 0.06f) {
            BeamRadius.sm
        } else {
            BeamRadius.md
        },
        animationSpec = BeamMotion.fast(),
        label = "folder_hub_card_trailing_radius"
    )
    val rowShape = RoundedCornerShape(
        topStart = BeamRadius.md,
        topEnd = trailingRadius,
        bottomEnd = trailingRadius,
        bottomStart = BeamRadius.md
    )
    val optionsAlpha = (1f - revealProgress * 1.8f).coerceIn(0f, 1f)
    val documentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        item.documentCount,
        item.documentCount
    )
    val metaLabel = folderMetaLabel(
        item = item,
        documentCountLabel = documentCountLabel
    )
    val pinnedLabel = stringResource(R.string.folder_pinned)
    val cardDescription = buildString {
        append(item.name)
        append(". ")
        append(metaLabel)
        if (selected) {
            append(". ")
            append(stringResource(R.string.cd_document_selected))
        }
        if (isPinned) {
            append(". ")
            append(pinnedLabel)
        }
    }
    PremiumRow(
        modifier = modifier
            .scale(surfaceState.scale)
            .hoverable(interactionSource = interactionSource)
            .focusable(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = cardDescription
        },
        selected = selected,
        shape = rowShape,
        containerColor = surfaceState.containerColor,
        borderColor = surfaceState.borderColor,
        shadowElevation = BeamUi.documentCardShadowElevation
    ) {
        FolderHubRowContent(
            item = item,
            isSystemFolder = isSystemFolder,
            isPinned = isPinned,
            folderVisual = folderVisual,
            folderAccentContent = folderAccentContent,
            metaLabel = metaLabel,
            minHeight = minHeight,
            selected = selected,
            revealProgress = revealProgress,
            optionsAlpha = optionsAlpha,
            onOptionsClick = onOptionsClick
        )
    }
}

@Composable
private fun folderMetaLabel(
    item: FolderHubItemUiModel,
    documentCountLabel: String
): String {
    return when (folderRootMetaKind(item.documentCount)) {
        FolderRootMetaKind.DOCUMENT_COUNT -> documentCountLabel
        FolderRootMetaKind.EMPTY -> stringResource(R.string.folder_empty_root_meta)
    }
}

@Composable
private fun formatFolderRelativeActivity(millis: Long): String {
    val zoneId = ZoneId.systemDefault()
    val activityDate = millis.toLocalDate(zoneId)
    val today = LocalDate.now(zoneId)
    val days = ChronoUnit.DAYS.between(activityDate, today).coerceAtLeast(0)
    return when (days) {
        0L -> stringResource(R.string.folder_activity_today)
        1L -> stringResource(R.string.folder_activity_yesterday)
        else -> pluralStringResource(
            R.plurals.folder_activity_days_ago,
            days.toInt(),
            days.toInt()
        )
    }
}

@Composable
private fun FolderHubRowContent(
    item: FolderHubItemUiModel,
    isSystemFolder: Boolean,
    isPinned: Boolean,
    folderVisual: FolderVisual,
    folderAccentContent: Color,
    metaLabel: String,
    minHeight: Dp,
    selected: Boolean,
    revealProgress: Float,
    optionsAlpha: Float,
    onOptionsClick: () -> Unit
) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    val trailingRevealReserve = if (isSystemFolder) 0.dp else FolderHubRhythm.folderRevealWidth * revealProgress
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = FolderHubRhythm.cardHorizontalPadding,
                    top = FolderHubRhythm.folderRowVerticalPadding,
                    end = FolderHubRhythm.cardHorizontalPadding + trailingRevealReserve,
                    bottom = FolderHubRhythm.folderRowVerticalPadding
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderHubIconBox(
                visual = folderVisual,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.width(FolderHubRhythm.closeGap))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                if (isSystemFolder) {
                    Text(
                        text = stringResource(R.string.folders_inbox_label),
                        style = BeamType.caption,
                        fontWeight = FontWeight.Bold,
                        color = folderAccentContent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(BeamUi.space4))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = BeamType.cardTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSystemFolder) {
                            folderAccentContent
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isPinned) {
                        Spacer(Modifier.width(FolderHubRhythm.closeGap))
                        FolderPinnedIndicator(
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                }
                Spacer(Modifier.height(FolderHubRhythm.closeGap))
                Text(
                    text = if (isSystemFolder) {
                        stringResource(R.string.folders_unfiled_subtitle)
                    } else {
                        metaLabel
                    },
                    style = BeamType.cardMeta,
                    color = if (isSystemFolder) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        folderVisual.metaColor
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSystemFolder) {
                Spacer(Modifier.width(BeamUi.space4))
                Box(
                    modifier = Modifier.width(FolderHubRhythm.folderTrailingWidth),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        FolderSelectionIndicator(
                            selected = true,
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    } else {
                        val optionsSemanticsModifier = if (optionsAlpha > 0.25f) {
                            Modifier.semantics {
                                role = Role.Button
                                contentDescription = folderOptionsLabel
                            }
                        } else {
                            Modifier.clearAndSetSemantics {}
                        }
                        IconButton(
                            onClick = onOptionsClick,
                            enabled = optionsAlpha > 0.25f,
                            modifier = Modifier
                                .size(BeamUi.minTouchTarget)
                                .graphicsLayer { alpha = optionsAlpha }
                                .then(optionsSemanticsModifier)
                        ) {
                            Icon(
                                imageVector = BeamIcons.MoreVertical,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f),
                                modifier = Modifier.size(BeamUi.iconMd)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPinnedIndicator(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current

    Surface(
        modifier = modifier
            .width(26.dp)
            .height(22.dp),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surfaceMuted,
        contentColor = palette.iconSecondary,
        border = BorderStroke(
            width = BeamUi.borderHairline,
            color = BeamSurface.borderSubtle
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = BeamIcons.Pin,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

private data class FolderCardSurfaceState(
    val containerColor: Color,
    val borderColor: Color,
    val scale: Float
)

private data class SmartCollectionSurfaceState(
    val shape: RoundedCornerShape,
    val containerColor: Color,
    val borderColor: Color,
    val contentColor: Color,
    val metaColor: Color,
    val indicatorColor: Color,
    val scale: Float
)

@Composable
private fun FolderDocumentMark(
    type: FolderDocumentMarkType,
    contentAlpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val ink = folderPrimaryContentColor(palette)
    val fillColor = ink.copy(alpha = (if (palette.isDark) 0.10f else 0.08f) * contentAlpha)
    val strokeColor = ink.copy(alpha = (if (palette.isDark) 0.22f else 0.18f) * contentAlpha)
    val detailColor = ink.copy(alpha = (if (palette.isDark) 0.28f else 0.20f) * contentAlpha)
    Canvas(modifier = modifier) {
        val strokeWidth = (size.minDimension * 0.035f).coerceIn(1.1.dp.toPx(), 2.dp.toPx())
        when (type) {
            FolderDocumentMarkType.FolderStack -> drawFolderDocumentStack(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.GenericStack -> drawStackedDocuments(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.RecentStack -> {
                drawStackedDocuments(
                    fillColor = fillColor,
                    strokeColor = strokeColor,
                    detailColor = detailColor,
                    strokeWidth = strokeWidth
                )
                drawRecentGlyph(color = detailColor, strokeWidth = strokeWidth)
            }
            FolderDocumentMarkType.LoosePages -> drawLoosePages(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.Invoice -> drawInvoiceDocument(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.Travel -> drawTravelDocument(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.Archive -> drawArchiveStack(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
            FolderDocumentMarkType.Deadlines -> drawDeadlineMark(
                fillColor = fillColor,
                strokeColor = strokeColor,
                detailColor = detailColor,
                strokeWidth = strokeWidth
            )
        }
    }
}

private enum class FolderDocumentMarkType {
    FolderStack,
    GenericStack,
    RecentStack,
    LoosePages,
    Invoice,
    Travel,
    Archive,
    Deadlines
}

private fun FolderSmartCollectionMarkType.toDocumentMarkType(): FolderDocumentMarkType =
    when (this) {
        FolderSmartCollectionMarkType.Recent -> FolderDocumentMarkType.RecentStack
        FolderSmartCollectionMarkType.Unfiled -> FolderDocumentMarkType.LoosePages
        FolderSmartCollectionMarkType.Deadlines -> FolderDocumentMarkType.Deadlines
    }

private fun FolderActivityKind.toDocumentMarkType(): FolderDocumentMarkType =
    when (this) {
        FolderActivityKind.RECENT_DOCUMENT -> FolderDocumentMarkType.RecentStack
        FolderActivityKind.FOLDER_CREATED -> FolderDocumentMarkType.GenericStack
        FolderActivityKind.REMINDER -> FolderDocumentMarkType.Deadlines
    }

private fun DrawScope.drawFolderDocumentStack(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val folderTop = size.height * 0.24f
    val folderLeft = size.width * 0.08f
    val folderWidth = size.width * 0.78f
    val folderHeight = size.height * 0.54f
    val corner = CornerRadius(size.minDimension * 0.08f, size.minDimension * 0.08f)
    drawRoundRect(
        color = fillColor,
        topLeft = Offset(folderLeft, folderTop),
        size = Size(folderWidth, folderHeight),
        cornerRadius = corner
    )
    drawRoundRect(
        color = strokeColor,
        topLeft = Offset(folderLeft, folderTop),
        size = Size(folderWidth, folderHeight),
        cornerRadius = corner,
        style = Stroke(width = strokeWidth)
    )
    val tabPath = Path().apply {
        moveTo(folderLeft + size.width * 0.04f, folderTop)
        lineTo(folderLeft + size.width * 0.22f, folderTop)
        lineTo(folderLeft + size.width * 0.30f, folderTop - size.height * 0.10f)
        lineTo(folderLeft + size.width * 0.47f, folderTop - size.height * 0.10f)
        lineTo(folderLeft + size.width * 0.55f, folderTop)
        close()
    }
    drawPath(path = tabPath, color = fillColor)
    drawPath(path = tabPath, color = strokeColor, style = Stroke(width = strokeWidth))

    val pageSize = Size(size.width * 0.42f, size.height * 0.56f)
    val pageTopLeft = Offset(size.width * 0.34f, size.height * 0.18f)
    drawDocumentPage(
        topLeft = pageTopLeft + Offset(size.width * 0.08f, size.height * 0.08f),
        pageSize = pageSize,
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    drawDocumentPage(
        topLeft = pageTopLeft,
        pageSize = pageSize,
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    drawDocumentLines(
        topLeft = pageTopLeft,
        pageSize = pageSize,
        color = detailColor,
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawStackedDocuments(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val pageWidth = size.width * 0.54f
    val pageHeight = size.height * 0.72f
    val startX = size.width * 0.12f
    val startY = size.height * 0.12f
    drawDocumentPage(
        topLeft = Offset(startX + pageWidth * 0.20f, startY - pageHeight * 0.02f),
        pageSize = Size(pageWidth, pageHeight),
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    drawDocumentPage(
        topLeft = Offset(startX + pageWidth * 0.10f, startY + pageHeight * 0.09f),
        pageSize = Size(pageWidth, pageHeight),
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    val frontTopLeft = Offset(startX, startY + pageHeight * 0.20f)
    drawDocumentPage(
        topLeft = frontTopLeft,
        pageSize = Size(pageWidth, pageHeight),
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    drawDocumentLines(
        topLeft = frontTopLeft,
        pageSize = Size(pageWidth, pageHeight),
        color = detailColor,
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawLoosePages(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val pageSize = Size(size.width * 0.48f, size.height * 0.62f)
    translate(left = size.width * 0.10f, top = size.height * 0.20f) {
        drawDocumentPage(
            topLeft = Offset.Zero,
            pageSize = pageSize,
            fillColor = fillColor,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth
        )
        drawDocumentLines(
            topLeft = Offset.Zero,
            pageSize = pageSize,
            color = detailColor,
            strokeWidth = strokeWidth
        )
    }
    translate(left = size.width * 0.38f, top = size.height * 0.10f) {
        drawDocumentPage(
            topLeft = Offset.Zero,
            pageSize = pageSize,
            fillColor = fillColor,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth
        )
    }
    drawCircle(
        color = detailColor,
        radius = size.minDimension * 0.055f,
        center = Offset(size.width * 0.80f, size.height * 0.78f)
    )
}

private fun DrawScope.drawInvoiceDocument(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val pageTopLeft = Offset(size.width * 0.18f, size.height * 0.08f)
    val pageSize = Size(size.width * 0.58f, size.height * 0.78f)
    drawDocumentPage(
        topLeft = pageTopLeft,
        pageSize = pageSize,
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
    repeat(4) { index ->
        val y = pageTopLeft.y + pageSize.height * (0.24f + index * 0.13f)
        drawLine(
            color = detailColor,
            start = Offset(pageTopLeft.x + pageSize.width * 0.16f, y),
            end = Offset(pageTopLeft.x + pageSize.width * 0.82f, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTravelDocument(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val ticketTopLeft = Offset(size.width * 0.12f, size.height * 0.18f)
    val ticketSize = Size(size.width * 0.74f, size.height * 0.54f)
    drawRoundRect(
        color = fillColor,
        topLeft = ticketTopLeft,
        size = ticketSize,
        cornerRadius = CornerRadius(ticketSize.height * 0.12f)
    )
    drawRoundRect(
        color = strokeColor,
        topLeft = ticketTopLeft,
        size = ticketSize,
        cornerRadius = CornerRadius(ticketSize.height * 0.12f),
        style = Stroke(width = strokeWidth)
    )
    drawLine(
        color = detailColor,
        start = Offset(ticketTopLeft.x + ticketSize.width * 0.30f, ticketTopLeft.y + ticketSize.height * 0.16f),
        end = Offset(ticketTopLeft.x + ticketSize.width * 0.30f, ticketTopLeft.y + ticketSize.height * 0.84f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = detailColor,
        start = Offset(ticketTopLeft.x + ticketSize.width * 0.46f, ticketTopLeft.y + ticketSize.height * 0.35f),
        end = Offset(ticketTopLeft.x + ticketSize.width * 0.78f, ticketTopLeft.y + ticketSize.height * 0.35f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawArchiveStack(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val boxTopLeft = Offset(size.width * 0.12f, size.height * 0.28f)
    val boxSize = Size(size.width * 0.72f, size.height * 0.42f)
    drawRoundRect(
        color = fillColor,
        topLeft = boxTopLeft,
        size = boxSize,
        cornerRadius = CornerRadius(boxSize.height * 0.10f)
    )
    drawRoundRect(
        color = strokeColor,
        topLeft = boxTopLeft,
        size = boxSize,
        cornerRadius = CornerRadius(boxSize.height * 0.10f),
        style = Stroke(width = strokeWidth)
    )
    drawLine(
        color = detailColor,
        start = Offset(boxTopLeft.x + boxSize.width * 0.18f, boxTopLeft.y + boxSize.height * 0.34f),
        end = Offset(boxTopLeft.x + boxSize.width * 0.82f, boxTopLeft.y + boxSize.height * 0.34f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawDocumentPage(
        topLeft = Offset(size.width * 0.20f, size.height * 0.08f),
        pageSize = Size(size.width * 0.46f, size.height * 0.36f),
        fillColor = fillColor,
        strokeColor = strokeColor,
        strokeWidth = strokeWidth
    )
}

private fun DrawScope.drawDeadlineMark(
    fillColor: Color,
    strokeColor: Color,
    detailColor: Color,
    strokeWidth: Float
) {
    val calendarTopLeft = Offset(size.width * 0.16f, size.height * 0.18f)
    val calendarSize = Size(size.width * 0.68f, size.height * 0.62f)
    drawRoundRect(
        color = fillColor,
        topLeft = calendarTopLeft,
        size = calendarSize,
        cornerRadius = CornerRadius(calendarSize.height * 0.10f)
    )
    drawRoundRect(
        color = strokeColor,
        topLeft = calendarTopLeft,
        size = calendarSize,
        cornerRadius = CornerRadius(calendarSize.height * 0.10f),
        style = Stroke(width = strokeWidth)
    )
    val headerY = calendarTopLeft.y + calendarSize.height * 0.28f
    drawLine(
        color = detailColor,
        start = Offset(calendarTopLeft.x + calendarSize.width * 0.12f, headerY),
        end = Offset(calendarTopLeft.x + calendarSize.width * 0.88f, headerY),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    repeat(2) { index ->
        val x = calendarTopLeft.x + calendarSize.width * (0.28f + index * 0.44f)
        drawLine(
            color = detailColor,
            start = Offset(x, calendarTopLeft.y - calendarSize.height * 0.08f),
            end = Offset(x, calendarTopLeft.y + calendarSize.height * 0.12f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = detailColor,
        radius = size.minDimension * 0.055f,
        center = Offset(calendarTopLeft.x + calendarSize.width * 0.68f, calendarTopLeft.y + calendarSize.height * 0.62f)
    )
}

private fun DrawScope.drawRecentGlyph(
    color: Color,
    strokeWidth: Float
) {
    val radius = size.minDimension * 0.10f
    val center = Offset(size.width * 0.78f, size.height * 0.30f)
    drawCircle(
        color = color,
        radius = radius,
        style = Stroke(width = strokeWidth)
    )
    drawLine(
        color = color,
        start = center,
        end = Offset(center.x, center.y - radius * 0.55f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = center,
        end = Offset(center.x + radius * 0.48f, center.y + radius * 0.28f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawDocumentPage(
    topLeft: Offset,
    pageSize: Size,
    fillColor: Color,
    strokeColor: Color,
    strokeWidth: Float
) {
    val radius = pageSize.minDimension * 0.08f
    drawRoundRect(
        color = fillColor,
        topLeft = topLeft,
        size = pageSize,
        cornerRadius = CornerRadius(radius)
    )
    drawRoundRect(
        color = strokeColor,
        topLeft = topLeft,
        size = pageSize,
        cornerRadius = CornerRadius(radius),
        style = Stroke(width = strokeWidth)
    )
}

private fun DrawScope.drawDocumentLines(
    topLeft: Offset,
    pageSize: Size,
    color: Color,
    strokeWidth: Float
) {
    val lineStartX = topLeft.x + pageSize.width * 0.18f
    val lineEndX = topLeft.x + pageSize.width * 0.78f
    repeat(3) { index ->
        val y = topLeft.y + pageSize.height * (0.30f + index * 0.16f)
        drawLine(
            color = color,
            start = Offset(lineStartX, y),
            end = Offset(lineEndX - index * pageSize.width * 0.08f, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun FolderHubIconBox(
    visual: FolderVisual,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .size(visual.containerSize),
        shape = RoundedCornerShape(visual.containerRadius),
        color = visual.containerColor,
        contentColor = visual.contentColor,
        border = visual.borderColor?.let { BorderStroke(BeamUi.borderHairline, it) }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val documentMarkType = visual.documentMarkType
            if (documentMarkType != null) {
                FolderDocumentMark(
                    type = documentMarkType,
                    contentAlpha = visual.contentAlpha,
                    modifier = Modifier.size(visual.markSize)
                )
            } else {
                val icon = visual.icon
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = visual.contentColor.copy(alpha = visual.contentAlpha),
                        modifier = Modifier.size(visual.iconSize)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberFolderVisual(item: FolderHubItemUiModel): FolderVisual {
    val palette = BeamColors.current
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    if (isSystemFolder) {
        return FolderVisual(
            icon = BeamIcons.Archive,
            documentMarkType = null,
            containerColor = palette.surfaceMuted,
            borderColor = null,
            contentColor = palette.iconSecondary,
            metaColor = MaterialTheme.colorScheme.onSurfaceVariant,
            contentAlpha = 1f,
            containerRadius = BeamRadius.lg,
            containerSize = 36.dp,
            iconSize = BeamUi.iconLg,
            markSize = 0.dp
        )
    }

    val visualState = item.toFolderVisualState()
    val activeContainerAlpha = if (palette.isDark) 0.54f else 0.72f
    val quietContainerAlpha = if (palette.isDark) 0.32f else 0.52f
    return FolderVisual(
        icon = null,
        documentMarkType = when (visualState) {
            FolderVisualState.Active -> FolderDocumentMarkType.FolderStack
            FolderVisualState.Empty -> FolderDocumentMarkType.LoosePages
        },
        containerColor = palette.surfaceMuted.copy(
            alpha = if (visualState == FolderVisualState.Active) activeContainerAlpha else quietContainerAlpha
        ),
        borderColor = BeamSurface.borderSubtle.copy(
            alpha = when {
                item.hasReminder -> 0.72f
                visualState == FolderVisualState.Active -> 0.50f
                else -> 0.42f
            }
        ).let { neutralBorder ->
            if (item.kind == FolderHubItemKind.CUSTOM_FOLDER) {
                if (palette.isDark) {
                    palette.text.copy(alpha = 0.28f)
                } else {
                    palette.secondary.copy(alpha = 0.42f)
                }
            } else {
                neutralBorder
            }
        },
        contentColor = palette.iconSecondary,
        metaColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(
            alpha = if (visualState == FolderVisualState.Active) 0.88f else 0.74f
        ),
        contentAlpha = when (visualState) {
            FolderVisualState.Active -> 1f
            FolderVisualState.Empty -> 0.58f
        },
        containerRadius = BeamRadius.md,
        containerSize = 36.dp,
        iconSize = BeamUi.iconMd,
        markSize = when (visualState) {
            FolderVisualState.Active -> 28.dp
            FolderVisualState.Empty -> 25.dp
        }
    )
}

private data class FolderVisual(
    val icon: ImageVector?,
    val documentMarkType: FolderDocumentMarkType?,
    val containerColor: Color,
    val borderColor: Color?,
    val contentColor: Color,
    val metaColor: Color,
    val contentAlpha: Float,
    val containerRadius: Dp,
    val containerSize: Dp,
    val iconSize: Dp,
    val markSize: Dp
)

private enum class FolderVisualState {
    Active,
    Empty
}

private fun FolderHubItemUiModel.toFolderVisualState(): FolderVisualState =
    if (documentCount > 0) FolderVisualState.Active else FolderVisualState.Empty

@Composable
private fun FolderHubNoCustomFoldersEmpty(
    hasAnyDocuments: Boolean,
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        color = palette.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FolderHubRhythm.cardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.primaryCont,
                contentColor = palette.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = BeamIcons.FolderPlus,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
            }
            Text(
                text = stringResource(
                    if (hasAnyDocuments) {
                        R.string.folders_empty_with_documents_title
                    } else {
                        R.string.folders_empty_no_documents_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    if (hasAnyDocuments) {
                        R.string.folders_empty_body_with_documents
                    } else {
                        R.string.folders_empty_body
                    }
                ),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onCreateFolderClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                )
            ) {
                Icon(
                    imageVector = BeamIcons.FolderPlus,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.folders_empty_create_first_folder),
                    style = BeamType.buttonLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FolderHubCustomFolderHint(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space4, bottom = FolderHubRhythm.cardGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.closeGap)
    ) {
        Icon(
            imageVector = BeamIcons.FolderPlus,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier
                .size(BeamUi.iconLg)
                .clearAndSetSemantics {}
        )
        Text(
            text = stringResource(R.string.folders_add_another_folder_hint),
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space24)
        )
    }
}

@Composable
private fun FolderHubSearchEmpty(
    query: String,
    createFolderName: String? = null,
    onCreateFolderClick: () -> Unit = {}
) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FolderHubRhythm.cardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)
        ) {
            Text(
                text = stringResource(R.string.folders_search_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.folders_search_empty_body, query),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (createFolderName != null) {
                Button(
                    onClick = onCreateFolderClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BeamColors.current.primary,
                        contentColor = BeamColors.current.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = BeamIcons.FolderPlus,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    Text(
                        text = stringResource(R.string.folders_search_create_folder_from_query, createFolderName),
                        style = BeamType.buttonLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private fun folderPrimaryContentColor(palette: BeamPalette): Color =
    palette.iconSecondary

private fun folderRootListIndexForFolder(
    folderIndex: Int
): Int {
    val organizerSummary = 1
    val selectionBar = 1
    val libraryHeader = 1
    return organizerSummary + selectionBar + libraryHeader + folderIndex
}

private const val FolderCreateFromSearchTimeoutMillis = 1_500L
private const val FolderCreateFromSearchPollMillis = 50L
private const val FolderCreatedHighlightMillis = 1_200L

@Composable
private fun FolderHubSearchHint(text: String) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.md),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(FolderHubRhythm.cardHorizontalPadding)
        )
    }
}

private fun FolderUiSort.labelRes(): Int =
    when (this) {
        FolderUiSort.NEWEST -> R.string.folder_sort_newest
        FolderUiSort.DOCUMENT_COUNT_DESC -> R.string.folder_sort_document_count_desc
        FolderUiSort.NAME_ASC -> R.string.folder_sort_name_asc
    }
