package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius

/**
 * Leaving would lose unsaved work: save it, discard it or keep editing.
 *
 * Keep editing is the dismiss, so Back and a tap outside choose it too and nothing is lost by
 * accident. Discard is the tonal danger pill at the start of the row and Save the filled confirm
 * at its end, with the outlined Keep editing between them; a row too narrow for all three wraps in
 * that order. The frame is [BeamDialogFrame]'s.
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
            DiscardButton(discard)
            BeamNeutralOutlinedButton(label = keepEditingLabel, onClick = onKeepEditing)
            BeamNeutralConfirmButton(action = save)
        }
    )
}

/** Tonal, not filled: the question's one destructive answer, beside a Save that is the way on. */
@Composable
private fun DiscardButton(action: BeamDialogAction) {
    val palette = BeamColors.current
    TextButton(
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = Modifier.heightIn(min = BeamDialogTokens.confirmMinHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.textButtonColors(
            contentColor = palette.danger,
            containerColor = palette.dangerCont,
            disabledContentColor = palette.disabledContent
        ),
        contentPadding = PaddingValues(
            horizontal = BeamDialogTokens.cancelPadding,
            vertical = BeamDialogTokens.destructiveButtonPaddingVertical
        )
    ) {
        NeutralButtonLabel(action.label)
    }
}
