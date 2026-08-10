package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import java.text.Collator
import java.util.Locale

enum class FolderUiSort {
    NEWEST,
    NAME_ASC,
    DOCUMENT_COUNT_DESC
}

val DefaultFolderUiSort = FolderUiSort.NEWEST

enum class FolderHubShowFilter {
    PINNED_ONLY,
    WITH_REMINDERS,
    EMPTY_FOLDERS
}

internal enum class FolderNameValidationIssue {
    EMPTY,
    TOO_LONG
}

internal enum class FolderHubShortcutKind {
    UNFILED,
    REMINDERS
}

internal sealed interface FolderHubShortcutTarget {
    data class DocumentList(val filter: DocumentListFilter) : FolderHubShortcutTarget
    data object Reminders : FolderHubShortcutTarget
}

internal data class FolderHubShortcutItem(
    val kind: FolderHubShortcutKind,
    val target: FolderHubShortcutTarget,
    val count: Int
)

internal data class FolderHubShortcutPresentation(
    val visibleCount: Int?,
    val semanticCount: Int,
    val showReminderAttentionDot: Boolean
)

internal fun FolderHubShortcutItem.presentation(): FolderHubShortcutPresentation =
    FolderHubShortcutPresentation(
        visibleCount = null,
        semanticCount = count,
        showReminderAttentionDot = kind == FolderHubShortcutKind.REMINDERS && count > 0
    )

internal enum class FolderRootMetaKind {
    DOCUMENT_COUNT,
    EMPTY
}

internal data class FolderRootSections(
    val pinnedItems: List<FolderHubItemUiModel>,
    val regularItems: List<FolderHubItemUiModel>
)

const val MaxPinnedFolders = 4

/**
 * Shortcut visibility is specified, not incidental: `BeamDocs_UI_System.md:588-592` shows the
 * unfiled pill only while at least one document is unassigned and the reminders pill only while
 * saved reminders exist, and `:582` hides both in search mode. Pills that appear and disappear
 * with the data are the intended behaviour — do not "stabilize" them. Pinned by
 * `FolderHubSortTest`.
 */
internal fun folderHubShortcutItems(
    unfiledDocumentCount: Int,
    reminderCount: Int,
    isSearchActive: Boolean
): List<FolderHubShortcutItem> =
    if (isSearchActive) {
        emptyList()
    } else {
        buildList {
            if (unfiledDocumentCount > 0) {
                add(
                    FolderHubShortcutItem(
                        kind = FolderHubShortcutKind.UNFILED,
                        target = FolderHubShortcutTarget.DocumentList(DocumentListFilter.UNASSIGNED),
                        count = unfiledDocumentCount
                    )
                )
            }
            if (reminderCount > 0) {
                add(
                    FolderHubShortcutItem(
                        kind = FolderHubShortcutKind.REMINDERS,
                        target = FolderHubShortcutTarget.Reminders,
                        count = reminderCount
                    )
                )
            }
        }
    }

/**
 * Show filters are persisted as enum names so they survive process death. Keys from an older
 * build are dropped instead of crashing, and [folderShowFilterKeysOf] always writes them back in
 * declaration order so the stored value stays stable.
 */
internal fun folderShowFiltersFromKeys(keys: List<String>): Set<FolderHubShowFilter> =
    FolderHubShowFilter.entries.filterTo(mutableSetOf()) { it.name in keys }

internal fun folderShowFilterKeysOf(filters: Set<FolderHubShowFilter>): List<String> =
    FolderHubShowFilter.entries.filter { it in filters }.map { it.name }

internal fun activeFolderFilterCount(filters: Set<FolderHubShowFilter>): Int =
    filters.size

internal fun visibleActiveFolderFilterCount(
    filters: Set<FolderHubShowFilter>,
    isSearchActive: Boolean
): Int =
    if (isSearchActive) 0 else activeFolderFilterCount(filters)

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

internal fun shouldShowFolderRootUtilityHeader(
    isSearchActive: Boolean,
    searchExpanded: Boolean = false,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    customFolderCount: Int,
    query: String
): Boolean =
    isSearchActive ||
        searchExpanded ||
        activeQuickFilter != null ||
        showFilters.isNotEmpty() ||
        customFolderCount > 0 ||
        query.isNotBlank()

/**
 * The filter action now lives in the top pill instead of the utility header, so it needs the
 * same predicate the header uses plus the two states in which a filter makes no sense:
 * the empty root (nothing to filter) and inline search (search ignores folder filters).
 */
internal fun shouldShowFolderFilterAction(
    isSearchActive: Boolean,
    searchExpanded: Boolean,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    customFolderCount: Int,
    query: String
): Boolean =
    !isSearchActive &&
        !searchExpanded &&
        shouldShowFolderRootUtilityHeader(
            isSearchActive = isSearchActive,
            searchExpanded = searchExpanded,
            activeQuickFilter = activeQuickFilter,
            showFilters = showFilters,
            customFolderCount = customFolderCount,
            query = query
        )

/** Drives the active dot on the filter action: any non-default sort or any show filter. */
internal fun isFolderViewAdjusted(
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>
): Boolean =
    sort != DefaultFolderUiSort || showFilters.isNotEmpty()

internal fun folderNameValidationIssue(
    folderName: String,
    revealEmptyError: Boolean
): FolderNameValidationIssue? =
    when {
        folderName.length > MAX_FOLDER_NAME_LENGTH -> FolderNameValidationIssue.TOO_LONG
        folderName.trim().isEmpty() && revealEmptyError -> FolderNameValidationIssue.EMPTY
        else -> null
    }

internal fun canSubmitFolderName(folderName: String): Boolean =
    folderName.trim().isNotEmpty() && folderName.length <= MAX_FOLDER_NAME_LENGTH

internal fun FolderNameValidationIssue.errorTextRes(): Int =
    when (this) {
        FolderNameValidationIssue.EMPTY -> R.string.rename_empty_error
        FolderNameValidationIssue.TOO_LONG -> R.string.error_folder_name_too_long
    }

internal fun folderRootMetaKind(documentCount: Int): FolderRootMetaKind =
    if (documentCount > 0) FolderRootMetaKind.DOCUMENT_COUNT else FolderRootMetaKind.EMPTY

internal fun splitPinnedFolderSections(
    items: List<FolderHubItemUiModel>
): FolderRootSections =
    FolderRootSections(
        pinnedItems = items.filter { it.isPinned && it.kind == FolderHubItemKind.CUSTOM_FOLDER },
        regularItems = items.filterNot { it.isPinned && it.kind == FolderHubItemKind.CUSTOM_FOLDER }
    )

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
