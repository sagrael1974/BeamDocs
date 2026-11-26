package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteFolderConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderOptionsBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.components.RenameFolderDialog

/**
 * The confirmations the ViewModel asks for through events: destructive deletes, the folder options
 * sheet and rename. Each one clears its request before acting, so no dialog can be answered twice.
 */
@Composable
internal fun DocumentsRouteDialogs(
    state: DocumentsRouteState,
    onAction: (DocumentsAction) -> Unit
) {
    state.folderToDelete?.let { (folder, count) ->
        DeleteFolderConfirmDialog(
            folderName = folder.name,
            documentCount = count,
            onConfirm = {
                onAction(DocumentsAction.ConfirmDeleteFolder(folder.id))
                state.folderToDelete = null
            },
            onDismiss = { state.folderToDelete = null }
        )
    }
    state.documentsToDelete?.let { ids ->
        DeleteConfirmDialog(
            count = ids.size,
            onConfirm = {
                onAction(DocumentsAction.ConfirmDelete(ids))
                state.documentsToDelete = null
            },
            onDismiss = { state.documentsToDelete = null }
        )
    }
    state.reminderToDelete?.let { reminder ->
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            message = stringResource(R.string.reminder_delete_body, reminder.title),
            confirmLabel = stringResource(R.string.reminder_delete),
            onConfirm = {
                onAction(DocumentsAction.DeleteReminder(reminder.reminderId))
                state.reminderToDelete = null
            },
            onDismiss = { state.reminderToDelete = null }
        )
    }
    state.optionsFolder?.let { (folder, count) ->
        FolderOptionsBottomSheet(
            folderName = folder.name,
            documentCount = count,
            isPinned = folder.isPinned,
            onTogglePinned = {
                onAction(DocumentsAction.SetFolderPinned(folder.id, !folder.isPinned))
                state.optionsFolder = null
            },
            onRename = {
                state.folderToRename = folder
                state.optionsFolder = null
            },
            onDelete = {
                state.folderToDelete = folder to count
                state.optionsFolder = null
            },
            onDismiss = { state.optionsFolder = null }
        )
    }
    state.folderToRename?.let { folder ->
        RenameFolderDialog(
            currentName = folder.name,
            onConfirm = { newName ->
                onAction(DocumentsAction.RenameFolder(folder.id, newName))
                state.folderToRename = null
            },
            onDismiss = { state.folderToRename = null }
        )
    }
}
