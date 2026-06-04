package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.SortOrder
import com.rafaelpaula.beamdocs.documents.ui.list.home.ViewSelectorPill
import com.rafaelpaula.beamdocs.documents.ui.list.home.ViewSelectorSheet
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel
import com.rafaelpaula.beamdocs.documents.ui.list.labelRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentsHeaderToolbar(
    sortOrder: SortOrder,
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    selectedDocumentCount: Int,
    counts: HomeViewCounts,
    folders: List<FolderItem>,
    isPro: Boolean,
    onSortClick: () -> Unit,
    onFilterSelected: (FolderFilter) -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRequestFolderOptions: (FolderItem) -> Unit,
    isSelectionMode: Boolean
) {
    var showViewSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    val palette = BeamColors.current
    val visibleDocumentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        selectedDocumentCount,
        selectedDocumentCount
    )
    val documentCountLabel = if (selectedDocumentCount == counts.all) {
        visibleDocumentCountLabel
    } else {
        "$visibleDocumentCountLabel / ${
            pluralStringResource(
                R.plurals.folder_document_count,
                counts.all,
                counts.all
            )
        }"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = documentCountLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ViewSelectorPill(
                label = selectedViewLabel(currentFilter, activeQuickFilter, folders),
                enabled = !isSelectionMode,
                onClick = { showViewSheet = true },
                modifier = Modifier.weight(1f)
            )
            SortPill(
                label = stringResource(sortOrder.labelRes()),
                onClick = onSortClick,
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
            )
        }
    }
    if (showViewSheet) {
        ViewSelectorSheet(
            folders = folders,
            currentFilter = currentFilter,
            activeQuickFilter = activeQuickFilter,
            counts = counts,
            isPro = isPro,
            onFilterSelected = onFilterSelected,
            onQuickFilterSelected = onQuickFilterSelected,
            onCreateFolder = {
                showViewSheet = false
                showCreateFolderDialog = true
            },
            onFolderLongClick = {
                onRequestFolderOptions(it)
                showViewSheet = false
            },
            onDismiss = { showViewSheet = false }
        )
    }
    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { folderName ->
                onCreateFolder(folderName)
                showCreateFolderDialog = false
            }
        )
    }
}

@Composable
private fun SortPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surfaceMuted,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
