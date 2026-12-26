package com.rafaelpaula.beamdocs.documents.ui.list.components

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

@Composable
fun RenameFolderDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val trimmedName = name.trim()
    val isTooLong = name.length > MAX_FOLDER_NAME_LENGTH
    val isError = trimmedName.isEmpty() || isTooLong

    BeamDialog(
        title = stringResource(R.string.rename_folder_title),
        onDismissRequest = onDismiss,
        confirm = BeamDialogAction(
            label = stringResource(R.string.confirm),
            onClick = { onConfirm(trimmedName) },
            enabled = !isError
        )
    ) {
        // The frame shrinks its body but does not scroll it: with the keyboard open at large text the
        // field scrolls here instead of being cut.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            BeamDialogTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) name = it },
                label = stringResource(R.string.folder_name_label),
                status = BeamDialogFieldStatus(
                    errorText = if (isTooLong) stringResource(R.string.error_folder_name_too_long) else null,
                    isError = isError,
                    counter = if (isTooLong) null else "${name.length}/$MAX_FOLDER_NAME_LENGTH"
                )
            )
        }
    }
}
