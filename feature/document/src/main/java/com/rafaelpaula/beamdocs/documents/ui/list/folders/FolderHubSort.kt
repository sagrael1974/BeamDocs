package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.preferences.FolderViewMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import java.text.Collator
import java.util.Locale

enum class FolderUiSort {
    NEWEST,
    NAME_ASC,
    DOCUMENT_COUNT_DESC
}

enum class FolderHubShowFilter {
    PINNED_ONLY,
    WITH_REMINDERS,
    EMPTY_FOLDERS
}

internal enum class FolderOrganizerHeroMode {
    WAITING,
    SORTED
}

internal data class FolderOrganizerHeroState(
    val unfiledDocumentCount: Int,
    val mode: FolderOrganizerHeroMode
) {
    val hasPrimaryAction: Boolean
        get() = mode == FolderOrganizerHeroMode.WAITING
}

internal enum class FolderRootMetaKind {
    DOCUMENT_COUNT,
    EMPTY
}

const val MaxPinnedFolders = 4

internal fun organizerHeroStateFor(unfiledDocumentCount: Int): FolderOrganizerHeroState {
    val count = unfiledDocumentCount.coerceAtLeast(0)
    return FolderOrganizerHeroState(
        unfiledDocumentCount = count,
        mode = if (count > 0) FolderOrganizerHeroMode.WAITING else FolderOrganizerHeroMode.SORTED
    )
}

internal fun activeFolderFilterCount(filters: Set<FolderHubShowFilter>): Int =
    filters.size

internal fun visibleActiveFolderFilterCount(
    filters: Set<FolderHubShowFilter>,
    isSearchActive: Boolean
): Int =
    if (isSearchActive) 0 else activeFolderFilterCount(filters)

internal fun shouldShowOrganizerHero(
    isSearchActive: Boolean,
    isLoading: Boolean
): Boolean =
    !isSearchActive && !isLoading

internal fun folderLibraryTitleRes(
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?
): Int =
    when {
        isSearchActive -> R.string.folders_search_results_title
        activeQuickFilter == QuickFilter.Unfiled -> R.string.unfiled_documents
        activeQuickFilter == QuickFilter.Recent -> R.string.quick_filter_recent
        else -> R.string.folders_your_folders_section
    }

internal fun folderRootMetaKind(documentCount: Int): FolderRootMetaKind =
    if (documentCount > 0) FolderRootMetaKind.DOCUMENT_COUNT else FolderRootMetaKind.EMPTY

internal fun FolderViewMode.toggle(): FolderViewMode =
    when (this) {
        FolderViewMode.LIST -> FolderViewMode.GRID
        FolderViewMode.GRID -> FolderViewMode.LIST
    }

fun sortFolderCards(
    customItems: List<FolderHubItemUiModel>,
    sort: FolderUiSort,
    locale: Locale = Locale.getDefault()
): List<FolderHubItemUiModel> {
    val collator = Collator.getInstance(locale).apply {
        strength = Collator.PRIMARY
        decomposition = Collator.CANONICAL_DECOMPOSITION
    }

    return customItems.sortedWith { left, right ->
        compareValuesBy(left, right) { item -> if (item.isPinned) 0 else 1 }
            .thenIfEqual { compareBySort(left, right, sort, collator) }
            .thenIfEqual { compareValues(left.folder?.id ?: Long.MAX_VALUE, right.folder?.id ?: Long.MAX_VALUE) }
    }
}

fun applyFolderShowFilter(
    customItems: List<FolderHubItemUiModel>,
    filters: Set<FolderHubShowFilter>
): List<FolderHubItemUiModel> =
    customItems.filter { item ->
        filters.all { filter ->
            when (filter) {
                FolderHubShowFilter.PINNED_ONLY -> item.isPinned
                FolderHubShowFilter.WITH_REMINDERS -> item.hasReminder
                FolderHubShowFilter.EMPTY_FOLDERS -> item.documentCount == 0
            }
        }
    }

fun customFolderItemsForMode(
    customItems: List<FolderHubItemUiModel>,
    showFilters: Set<FolderHubShowFilter>,
    isSearchActive: Boolean
): List<FolderHubItemUiModel> =
    if (isSearchActive) customItems else applyFolderShowFilter(customItems, showFilters)

fun nextFolderShowFilters(
    current: Set<FolderHubShowFilter>,
    selected: FolderHubShowFilter
): Set<FolderHubShowFilter> =
    if (selected in current) current - selected else current + selected

private fun compareBySort(
    left: FolderHubItemUiModel,
    right: FolderHubItemUiModel,
    sort: FolderUiSort,
    collator: Collator
): Int =
    when (sort) {
        FolderUiSort.NEWEST ->
            compareValues(
                right.latestDocumentCreatedAt ?: Long.MIN_VALUE,
                left.latestDocumentCreatedAt ?: Long.MIN_VALUE
            )
                .thenIfEqual { collator.compare(left.name, right.name) }
        FolderUiSort.NAME_ASC ->
            collator.compare(left.name, right.name)
                .thenIfEqual { compareValues(right.createdAt, left.createdAt) }
        FolderUiSort.DOCUMENT_COUNT_DESC ->
            compareValues(right.documentCount, left.documentCount)
                .thenIfEqual { compareValues(right.createdAt, left.createdAt) }
                .thenIfEqual { collator.compare(left.name, right.name) }
    }

private inline fun Int.thenIfEqual(next: () -> Int): Int =
    if (this == 0) next() else this
