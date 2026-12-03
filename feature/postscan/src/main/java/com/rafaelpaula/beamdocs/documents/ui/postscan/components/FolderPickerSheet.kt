package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderPickerSheet(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    canCreateFolder: Boolean,
    onPick: (Long?) -> Unit,
    onCreateFolderClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        // One scrolling area: every row stays reachable at any folder count, font scale or orientation.
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = BeamUi.sheetHorizontalPadding,
                end = BeamUi.sheetHorizontalPadding,
                bottom = BeamUi.bottomSheetBottomPadding
            )
        ) {
            item {
                Text(
                    text = stringResource(R.string.review_folder_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space8)
                )
            }
            item {
                FolderPickerRow(
                    icon = BeamIcons.FolderSelected,
                    label = stringResource(R.string.no_folder),
                    selected = selectedFolderId == null,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onPick(null)
                    }
                )
            }
            items(folders, key = { it.id }) { folder ->
                FolderPickerRow(
                    icon = BeamIcons.Folder,
                    label = folder.name,
                    selected = selectedFolderId == folder.id,
                    onClick = {
                        scope.launch { sheetState.hide() }
                        onPick(folder.id)
                    }
                )
            }
            if (canCreateFolder) {
                item {
                    HorizontalDivider(
                        thickness = BeamUi.borderHairline,
                        modifier = Modifier.padding(vertical = BeamUi.space4, horizontal = BeamUi.space16)
                    )
                    FolderPickerRow(
                        icon = BeamIcons.FolderPlus,
                        label = stringResource(R.string.new_folder_option),
                        selected = false,
                        onClick = {
                            scope.launch { sheetState.hide() }
                            onCreateFolderClick()
                        },
                        accentTint = true
                    )
                }
            }
        }
    }
}

@Composable
internal fun FolderPickerRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentTint: Boolean = false
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val baseTint = when {
        accentTint -> palette.primary
        selected -> palette.primary
        else -> palette.iconSecondary
    }
    Surface(
        onClick = onClick,
        color = if (selected) stateLayer.selectedContainer else Color.Transparent,
        shape = RoundedCornerShape(BeamUi.dialogButtonRadius),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space8, vertical = BeamUi.compactPillPaddingVertical)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.inputHeight)
                .padding(horizontal = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg),
                tint = baseTint
            )
            Spacer(Modifier.width(BeamUi.space16))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (accentTint) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = BeamIcons.Success,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    }
}
