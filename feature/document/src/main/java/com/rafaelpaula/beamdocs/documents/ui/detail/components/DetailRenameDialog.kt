package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldInput
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogFieldStatus
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogTextField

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
        // The frame shrinks its body but does not scroll it: with the keyboard open at large text the
        // field scrolls here instead of being cut.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            BeamDialogTextField(
                value = text,
                onValueChange = { text = it },
                label = stringResource(R.string.rename_hint),
                status = BeamDialogFieldStatus(
                    errorText = if (isValid) null else stringResource(R.string.rename_empty_error)
                ),
                input = BeamDialogFieldInput(KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            )
        }
    }
}
