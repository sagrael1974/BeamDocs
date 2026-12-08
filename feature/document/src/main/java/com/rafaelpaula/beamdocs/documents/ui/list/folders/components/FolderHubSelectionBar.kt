package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem

@Composable
internal fun FolderHubSelectionBar(
    selectedCount: Int,
    totalCount: Int,
    selectedSingleFolder: FolderItem?,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOptionsClick: (FolderItem) -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = BeamUi.space24),
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderSelectionCountChip(selectedCount = selectedCount)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onClearSelection,
                modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = BeamColors.current.primaryLabel)
            ) {
                Text(
                    text = stringResource(R.string.folder_selection_clear),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selectedCount < totalCount) {
                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier.size(BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = BeamIcons.Selection,
                        contentDescription = stringResource(R.string.folder_selection_select_all)
                    )
                }
            }
            FolderSelectionOverflowMenu(
                canSelectAll = selectedCount < totalCount,
                selectedSingleFolder = selectedSingleFolder,
                onSelectAll = onSelectAll,
                onClearSelection = onClearSelection,
                onOptionsClick = onOptionsClick
            )
        }
    }
}

/** The leading "n selected" chip; it carries the selection count only. */
@Composable
private fun FolderSelectionCountChip(selectedCount: Int) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    Surface(
        color = stateLayer.selectedContainer,
        contentColor = palette.primaryLabel,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(
            BeamUi.borderHairline,
            stateLayer.selectedBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Check,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = BeamType.chipLabel,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Overflow of the selection bar. Folder options stay reachable only for a single
 * selected folder, which is what the disabled row communicates.
 */
@Composable
private fun FolderSelectionOverflowMenu(
    canSelectAll: Boolean,
    selectedSingleFolder: FolderItem?,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOptionsClick: (FolderItem) -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { overflowExpanded = true },
            modifier = Modifier.size(BeamUi.minTouchTarget)
        ) {
            Icon(
                imageVector = BeamIcons.MoreVertical,
                contentDescription = stringResource(R.string.folder_selection_more)
            )
        }
        BeamDropdownMenu(
            expanded = overflowExpanded,
            onDismissRequest = { overflowExpanded = false }
        ) {
            BeamMenuRow(
                icon = BeamIcons.MoreVertical,
                label = stringResource(R.string.folder_selection_options),
                enabled = selectedSingleFolder != null,
                onClick = {
                    overflowExpanded = false
                    selectedSingleFolder?.let(onOptionsClick)
                }
            )
            BeamMenuRow(
                icon = BeamIcons.Selection,
                label = stringResource(R.string.folder_selection_select_all),
                enabled = canSelectAll,
                onClick = {
                    overflowExpanded = false
                    onSelectAll()
                }
            )
            BeamMenuRow(
                icon = BeamIcons.Close,
                label = stringResource(R.string.folder_selection_clear),
                onClick = {
                    overflowExpanded = false
                    onClearSelection()
                }
            )
        }
    }
}
