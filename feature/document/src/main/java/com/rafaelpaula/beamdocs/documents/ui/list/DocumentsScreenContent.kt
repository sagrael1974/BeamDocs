package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.debug.StartupAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeAnimation
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeSurface
import com.rafaelpaula.beamdocs.core.ui.debug.StartupSurface
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderInterior
import com.rafaelpaula.beamdocs.documents.ui.list.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentListSurface
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentsTabRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootData
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLoadingContent

/**
 * Cross-fades between the pages of the documents screen ([DocumentsPageCrossfade]): a new page
 * key, or its loading, empty, loaded and error surfaces. Under the start-up splash the cards report
 * their thumbnails, so the result counts as settled once every card on the first screen shows its
 * final one. The cards always carry the tracker, which ignores
 * them after the reveal: attaching it only while pending would recompose every card as the splash
 * lifts.
 */
@Composable
internal fun DocumentsScreenContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    val startupReveal = binding.startupReveal
    val startupThumbnails = remember(startupReveal) { StartupThumbnails(isActive = { startupReveal.pending }) }
    val firstScreenThumbnailsSettled = remember(layout.listState) {
        derivedStateOf {
            startupThumbnails.allSettled(layout.listState.layoutInfo.visibleItemsInfo.visibleDocumentIds())
        }
    }
    DocumentsContentPages(
        binding = binding.withStartupThumbnails(startupThumbnails),
        modes = modes,
        state = state,
        uiState = uiState,
        selectedIds = selectedIds,
        layout = layout,
        firstScreenThumbnailsSettled = firstScreenThumbnailsSettled
    )
}

@Composable
private fun DocumentsContentPages(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout,
    firstScreenThumbnailsSettled: State<Boolean>
) {
    // A new page or a new kind of content fades; the outgoing page draws its own last frame.
    DocumentsPageCrossfade(
        frame = DocumentsContentFrame(binding, modes, uiState, selectedIds, layout),
        keyOf = DocumentsContentFrame::key,
        label = "ui_state_content",
        holdIncoming = true,
        // Under the start-up splash the result replaces loading at once: revealed at rest.
        instant = { it.binding.startupReveal.pendingNow }
    ) { frame ->
        DocumentsContentPage(frame, state, firstScreenThumbnailsSettled)
    }
}

@Composable
private fun AnimatedContentScope.DocumentsContentPage(
    frame: DocumentsContentFrame,
    state: DocumentsScreenState,
    firstScreenThumbnailsSettled: State<Boolean>
) {
    val (binding, modes, uiState, selectedIds, layout) = frame
    val contentState = modes.contentState
    StartupProbeAnimation(StartupAnimation.CONTENT_FADE) { transition.isRunning }
    if (binding.topLevelMode == DocumentsTopLevelMode.Home) {
        when (contentState) {
            DocumentsContentState.Loading,
            DocumentsContentState.HomeLoading -> StartupProbeSurface(StartupSurface.HOME_LOADING)
            DocumentsContentState.Error -> StartupProbeSurface(StartupSurface.HOME_ERROR)
            else -> Unit
        }
    }
    when (contentState) {
        DocumentsContentState.Loading -> LoadingContent(
            leaving = transition.targetState == EnterExitState.PostExit,
            modifier = Modifier.padding(bottom = layout.bottomContentPadding)
        )
        DocumentsContentState.HomeLoading -> HomeLoadingContent(
            leaving = transition.targetState == EnterExitState.PostExit
        )
        DocumentsContentState.Empty -> DocumentsEmptyContent(
            binding = binding,
            modes = modes,
            state = state,
            isLoading = uiState is DocumentsUiState.Loading,
            selectedIds = selectedIds,
            layout = layout
        )
        DocumentsContentState.Success -> {
            val success = uiState as? DocumentsUiState.Success ?: return
            DocumentsSuccessContent(
                binding = binding,
                modes = modes,
                state = state,
                success = success,
                selectedIds = selectedIds,
                layout = layout
            )
        }
        DocumentsContentState.Error -> {
            val error = uiState as? DocumentsUiState.Error ?: return
            ErrorContent(
                message = stringResource(error.messageRes),
                onRetryClick = { binding.callbacks.onAction(DocumentsAction.RetryClick) },
                modifier = Modifier.padding(bottom = layout.bottomContentPadding)
            )
        }
    }
    // Only the page that stays, and only once the database has answered: a folder hub still
    // loading sits on the Empty page.
    if (
        contentState.isResult &&
        transition.targetState == EnterExitState.Visible &&
        uiState !is DocumentsUiState.Loading
    ) {
        StartupReadinessReport(binding.startupReveal, firstScreenThumbnailsSettled)
    }
}

private val DocumentsContentState.isResult: Boolean
    get() = this != DocumentsContentState.Loading && this != DocumentsContentState.HomeLoading

@Composable
private fun DocumentsEmptyContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    isLoading: Boolean,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    when {
        binding.topLevelMode == DocumentsTopLevelMode.Folders -> DocumentsTabRootContent(
            binding = binding,
            modes = modes,
            state = state,
            uiState = if (isLoading) DocumentsUiState.Loading else DocumentsUiState.Empty(),
            selectedIds = selectedIds,
            layout = layout
        )
        binding.forceDocumentList -> DocumentListSurface(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            remindersByDocumentId = emptyMap(),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            header = binding.listHeader(modes, state, visible = false),
            presentation = DocumentsListPresentation(
                interior = binding.folderInterior(modes, state, layout, folderTotal = 0)
            )
        )
        else -> HomeRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            listState = layout.listState,
            data = HomeRootData(
                documents = emptyList(),
                listItems = emptyList(),
                counts = HomeViewCounts(),
                remindersByDocumentId = emptyMap(),
                reminderSummary = null
            ),
            selectedIds = selectedIds,
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = false,
            enterAtRest = binding.startupReveal.pendingNow
        )
    }
}

@Composable
private fun DocumentsSuccessContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    success: DocumentsUiState.Success,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    val remindersByDocumentId = remember(success.allReminders) {
        success.allReminders.associateBy { it.documentId }
    }
    when {
        modes.showHomeDashboard -> HomeRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            listState = layout.listState,
            data = HomeRootData(
                documents = success.documents,
                listItems = success.listItems,
                counts = success.homeViewCounts,
                remindersByDocumentId = remindersByDocumentId,
                reminderSummary = success.reminderSummary,
                latestScan = success.homeLatestScan
            ),
            selectedIds = selectedIds,
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = true,
            enterAtRest = binding.startupReveal.pendingNow
        )
        modes.showFoldersRoot || modes.showAllDocumentsRoot -> DocumentsTabRootContent(
            binding = binding,
            modes = modes,
            state = state,
            uiState = success,
            selectedIds = selectedIds,
            layout = layout
        )
        else -> DocumentListSurface(
            data = DocumentListData(success.documents, success.listItems),
            selectedIds = selectedIds,
            remindersByDocumentId = remindersByDocumentId,
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            header = binding.listHeader(
                modes = modes,
                state = state,
                visible = binding.isListHeaderVisible(state, success.documents.size),
                counts = success.homeViewCounts,
                showOverflowMenu = success.documents.isNotEmpty()
            ),
            presentation = DocumentsListPresentation(
                showNextStepHint = binding.folders.isEmpty() &&
                    success.documents.isNotEmpty() &&
                    binding.filters.searchQuery.isEmpty() &&
                    binding.filters.currentFilter is FolderFilter.All &&
                    !modes.isSelectionMode,
                interior = binding.folderInterior(modes, state, layout, folderTotal = success.homeViewCounts.inView)
            )
        )
    }
}

private fun DocumentsScreenBinding.isListHeaderVisible(
    state: DocumentsScreenState,
    documentCount: Int
): Boolean =
    !state.isSearchMode &&
        !forceDocumentList &&
        !isFolderInterior &&
        !shouldHideHeaderToolbarForEmptyFolder(
            isSearchMode = state.isSearchMode,
            currentFilter = filters.currentFilter,
            documentCount = documentCount
        )

private fun DocumentsScreenBinding.listHeader(
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    visible: Boolean,
    counts: HomeViewCounts = HomeViewCounts(),
    showOverflowMenu: Boolean = false
): DocumentsListHeaderBinding =
    DocumentsListHeaderBinding(
        visible = visible,
        sortOrder = sortOrder,
        counts = counts,
        folders = folders,
        actions = listActions(state, overflowVisible = showOverflowMenu),
        enabled = !modes.isSelectionMode
    )

/**
 * The hero and heading of a list scoped to one folder ([isScopedToOneFolder], the one owner), or
 * `null`: on every other list and while inline Search is open (P12), by the flag the frame's scroll
 * state was chosen with ([DocumentsListLayout.isSearchMode]), never the live one, so the saved state
 * only draws the folder's own view (App Flow, folder interior item 7). The name is the bar's
 * [folderInteriorName]; the count is the folder's own total; the pill calls the one sort dialog;
 * the list reports the hero on screen to [DocumentsScreenState.reportFolderHero] for the bar.
 */
@Composable
private fun DocumentsScreenBinding.folderInterior(
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    layout: DocumentsListLayout,
    folderTotal: Int
): FolderInterior? {
    if (layout.isSearchMode || !isFolderInterior) return null
    val page = pageKey
    return FolderInterior(
        folderId = (filters.currentFilter as? FolderFilter.Folder)?.id,
        name = folderInteriorName(),
        documentCount = folderTotal,
        sortLabel = stringResource(sortOrder.labelRes()),
        onSortClick = listActions(state, overflowVisible = false).onSortClick,
        sortEnabled = !modes.isSelectionMode,
        onHeroOnScreenChanged = { onScreen -> state.reportFolderHero(page, onScreen) }
    )
}

/** Import and sort as the list offers them, wired to the screen-owned sort dialog. */
internal fun DocumentsScreenBinding.listActions(
    state: DocumentsScreenState,
    overflowVisible: Boolean
): DocumentsListActions =
    DocumentsListActions(
        overflowVisible = overflowVisible,
        importAction = importAction,
        onSortClick = { state.showSortDialog = true }
    )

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
