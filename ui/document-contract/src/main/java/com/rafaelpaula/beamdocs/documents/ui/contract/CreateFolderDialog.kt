package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldStatus
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogTextField
import com.rafaelpaula.beamdocs.folders.domain.model.MAX_FOLDER_NAME_LENGTH

/** Asks for a new folder name. The typed name lives only as long as the dialog does. */
@Composable
fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    CreateFolderDialog(
        name = folderName,
        onNameChange = { folderName = it },
        onDismiss = onDismiss,
        onConfirm = onConfirm
    )
}

/**
 * The same dialog with the name held by the caller, for a flow that keeps the
 * typed name when the dialog is closed and reopened. [confirmLabel] names what
 * confirming does in that flow.
 */
@Composable
fun CreateFolderDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    confirmLabel: String = stringResource(R.string.confirm)
) {
    val trimmedName = name.trim()
    BeamDialog(
        title = stringResource(R.string.new_folder_title),
        onDismissRequest = onDismiss,
        confirm = BeamDialogAction(
            label = confirmLabel,
            onClick = { if (trimmedName.isNotEmpty()) onConfirm(trimmedName) },
            enabled = trimmedName.isNotEmpty()
        )
    ) {
        // The frame shrinks its body but does not scroll it: with the keyboard open at large text the
        // field scrolls here instead of being cut.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            BeamDialogTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) onNameChange(it) },
                label = stringResource(R.string.folder_name_label),
                status = BeamDialogFieldStatus(counter = "${name.length}/$MAX_FOLDER_NAME_LENGTH")
            )
        }
    }
}
