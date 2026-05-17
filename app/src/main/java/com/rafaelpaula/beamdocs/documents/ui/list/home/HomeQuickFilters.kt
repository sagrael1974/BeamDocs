package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamFilterChip
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

private data class FilterData(
    val filter: QuickFilter?,
    val labelRes: Int,
    val count: Int
)

@Composable
internal fun HomeQuickFilters(
    counts: HomeViewCounts,
    activeFilter: QuickFilter?,
    onFilterSelected: (QuickFilter?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = BeamUi.compactPadding)
) {
    val filters = listOf(
        FilterData(null, R.string.all_documents, counts.all),
        FilterData(QuickFilter.ToSign, R.string.pending_signature_filter, counts.toSign),
        FilterData(QuickFilter.Unfiled, R.string.unsorted, counts.unfiled),
        FilterData(QuickFilter.Recent, R.string.quick_filter_recent, counts.recent),
        FilterData(QuickFilter.ThisMonth, R.string.quick_filter_this_month, counts.thisMonth),
        FilterData(QuickFilter.Receipts, R.string.category_folder_receipt, counts.receipts),
        FilterData(QuickFilter.Invoices, R.string.quick_filter_invoices, counts.invoices)
    )

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        contentPadding = contentPadding
    ) {
        items(filters) { item ->
            val isSelected = activeFilter == item.filter
            val labelText = if (item.count > 0) "${stringResource(item.labelRes)} ${item.count}" else stringResource(item.labelRes)
            
            BeamFilterChip(
                label = labelText,
                selected = isSelected,
                onClick = { onFilterSelected(item.filter) }
            )
        }
    }
}

