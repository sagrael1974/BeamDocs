package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubRhythm
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderUiSort

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderHubFilterButton(
    sort: FolderUiSort,
    showFilters: Set<FolderHubShowFilter>,
    onSortChange: (FolderUiSort) -> Unit,
    onShowFilterChange: (FolderHubShowFilter) -> Unit
) {
    var showSheet by remember { mutableStateOf(false) }
    val palette = BeamColors.current
    val filterLabel = stringResource(R.string.folder_filter_sort)
    Box(
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .clickable(
                role = Role.Button,
                onClick = { showSheet = true }
            )
            .semantics {
                contentDescription = filterLabel
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(FolderHubRhythm.searchControlHeight),
            color = palette.surface,
            contentColor = palette.textSub,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(
                width = BeamUi.borderHairline,
                color = palette.borderSoft
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = BeamIcons.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle = { BeamBottomSheetDragHandle() },
            shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
            containerColor = palette.surfaceHigh,
            contentColor = palette.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .padding(top = BeamUi.space4)
                    .padding(bottom = BeamUi.space24),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Text(
                    text = stringResource(R.string.folder_sort_filter_sheet_title),
                    style = BeamType.sectionTitle,
                    fontWeight = FontWeight.SemiBold
                )
                FolderHubSheetSectionTitle(text = stringResource(R.string.folder_sort_filter_section_sort))
                FolderUiSort.entries.forEach { option ->
                    FolderHubSheetSortRow(
                        label = stringResource(option.labelRes()),
                        selected = option == sort,
                        onClick = { onSortChange(option) }
                    )
                }
                Spacer(modifier = Modifier.height(BeamUi.space4))
                FolderHubSheetSectionTitle(text = stringResource(R.string.folder_sort_filter_section_show))
                FolderHubShowFilter.entries.forEach { option ->
                    FolderHubSheetFilterRow(
                        label = stringResource(option.labelRes()),
                        checked = option in showFilters,
                        onClick = { onShowFilterChange(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubSheetSectionTitle(text: String) {
    Text(
        text = text,
        style = BeamType.caption,
        fontWeight = FontWeight.SemiBold,
        color = BeamColors.current.textSub,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space8)
    )
}

@Composable
private fun FolderHubSheetSortRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        onClick = onClick,
        color = if (selected) stateLayer.selectedContainer else Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.md),
        border = if (selected) {
            BorderStroke(BeamUi.borderHairline, stateLayer.selectedBorder)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = BeamType.buttonLabel,
                color = if (selected) palette.text else palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FolderHubSheetFilterRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        onClick = onClick,
        color = if (checked) stateLayer.selectedContainer else Color.Transparent,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.md),
        border = if (checked) {
            BorderStroke(BeamUi.borderHairline, stateLayer.selectedBorder)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = BeamType.buttonLabel,
                color = if (checked) palette.text else palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun FolderHubShowFilter.labelRes(): Int =
    when (this) {
        FolderHubShowFilter.PINNED_ONLY -> R.string.folder_show_filter_pinned_only
        FolderHubShowFilter.WITH_REMINDERS -> R.string.folder_show_filter_with_reminders
        FolderHubShowFilter.EMPTY_FOLDERS -> R.string.folder_show_filter_empty_folders
    }

private fun FolderUiSort.labelRes(): Int =
    when (this) {
        FolderUiSort.NEWEST -> R.string.folder_sort_newest
        FolderUiSort.DOCUMENT_COUNT_DESC -> R.string.folder_sort_document_count_desc
        FolderUiSort.NAME_ASC -> R.string.folder_sort_name_asc
    }
