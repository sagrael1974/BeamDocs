package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

@Composable
internal fun selectedViewLabel(
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    folders: List<FolderItem>
): String {
    return when {
        activeQuickFilter == QuickFilter.Unfiled -> stringResource(R.string.unfiled_documents)
        activeQuickFilter == QuickFilter.Recent -> stringResource(R.string.quick_filter_recent)
        activeQuickFilter == QuickFilter.ThisMonth -> stringResource(R.string.quick_filter_this_month)
        activeQuickFilter == QuickFilter.Receipts -> stringResource(R.string.category_folder_receipt)
        activeQuickFilter == QuickFilter.Invoices -> stringResource(R.string.quick_filter_invoices)
        currentFilter is FolderFilter.Unfiled -> stringResource(R.string.unfiled_documents)
        currentFilter is FolderFilter.Folder -> folders
            .firstOrNull { it.id == currentFilter.id }
            ?.name
            ?: currentFilter.name
        else -> stringResource(R.string.all_documents)
    }
}
