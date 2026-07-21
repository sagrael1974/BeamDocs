package com.rafaelpaula.beamdocs.documents.ui.list.folders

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

const val MaxPinnedFolders = 4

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
