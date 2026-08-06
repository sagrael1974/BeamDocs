package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.FolderPickerSheet

/**
 * The folder picker and the create-folder dialog, which are always shown as a
 * pair: the picker hands over to the dialog and the created folder comes back
 * through the same selection callback. The Smart-state bookkeeping that follows
 * a manual pick stays with the screen — this only draws the two overlays.
 */
@Composable
internal fun PostScanFolderOverlays(
    showFolderPicker: Boolean,
    showCreateFolderDialog: Boolean,
    folders: List<FolderItem>,
    selectedFolderId: Long?,
    onPickFolder: (Long?) -> Unit,
    onCreateFolderClick: () -> Unit,
    onDismissFolderPicker: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onDismissCreateFolderDialog: () -> Unit
) {
    if (showFolderPicker) {
        FolderPickerSheet(
            folders = folders,
            selectedFolderId = selectedFolderId,
            canCreateFolder = true,
            onPick = onPickFolder,
            onCreateFolderClick = onCreateFolderClick,
            onDismiss = onDismissFolderPicker
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = onDismissCreateFolderDialog,
            onConfirm = { folderName ->
                onCreateFolder(folderName)
                onDismissCreateFolderDialog()
            }
        )
    }
}
