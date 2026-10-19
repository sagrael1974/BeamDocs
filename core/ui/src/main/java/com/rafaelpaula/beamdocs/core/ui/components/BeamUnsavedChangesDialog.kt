package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Leaving would lose unsaved work: save it, discard it or keep editing.
 *
 * Keep editing is the dismiss, so Back and a tap outside choose it too and nothing is lost by
 * accident. Discard is the danger pill at the start of the row and Save the plain primary
 * confirm at its end, with Keep editing between them. The frame is [BeamDialogFrame]'s.
 */
@Composable
fun BeamUnsavedChangesDialog(
    title: String,
    message: String,
    save: BeamDialogAction,
    discard: BeamDialogAction,
    keepEditingLabel: String,
    onKeepEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    BeamDialogFrame(
        title = title,
        message = message,
        onDismissRequest = onKeepEditing,
        modifier = modifier,
        buttons = {
            BeamDialogConfirmButton(
                label = discard.label,
                onClick = discard.onClick,
                tone = BeamDialogConfirmTone.Destructive,
                enabled = discard.enabled
            )
            BeamDialogDismissButton(onClick = onKeepEditing, label = keepEditingLabel)
            BeamDialogConfirmButton(
                label = save.label,
                onClick = save.onClick,
                tone = BeamDialogConfirmTone.Neutral,
                enabled = save.enabled
            )
        }
    )
}
