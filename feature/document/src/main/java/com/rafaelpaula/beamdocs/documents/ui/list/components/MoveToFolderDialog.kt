package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.CreateFolderDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToFolderDialog(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    showSelectedFolderCheck: Boolean,
    onMove: (Long?) -> Unit,
    onCreateAndMove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = BeamColors.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        MoveToFolderSheetContent(
            folders = folders,
            selectedFolderId = selectedFolderId,
            showSelectedFolderCheck = showSelectedFolderCheck,
            onMove = onMove,
            onCreateFolder = { showCreateDialog = true }
        )
    }

    if (showCreateDialog) {
        CreateFolderDialog(
            name = newFolderName,
            onNameChange = { newFolderName = it },
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateAndMove(name)
                showCreateDialog = false
            },
            confirmLabel = stringResource(R.string.create_and_move)
        )
    }
}

@Composable
private fun MoveToFolderSheetContent(
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    showSelectedFolderCheck: Boolean,
    onMove: (Long?) -> Unit,
    onCreateFolder: () -> Unit
) {
    val palette = BeamColors.current
    val folderListItemColors = ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = palette.textPrimary,
        leadingIconColor = palette.iconSecondary,
        trailingIconColor = palette.primary
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding)
    ) {
        Text(
            text = stringResource(R.string.move_to_folder),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8)
        )
        ListItem(
            headlineContent = {
                Text(
                    text = stringResource(R.string.new_folder_option),
                    color = palette.primaryLabel
                )
            },
            leadingContent = {
                Icon(
                    BeamIcons.FolderPlus,
                    contentDescription = null,
                    tint = palette.primaryLabel
                )
            },
            colors = folderListItemColors,
            modifier = Modifier.clickable(onClick = onCreateFolder)
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = BeamUi.space4),
            thickness = BeamUi.borderHairline,
            color = palette.divider
        )
        LazyColumn(modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)) {
            item {
                MoveTargetRow(
                    label = stringResource(R.string.no_folder),
                    icon = BeamIcons.FolderSelected,
                    isSelected = showSelectedFolderCheck && selectedFolderId == null,
                    colors = folderListItemColors,
                    onClick = { onMove(null) }
                )
            }
            items(folders) { folder ->
                MoveTargetRow(
                    label = folder.name,
                    icon = BeamIcons.Folder,
                    isSelected = showSelectedFolderCheck && selectedFolderId == folder.id,
                    colors = folderListItemColors,
                    onClick = { onMove(folder.id) }
                )
            }
            item {
                Spacer(Modifier.height(BeamUi.space12))
            }
        }
    }
}

@Composable
private fun MoveTargetRow(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    colors: ListItemColors,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            if (isSelected) {
                Icon(BeamIcons.Check, contentDescription = null)
            }
        },
        colors = colors,
        modifier = Modifier
            .semantics { this.selected = isSelected }
            .clickable(onClick = onClick)
    )
}
