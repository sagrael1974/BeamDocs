package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val emptyStateKind = documentListEmptyStateKind(
            query = query,
            currentFilter = currentFilter
        )
        if (emptyStateKind == DocumentListEmptyStateKind.Folder) {
            EmptyStateMotif(icon = BeamIcons.Folder)
        } else {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.thumbnailCompact),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
            )
        }
        Spacer(Modifier.height(BeamUi.space16))

        val emptyText = when {
            query.isNotBlank() -> stringResource(R.string.search_empty_for_query, query)
            documentListFilter == DocumentListFilter.ALL -> stringResource(R.string.no_documents_title)
            documentListFilter == DocumentListFilter.RECENT -> stringResource(R.string.empty_recent_documents)
            documentListFilter == DocumentListFilter.UNASSIGNED -> stringResource(R.string.empty_unassigned_documents)
            quickFilter == QuickFilter.Unfiled -> stringResource(R.string.empty_unsorted_documents)
            quickFilter == QuickFilter.Recent -> stringResource(R.string.empty_recent_documents)
            quickFilter == QuickFilter.ThisMonth -> stringResource(R.string.empty_this_month_documents)
            quickFilter == QuickFilter.Receipts -> stringResource(R.string.empty_receipts_documents)
            quickFilter == QuickFilter.Invoices -> stringResource(R.string.empty_invoices_documents)
            currentFilter is FolderFilter.Unfiled -> stringResource(R.string.empty_unsorted_documents)
            currentFilter is FolderFilter.Folder -> stringResource(
                R.string.empty_folder_documents,
                stringResource(R.string.detail_action_move_short)
            )
            else -> stringResource(R.string.filtered_empty_message)
        }

        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        val linkColors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel)
        if (query.isNotBlank()) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onClearSearch, colors = linkColors) {
                Text(stringResource(R.string.clear_search))
            }
        } else if (onResetFilters != null && emptyStateKind == DocumentListEmptyStateKind.Folder) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onResetFilters, colors = linkColors) {
                Text(stringResource(R.string.empty_folder_view_all_documents))
            }
        } else if (onResetFilters != null && hasActiveViewFilter) {
            Spacer(Modifier.height(BeamUi.space16))
            TextButton(onClick = onResetFilters, colors = linkColors) {
                Text(stringResource(R.string.view_all))
            }
        }

    }
}
