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

const val MaxPinnedFolderShortcuts = 4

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
    filter: FolderHubShowFilter?
): List<FolderHubItemUiModel> =
    when (filter) {
        null -> customItems
        FolderHubShowFilter.PINNED_ONLY -> customItems.filter { it.isPinned }
        FolderHubShowFilter.WITH_REMINDERS -> customItems.filter { it.hasReminder }
        FolderHubShowFilter.EMPTY_FOLDERS -> customItems.filter { it.documentCount == 0 }
    }

fun customFolderItemsForMode(
    customItems: List<FolderHubItemUiModel>,
    showFilter: FolderHubShowFilter?,
    isSearchActive: Boolean
): List<FolderHubItemUiModel> =
    if (isSearchActive) customItems else applyFolderShowFilter(customItems, showFilter)

fun nextFolderShowFilter(
    current: FolderHubShowFilter?,
    selected: FolderHubShowFilter
): FolderHubShowFilter? =
    if (current == selected) null else selected

fun visiblePinnedFolderShortcuts(
    customItems: List<FolderHubItemUiModel>,
    locale: Locale = Locale.getDefault()
): List<FolderHubItemUiModel> {
    val collator = Collator.getInstance(locale).apply {
        strength = Collator.PRIMARY
        decomposition = Collator.CANONICAL_DECOMPOSITION
    }

    return customItems
        .filter { it.isPinned }
        .sortedWith { left, right ->
            compareValues(left.createdAt, right.createdAt)
                .thenIfEqual { collator.compare(left.name, right.name) }
                .thenIfEqual { compareValues(left.folder?.id ?: Long.MAX_VALUE, right.folder?.id ?: Long.MAX_VALUE) }
        }
        .take(MaxPinnedFolderShortcuts)
}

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
