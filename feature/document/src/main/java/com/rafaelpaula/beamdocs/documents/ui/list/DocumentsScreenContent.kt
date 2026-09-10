package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.rafaelpaula.beamdocs.documents.ui.reminders.activeHomeReminderCount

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
            DocumentsContentState.Loading -> LoadingContent()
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
                    onRetryClick = { binding.callbacks.onAction(DocumentsAction.RetryClick) }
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
            documents = emptyList(),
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
            documents = emptyList(),
            selectedIds = selectedIds,
            remindersByDocumentId = emptyMap(),
            search = binding.homeSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            importAction = binding.importAction
        )
        binding.forceDocumentList -> DocumentListSurface(
            documents = emptyList(),
            selectedIds = selectedIds,
            remindersByDocumentId = emptyMap(),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            header = binding.listHeader(modes, state, visible = false),
            presentation = DocumentsListPresentation()
        )
        else -> HomeRootContent(
            data = HomeRootData(
                documents = emptyList(),
                counts = HomeViewCounts(),
                remindersByDocumentId = emptyMap(),
                activeReminderCount = 0,
                nextReminder = null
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
    // The count comes from every reminder, the date from the capped home preview:
    // `homeReminders` takes only the first three, so reading the count off it would
    // stop at 3. Both helpers filter the same overdue-or-upcoming set.
    val activeReminderCount = remember(success.allReminders) {
        activeHomeReminderCount(success.allReminders)
    }
    when {
        modes.showHomeDashboard -> HomeRootContent(
            data = HomeRootData(
                documents = success.documents,
                counts = success.homeViewCounts,
                remindersByDocumentId = remindersByDocumentId,
                activeReminderCount = activeReminderCount,
                nextReminder = success.homeReminders.firstOrNull()
            ),
            selectedIds = selectedIds,
            search = binding.homeSearchBinding(state),
            callbacks = binding.callbacks,
            importAction = binding.importAction,
            documentInteractionsEnabled = true
        )
        modes.showFoldersRoot -> FoldersRootContent(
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
            documents = success.documents,
            selectedIds = selectedIds,
            remindersByDocumentId = remindersByDocumentId,
            search = binding.homeSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            importAction = binding.importAction
        )
        binding.topLevelMode == DocumentsTopLevelMode.Favorites -> FavoritesRootContent(
            documents = success.documents,
            selectedIds = selectedIds,
            search = binding.favoritesSearchBinding(state),
            filters = binding.filters,
            layout = layout,
            callbacks = binding.callbacks,
            remindersByDocumentId = remindersByDocumentId,
            showEmptyState = success.documents.isEmpty() && binding.filters.searchQuery.isBlank()
        )
        else -> DocumentListSurface(
            documents = success.documents,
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
