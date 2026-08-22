package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH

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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.textPrimary,
        dragHandle = { BeamBottomSheetDragHandle() }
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
            onNameChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) newFolderName = it },
            onConfirm = { name ->
                onCreateAndMove(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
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
                    color = palette.primary
                )
            },
            leadingContent = {
                Icon(
                    BeamIcons.FolderPlus,
                    contentDescription = null,
                    tint = palette.primary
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

@Composable
private fun CreateFolderDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = BeamColors.current
    val trimmedName = name.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_folder_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Text(
                            text = "${name.length}/$MAX_FOLDER_NAME_LENGTH",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (trimmedName.isNotEmpty()) onConfirm(trimmedName) },
                enabled = trimmedName.isNotEmpty(),
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                    disabledContainerColor = palette.surfaceMuted,
                    disabledContentColor = palette.textMuted
                )
            ) { Text(stringResource(R.string.create_and_move)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}
