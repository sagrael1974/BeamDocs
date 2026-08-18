package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.FolderPickerSheet
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanFolderOverlayActions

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
    actions: PostScanFolderOverlayActions
) {
    if (showFolderPicker) {
        FolderPickerSheet(
            folders = folders,
            selectedFolderId = selectedFolderId,
            canCreateFolder = true,
            onPick = actions.onPickFolder,
            onCreateFolderClick = actions.onCreateFolderClick,
            onDismiss = actions.onDismissFolderPicker
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = actions.onDismissCreateFolderDialog,
            onConfirm = { folderName ->
                actions.onCreateFolder(folderName)
                actions.onDismissCreateFolderDialog()
            }
        )
    }
}
