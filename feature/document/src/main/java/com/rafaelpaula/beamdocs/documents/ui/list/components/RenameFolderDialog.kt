package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH

@Composable
fun RenameFolderDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val trimmedName = name.trim()
    val isError = trimmedName.isEmpty() || name.length > MAX_FOLDER_NAME_LENGTH

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_folder_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) name = it },
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    singleLine = true,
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
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmedName) },
                enabled = !isError,
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

