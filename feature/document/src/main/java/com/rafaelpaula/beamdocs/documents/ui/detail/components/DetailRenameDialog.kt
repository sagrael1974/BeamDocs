package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction

@Composable
internal fun DetailRenameDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(currentName) }
    val isValid = text.isNotBlank()

    BeamDialog(
        title = stringResource(R.string.rename_dialog_title),
        onDismissRequest = onDismiss,
        confirm = BeamDialogAction(
            label = stringResource(R.string.confirm),
            onClick = { if (isValid) onConfirm(text) },
            enabled = isValid
        )
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.rename_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            isError = !isValid,
            supportingText = {
                if (!isValid) Text(stringResource(R.string.rename_empty_error))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
