package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.folders.domain.model.MAX_FOLDER_NAME_LENGTH

@Composable
fun RenameFolderDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val trimmedName = name.trim()
    val isError = trimmedName.isEmpty() || name.length > MAX_FOLDER_NAME_LENGTH

    BeamDialog(
        title = stringResource(R.string.rename_folder_title),
        onDismissRequest = onDismiss,
        confirm = BeamDialogAction(
            label = stringResource(R.string.confirm),
            onClick = { onConfirm(trimmedName) },
            enabled = !isError
        )
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) name = it },
            label = { Text(stringResource(R.string.folder_name_label)) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(focusedLabelColor = BeamColors.current.primaryLabel),
            isError = isError,
            supportingText = {
                Text(
                    text = if (name.length > MAX_FOLDER_NAME_LENGTH) {
                        stringResource(R.string.error_folder_name_too_long)
                    } else {
                        "${name.length}/$MAX_FOLDER_NAME_LENGTH"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
