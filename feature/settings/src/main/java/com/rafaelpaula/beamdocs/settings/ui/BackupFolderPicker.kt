package com.rafaelpaula.beamdocs.settings.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.launch.launchOrNoHandler

/**
 * Opens the system folder picker and reports the raw pick back to the ViewModel.
 *
 * The picker can be started by the screen or requested by the ViewModel, and both paths have to
 * remember which selection the result belongs to, so the pending intent is tracked in one place
 * instead of at each call site. That purpose is saved state: an activity recreation while the
 * system picker is open must not turn the result into another task. A result that arrives with no
 * purpose (a second delivery of one already handled) runs nothing.
 *
 * When no app on the device can pick a folder the launch throws and no result ever arrives, so
 * the pending intent is cleared again and [onNoHandler] tells the user. Nothing else changes:
 * the ViewModel acts on a folder only from the result. Any other launch failure propagates.
 */
internal class BackupFolderPickerController(
    private val launchPicker: () -> Unit,
    private val setPendingIntent: (BackupFolderSelectionIntent?) -> Unit,
    private val onNoHandler: () -> Unit,
) {
    fun launch(intent: BackupFolderSelectionIntent) {
        setPendingIntent(intent)
        launchOrNoHandler(
            launch = launchPicker,
            onNoHandler = {
                setPendingIntent(null)
                onNoHandler()
            }
        )
    }
}

@Composable
internal fun rememberBackupFolderPicker(
    folder: BackupFolderBinding,
    onNoHandler: () -> Unit
): BackupFolderPickerController {
    var activeIntent by rememberSaveable { mutableStateOf<BackupFolderSelectionIntent?>(null) }
    val currentFolder by rememberUpdatedState(folder)
    val currentOnNoHandler by rememberUpdatedState(onNoHandler)

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val selectionIntent = activeIntent ?: return@rememberLauncherForActivityResult
        activeIntent = null
        val picked = result.data?.data ?: return@rememberLauncherForActivityResult
        // Raw picker result only: persisting the grant and reading the folder name is a SAF
        // boundary and lives behind the backup repository.
        currentFolder.onFolderPicked(
            OperationalUri.from(picked),
            result.data?.flags ?: 0,
            selectionIntent
        )
    }
    val controller = remember(launcher) {
        BackupFolderPickerController(
            launchPicker = { launcher.launch(createBackupFolderPickerIntent()) },
            setPendingIntent = { activeIntent = it },
            onNoHandler = { currentOnNoHandler() }
        )
    }

    LaunchedEffect(folder.pendingIntent) {
        val requested = folder.pendingIntent ?: return@LaunchedEffect
        folder.onPickerConsumed()
        controller.launch(requested)
    }
    return controller
}

private fun createBackupFolderPickerIntent(): Intent =
    Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
    }
