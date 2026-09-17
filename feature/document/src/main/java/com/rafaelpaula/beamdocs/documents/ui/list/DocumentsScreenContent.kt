package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.ErrorContent
import com.rafaelpaula.beamdocs.documents.ui.list.components.LoadingContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentListSurface
import com.rafaelpaula.beamdocs.documents.ui.list.content.FavoritesRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.FoldersRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.FoldersRootData
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeRootData
import com.rafaelpaula.beamdocs.documents.ui.list.content.HomeSearchResultsContent

/** Cross-fades between the loading, empty, loaded and error surfaces of the documents screen. */
@Composable
internal fun DocumentsScreenContent(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout
) {
    AnimatedContent(
        targetState = modes.contentState,
        label = "ui_state_content",
        transitionSpec = {
            fadeIn(
                animationSpec = tween(
                    durationMillis = BeamMotion.durationScreenTransition,
                    easing = BeamMotion.easingStandard
                )
            ) togetherWith fadeOut(
                animationSpec = tween(durationMillis = BeamMotion.durationFadeOut)
            )
        }
    ) { targetState ->
        when (targetState) {
            DocumentsContentState.Loading -> LoadingContent(
                modifier = Modifier.padding(bottom = layout.bottomContentPadding)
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
    }
}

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
            data = FoldersRootData(
                documents = emptyList(),
                folders = binding.folders,
                reminders = emptyList(),
                isLoading = isLoading,
                activeQuickFilter = binding.filters.quickFilter
            ),
            search = binding.folderSearch,
            screenState = state,
            callbacks = binding.callbacks,
            onRootWithoutCustomFoldersVisibleChanged =
                binding.onFoldersRootWithoutCustomFoldersVisibleChanged
        )
        binding.topLevelMode == DocumentsTopLevelMode.Favorites -> FavoritesRootContent(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            search = binding.favoritesSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            remindersByDocumentId = emptyMap(),
            showEmptyState = binding.filters.searchQuery.isBlank()
        )
        binding.topLevelMode == DocumentsTopLevelMode.Home &&
            binding.filters.searchQuery.isNotBlank() -> HomeSearchResultsContent(
            data = DocumentListData.Empty,
            selectedIds = selectedIds,
            remindersByDocumentId = emptyMap(),
            search = binding.homeSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            importAction = binding.importAction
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
            search = binding.homeSearchBinding(state),
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = false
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
            search = binding.homeSearchBinding(state),
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = true
        )
        modes.showFoldersRoot -> FoldersRootContent(
            bottomContentPadding = layout.bottomContentPadding,
            data = FoldersRootData(
                documents = success.documents,
                folders = binding.folders,
                reminders = success.allReminders,
                isLoading = false,
                activeQuickFilter = binding.filters.quickFilter
            ),
            search = binding.folderSearch,
            screenState = state,
            callbacks = binding.callbacks,
            onRootWithoutCustomFoldersVisibleChanged =
                binding.onFoldersRootWithoutCustomFoldersVisibleChanged
        )
        modes.isHomeInlineSearchActive -> HomeSearchResultsContent(
            data = DocumentListData(success.documents, success.listItems),
            selectedIds = selectedIds,
            remindersByDocumentId = remindersByDocumentId,
            search = binding.homeSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            importAction = binding.importAction
        )
        binding.topLevelMode == DocumentsTopLevelMode.Favorites -> FavoritesRootContent(
            data = DocumentListData(success.documents, success.listItems),
            selectedIds = selectedIds,
            search = binding.favoritesSearchBinding(state),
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
