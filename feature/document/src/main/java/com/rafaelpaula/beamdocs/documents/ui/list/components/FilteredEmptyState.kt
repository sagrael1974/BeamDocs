package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

internal enum class DocumentListEmptyStateKind {
    SearchResults,
    Folder,
    Default
}

internal fun documentListEmptyStateKind(
    query: String,
    currentFilter: FolderFilter
): DocumentListEmptyStateKind =
    when {
        query.isNotBlank() -> DocumentListEmptyStateKind.SearchResults
        currentFilter is FolderFilter.Folder -> DocumentListEmptyStateKind.Folder
        else -> DocumentListEmptyStateKind.Default
    }

/**
 * Whether an empty list may offer the reset of its four filters, as a link or as the empty
 * folder's pill (rule M1): never on a nested list ([documentListFilter] not `null`, whatever its
 * value), with inline Search open or closed; Back leaves a nested list. An eligibility only: the
 * generic link also needs an active view filter.
 */
internal fun emptyListOffersReset(documentListFilter: DocumentListFilter?): Boolean =
    documentListFilter == null

/** What an empty list says and the art above it; the first match in [filteredEmptyMessage] wins. */
internal enum class FilteredEmptyMessage(@param:StringRes val titleRes: Int, val art: FilteredEmptyArt) {
    Query(R.string.search_empty_for_query, FilteredEmptyArt.Search),
    Library(R.string.no_documents_title, FilteredEmptyArt.Illustration),
    Recent(R.string.empty_recent_documents, FilteredEmptyArt.Document),
    Unassigned(R.string.empty_unassigned_documents, FilteredEmptyArt.Folder),
    Unfiled(R.string.empty_unsorted_documents, FilteredEmptyArt.Folder),
    ThisMonth(R.string.empty_this_month_documents, FilteredEmptyArt.Document),
    Receipts(R.string.empty_receipts_documents, FilteredEmptyArt.Document),
    Invoices(R.string.empty_invoices_documents, FilteredEmptyArt.Document),
    Folder(R.string.empty_folder_title, FilteredEmptyArt.Folder),
    Other(R.string.filtered_empty_message, FilteredEmptyArt.Document)
}

internal enum class FilteredEmptyArt { Illustration, Search, Folder, Document }

internal fun filteredEmptyMessage(
    query: String,
    documentListFilter: DocumentListFilter?,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?
): FilteredEmptyMessage = when {
    query.isNotBlank() -> FilteredEmptyMessage.Query
    documentListFilter == DocumentListFilter.ALL -> FilteredEmptyMessage.Library
    documentListFilter == DocumentListFilter.RECENT -> FilteredEmptyMessage.Recent
    documentListFilter == DocumentListFilter.UNASSIGNED -> FilteredEmptyMessage.Unassigned
    quickFilter == QuickFilter.Unfiled -> FilteredEmptyMessage.Unfiled
    quickFilter == QuickFilter.Recent -> FilteredEmptyMessage.Recent
    quickFilter == QuickFilter.ThisMonth -> FilteredEmptyMessage.ThisMonth
    quickFilter == QuickFilter.Receipts -> FilteredEmptyMessage.Receipts
    quickFilter == QuickFilter.Invoices -> FilteredEmptyMessage.Invoices
    currentFilter is FolderFilter.Unfiled -> FilteredEmptyMessage.Unfiled
    currentFilter is FolderFilter.Folder -> FilteredEmptyMessage.Folder
    else -> FilteredEmptyMessage.Other
}

/** An empty list without the empty folder's hero: its sentence as the title and its way out as a tonal pill. */
@Composable
internal fun FilteredEmptyState(
    query: String,
    documentListFilter: DocumentListFilter?,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    hasActiveViewFilter: Boolean,
    onClearSearch: () -> Unit,
    /** The reset, `null` where [emptyListOffersReset] says no: then neither link is drawn. */
    onResetFilters: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val message = filteredEmptyMessage(query, documentListFilter, currentFilter, quickFilter)
    val inFolder = documentListEmptyStateKind(query, currentFilter) == DocumentListEmptyStateKind.Folder
    val action: Pair<Int, () -> Unit>? = when {
        query.isNotBlank() -> R.string.clear_search to onClearSearch
        onResetFilters != null && inFolder -> R.string.empty_folder_view_all_documents to onResetFilters
        onResetFilters != null && hasActiveViewFilter -> R.string.view_all to onResetFilters
        else -> null
    }
    EmptyStateBlock(
        title = if (message == FilteredEmptyMessage.Query) {
            stringResource(message.titleRes, query)
        } else {
            stringResource(message.titleRes)
        },
        modifier = modifier.padding(vertical = BeamUi.space48),
        body = if (message == FilteredEmptyMessage.Folder) emptyFolderBody() else null,
        art = { FilteredEmptyArtwork(message.art) },
        artGap = if (message.art == FilteredEmptyArt.Illustration) EmptyStateIllustrationGap else BeamUi.space20,
        actions = action?.let { (labelRes, onClick) ->
            { EmptyStateTonalAction(label = stringResource(labelRes), onClick = onClick) }
        }
    )
}

@Composable
private fun FilteredEmptyArtwork(art: FilteredEmptyArt) {
    when (art) {
        FilteredEmptyArt.Illustration -> EmptyStateIllustration(EmptyStateIllustrationKind.Scan)
        FilteredEmptyArt.Search -> EmptyStateTile(BeamIcons.Search)
        FilteredEmptyArt.Folder -> EmptyStateTile(BeamIcons.Folder)
        FilteredEmptyArt.Document -> EmptyStateTile(BeamIcons.Document)
    }
}
