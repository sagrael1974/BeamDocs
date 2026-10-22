package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.list.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentListSurface
import com.rafaelpaula.beamdocs.documents.ui.list.content.FavoritesRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.FoldersRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.foldersRootData
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootData
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLoadingContent

/**
 * Cross-fades between the loading, empty, loaded and error surfaces of the documents screen. Under
 * the start-up splash the cards report their thumbnails, so the result counts as settled once every
 * card on the first screen shows its final one. The cards always carry the tracker, which ignores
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
    AnimatedContent(
        targetState = modes.contentState,
        label = "ui_state_content",
        transitionSpec = {
            if (binding.startupReveal.pendingNow) {
                // Under the start-up splash the result replaces loading at once: revealed at rest.
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(
                    animationSpec = tween(
                        durationMillis = BeamMotion.durationScreenTransition,
                        easing = BeamMotion.easingStandard
                    )
                ) togetherWith fadeOut(
                    animationSpec = tween(durationMillis = BeamMotion.durationFadeOut)
                )
            }
        }
    ) { targetState ->
        StartupProbeAnimation(StartupAnimation.CONTENT_FADE) { transition.isRunning }
        if (binding.topLevelMode == DocumentsTopLevelMode.Home) {
            when (targetState) {
                DocumentsContentState.Loading,
                DocumentsContentState.HomeLoading -> StartupProbeSurface(StartupSurface.HOME_LOADING)
                DocumentsContentState.Error -> StartupProbeSurface(StartupSurface.HOME_ERROR)
                else -> Unit
            }
        }
        when (targetState) {
            DocumentsContentState.Loading -> LoadingContent(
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
                val success = uiState as? DocumentsUiState.Success ?: return@AnimatedContent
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
                val error = uiState as? DocumentsUiState.Error ?: return@AnimatedContent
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
            targetState.isResult &&
            transition.targetState == EnterExitState.Visible &&
            uiState !is DocumentsUiState.Loading
        ) {
            StartupReadinessReport(binding.startupReveal, firstScreenThumbnailsSettled)
        }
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
        binding.topLevelMode == DocumentsTopLevelMode.Folders -> FoldersRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            data = binding.foldersRootData(if (isLoading) DocumentsUiState.Loading else DocumentsUiState.Empty()),
            search = binding.folderSearch,
            onSearchClose = binding.folderSearchBinding(state).onClose,
            screenState = state,
            callbacks = binding.callbacks
        )
        binding.topLevelMode == DocumentsTopLevelMode.Favorites -> FavoritesRootContent(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            remindersByDocumentId = emptyMap(),
            showEmptyState = binding.filters.searchQuery.isBlank()
        )
        binding.forceDocumentList -> DocumentListSurface(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            remindersByDocumentId = emptyMap(),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            header = binding.listHeader(modes, state, visible = false),
            presentation = DocumentsListPresentation()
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
                reminderSummary = success.reminderSummary
            ),
            selectedIds = selectedIds,
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = true,
            enterAtRest = binding.startupReveal.pendingNow
        )
        modes.showFoldersRoot -> FoldersRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            data = binding.foldersRootData(success),
            search = binding.folderSearch,
            onSearchClose = binding.folderSearchBinding(state).onClose,
            screenState = state,
            callbacks = binding.callbacks
        )
        binding.topLevelMode == DocumentsTopLevelMode.Favorites -> FavoritesRootContent(
            data = DocumentListData(success.documents, success.listItems),
            selectedIds = selectedIds,
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            remindersByDocumentId = remindersByDocumentId,
            showEmptyState = success.documents.isEmpty() && binding.filters.searchQuery.isBlank()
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
                    !modes.isSelectionMode
            )
        )
    }
}

private fun DocumentsScreenBinding.isListHeaderVisible(
    state: DocumentsScreenState,
    documentCount: Int
): Boolean =
    !state.isSearchMode &&
        topLevelMode != DocumentsTopLevelMode.Favorites &&
        !forceDocumentList &&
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

internal fun DocumentsScreenBinding.favoritesSearchBinding(
    state: DocumentsScreenState
): InlineSearchBinding =
    InlineSearchBinding(
        query = filters.searchQuery,
        state = state.favoritesSearch,
        onOpen = state::openFavoritesSearch,
        onQueryChange = { callbacks.onAction(DocumentsAction.SearchQueryChanged(it)) },
        onFocusChanged = state::setFavoritesSearchFocused,
        onClose = {
            state.collapseFavoritesSearch()
            callbacks.onAction(DocumentsAction.SearchQueryChanged(""))
        }
    )
