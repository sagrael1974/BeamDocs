package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopLevelInlineSearchRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubRhythm
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutItem
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutTarget
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubLibraryHeader
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubNoCustomFoldersEmpty
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSearchEmpty
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubSelectionBar
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubShortcutRow
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderLibraryTitleRes
import com.rafaelpaula.beamdocs.documents.ui.list.folders.visibleActiveFolderFilterCount

internal fun LazyListScope.folderShortcutSection(
    shortcuts: List<FolderHubShortcutItem>,
    onShortcutClick: (FolderHubShortcutTarget) -> Unit
) {
    if (shortcuts.isEmpty()) return
    item(key = "folder_shortcuts") {
        FolderHubShortcutRow(
            shortcuts = shortcuts,
            onShortcutClick = onShortcutClick
        )
        Spacer(modifier = Modifier.height(FolderHubRhythm.sectionGap))
    }
}

internal fun LazyListScope.folderSelectionBarSection(
    visible: Boolean,
    selectedCount: Int,
    totalCount: Int,
    selectedSingleFolder: FolderItem?,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOptionsClick: (FolderItem) -> Unit
) {
    item(key = "folder_selection_bar") {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = BeamMotion.fast()) +
                expandVertically(animationSpec = BeamMotion.fast()),
            exit = fadeOut(animationSpec = BeamMotion.fast()) +
                shrinkVertically(animationSpec = BeamMotion.fast())
        ) {
            FolderHubSelectionBar(
                selectedCount = selectedCount,
                totalCount = totalCount,
                selectedSingleFolder = selectedSingleFolder,
                onSelectAll = onSelectAll,
                onClearSelection = onClearSelection,
                onOptionsClick = onOptionsClick
            )
        }
    }
}

internal fun LazyListScope.folderUtilityHeaderSection(
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?,
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>,
    searchRowVisible: Boolean,
    searchQuery: String,
    searchOpenRequestVersion: Int,
    onResetFilters: () -> Unit,
    onSortChange: (FolderUiSort) -> Unit,
    onShowFilterChange: (FolderHubShowFilter) -> Unit,
    onCreateFolderClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchFieldFocusChanged: (Boolean) -> Unit
) {
    item {
        FolderHubLibraryHeader(
            titleRes = folderLibraryTitleRes(
                isSearchActive = isSearchActive,
                activeQuickFilter = activeQuickFilter
            ),
            activeFilterCount = visibleActiveFolderFilterCount(
                filters = showFilters,
                isSearchActive = isSearchActive
            ),
            onResetFilters = onResetFilters,
            sort = sort,
            showFilters = showFilters,
            showSort = !isSearchActive,
            onSortChange = onSortChange,
            onShowFilterChange = onShowFilterChange,
            onCreateFolderClick = onCreateFolderClick
        )
        AnimatedVisibility(
            visible = searchRowVisible,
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
                    onFocusChanged = onSearchFieldFocusChanged
                )
                Spacer(modifier = Modifier.height(FolderHubRhythm.headerToContentGap))
            }
        }
    }
}

internal fun LazyListScope.folderEmptySection(
    isQueryBlank: Boolean,
    hasAnyDocuments: Boolean,
    searchQuery: String,
    createFolderName: String?,
    onCreateFolderClick: () -> Unit,
    onCreateFolderFromSearch: (String) -> Unit
) {
    item {
        if (isQueryBlank) {
            Column(
                verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.cardGap)
            ) {
                FolderHubNoCustomFoldersEmpty(
                    hasAnyDocuments = hasAnyDocuments,
                    onCreateFolderClick = onCreateFolderClick
                )
            }
        } else {
            FolderHubSearchEmpty(
                query = searchQuery,
                createFolderName = createFolderName,
                onCreateFolderClick = {
                    onCreateFolderFromSearch(createFolderName ?: searchQuery)
                }
            )
        }
    }
}
