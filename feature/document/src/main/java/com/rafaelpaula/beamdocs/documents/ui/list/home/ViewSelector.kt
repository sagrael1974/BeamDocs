package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.LabelOff
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.billing.FeatureManager
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

@Composable
internal fun selectedViewLabel(
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    folders: List<FolderItem>
): String {
    return when {
        activeQuickFilter == QuickFilter.ToSign -> stringResource(R.string.pending_signature_filter)
        activeQuickFilter == QuickFilter.Unfiled -> stringResource(R.string.unsorted)
        activeQuickFilter == QuickFilter.Recent -> stringResource(R.string.quick_filter_recent)
        activeQuickFilter == QuickFilter.ThisMonth -> stringResource(R.string.quick_filter_this_month)
        activeQuickFilter == QuickFilter.Receipts -> stringResource(R.string.category_folder_receipt)
        activeQuickFilter == QuickFilter.Invoices -> stringResource(R.string.quick_filter_invoices)
        currentFilter is FolderFilter.Unfiled -> stringResource(R.string.unsorted)
        currentFilter is FolderFilter.PendingSignature -> stringResource(R.string.pending_signature_filter)
        currentFilter is FolderFilter.Folder -> folders
            .firstOrNull { it.id == currentFilter.id }
            ?.name
            ?: currentFilter.name
        else -> stringResource(R.string.all_documents)
    }
}

@Composable
internal fun ViewSelectorPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .clip(RoundedCornerShape(BeamRadius.pill))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surfaceMuted,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun ViewSelectorSheet(
    folders: List<FolderItem>,
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    counts: HomeViewCounts,
    isPro: Boolean,
    onFilterSelected: (FolderFilter) -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onCreateFolder: () -> Unit,
    onFolderLongClick: (FolderItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.home_views_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            ViewSelectorRow(
                label = stringResource(R.string.all_documents),
                selected = currentFilter is FolderFilter.All && activeQuickFilter == null,
                count = counts.all,
                icon = Icons.Default.GridView,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(null)
                    onDismiss()
                }
            )
            ViewSelectorRow(
                label = stringResource(R.string.unsorted),
                selected = (currentFilter is FolderFilter.Unfiled && activeQuickFilter == null) ||
                    activeQuickFilter == QuickFilter.Unfiled,
                count = counts.unfiled,
                icon = Icons.AutoMirrored.Filled.LabelOff,
                onClick = {
                    onFilterSelected(FolderFilter.Unfiled)
                    onQuickFilterSelected(null)
                    onDismiss()
                }
            )
            if (counts.toSign > 0 || currentFilter is FolderFilter.PendingSignature) {
                ViewSelectorRow(
                    label = stringResource(R.string.pending_signature_filter),
                    selected = (currentFilter is FolderFilter.PendingSignature && activeQuickFilter == null) ||
                        activeQuickFilter == QuickFilter.ToSign,
                    count = counts.toSign,
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    onClick = {
                        onFilterSelected(FolderFilter.PendingSignature)
                        onQuickFilterSelected(null)
                        onDismiss()
                    }
                )
            }

            // Quick Filters Section
            ViewSelectorRow(
                label = stringResource(R.string.quick_filter_recent),
                selected = activeQuickFilter == QuickFilter.Recent,
                count = counts.recent,
                icon = Icons.Default.History,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(if (activeQuickFilter == QuickFilter.Recent) null else QuickFilter.Recent)
                    onDismiss()
                }
            )
            ViewSelectorRow(
                label = stringResource(R.string.quick_filter_this_month),
                selected = activeQuickFilter == QuickFilter.ThisMonth,
                count = counts.thisMonth,
                icon = Icons.Default.CalendarMonth,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(if (activeQuickFilter == QuickFilter.ThisMonth) null else QuickFilter.ThisMonth)
                    onDismiss()
                }
            )
            ViewSelectorRow(
                label = stringResource(R.string.category_folder_receipt),
                selected = activeQuickFilter == QuickFilter.Receipts,
                count = counts.receipts,
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(if (activeQuickFilter == QuickFilter.Receipts) null else QuickFilter.Receipts)
                    onDismiss()
                }
            )
            ViewSelectorRow(
                label = stringResource(R.string.quick_filter_invoices),
                selected = activeQuickFilter == QuickFilter.Invoices,
                count = counts.invoices,
                icon = Icons.Default.Description,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(if (activeQuickFilter == QuickFilter.Invoices) null else QuickFilter.Invoices)
                    onDismiss()
                }
            )
            if (folders.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.folders),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            folders.forEach { folder ->
                val isSelected = (currentFilter as? FolderFilter.Folder)?.id == folder.id
                ViewSelectorRow(
                    label = folder.name,
                    selected = isSelected,
                    onClick = {
                        onFilterSelected(FolderFilter.Folder(folder.id, folder.name))
                        onQuickFilterSelected(null)
                        onDismiss()
                    },
                    onLongClick = { onFolderLongClick(folder) }
                )
            }
            if (isPro || folders.size < FeatureManager.FREE_CUSTOM_FOLDER_LIMIT) {
                ViewSelectorRow(
                    label = stringResource(R.string.new_folder_option),
                    selected = false,
                    onClick = onCreateFolder,
                    icon = Icons.Default.CreateNewFolder
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ViewSelectorRow(
    label: String,
    selected: Boolean,
    count: Int? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector = Icons.Default.Folder
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val palette = BeamColors.current
    val shape = RoundedCornerShape(14.dp)
    val selectedContentColor = if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (onLongClick != null) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                }
            )
            .background(
                if (selected) palette.primaryCont
                else Color.Transparent
            )
            .border(
                width = BeamUi.borderThin,
                color = if (selected) palette.primary.copy(alpha = 0.32f) else Color.Transparent,
                shape = shape
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconMd),
            tint = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = selectedContentColor
            )
        }
    }
}
