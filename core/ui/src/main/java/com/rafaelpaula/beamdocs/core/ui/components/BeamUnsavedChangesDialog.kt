package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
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
 * accident. The three answers do not fit one row on a phone, so they stand one under the other at
 * the dialog's full width (Rafael 2026-12-26): the filled Save, the outlined Keep editing and, last,
 * Discard as the tonal danger pill. The frame is [BeamDialogFrame]'s.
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
            BeamNeutralConfirmButton(action = save, modifier = Modifier.fillMaxWidth())
            BeamNeutralOutlinedButton(
                label = keepEditingLabel,
                onClick = onKeepEditing,
                modifier = Modifier.fillMaxWidth()
            )
            DiscardButton(discard, Modifier.fillMaxWidth())
        }
    )
}

/** Tonal, not filled: the question's one destructive answer, beside a Save that is the way on. */
@Composable
private fun DiscardButton(action: BeamDialogAction, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    TextButton(
        onClick = action.onClick,
        enabled = action.enabled,
        modifier = modifier.heightIn(min = BeamDialogTokens.confirmMinHeight),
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
