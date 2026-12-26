package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceDivider
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceRow
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.FolderChoiceTitle
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.NewFolderChoiceRow
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem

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
    var showCreateDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
    // One scrolling area: every row stays reachable at any folder count, font scale or orientation.
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = BeamUi.bottomSheetBottomPadding)
    ) {
        item { FolderChoiceTitle(stringResource(R.string.move_to_folder)) }
        item {
            NewFolderChoiceRow(onClick = onCreateFolder)
            FolderChoiceDivider()
        }
        item {
            MoveTargetRow(
                folderId = null,
                label = stringResource(R.string.no_folder),
                isSelected = showSelectedFolderCheck && selectedFolderId == null,
                onMove = onMove
            )
        }
        items(folders, key = { it.id }) { folder ->
            MoveTargetRow(
                folderId = folder.id,
                label = folder.name,
                isSelected = showSelectedFolderCheck && selectedFolderId == folder.id,
                onMove = onMove
            )
        }
    }
}

@Composable
private fun MoveTargetRow(folderId: Long?, label: String, isSelected: Boolean, onMove: (Long?) -> Unit) {
    FolderChoiceRow(
        folderId = folderId,
        label = label,
        selected = isSelected,
        onClick = { onMove(folderId) },
        modifier = Modifier.semantics { this.selected = isSelected }
    )
}
