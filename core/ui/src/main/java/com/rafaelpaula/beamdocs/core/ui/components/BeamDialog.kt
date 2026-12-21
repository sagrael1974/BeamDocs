package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A dialog's confirm button: its label, what it does and whether it can be pressed now.
 *
 * [busy] is opt-in and is not [enabled] = false: the work the button started is running, so it
 * cannot be pressed, keeps its label colour and shows a spinner before the label.
 */
data class BeamDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val busy: Boolean = false
)

/** Test tag of the spinner a busy confirm button shows. */
const val BEAM_DIALOG_CONFIRM_SPINNER_TAG = "beam_dialog_confirm_spinner"

/**
 * A non-destructive decision or short input: consent, a name, a password, a
 * choice from a list.
 *
 * The frame, the Cancel button and the confirm styling belong to
 * [BeamDialogFrame]. An irreversible action uses [BeamDestructiveConfirmDialog]
 * instead. Cancel always calls [onDismissRequest], so a dialog that must stay
 * open while it works passes `dismissEnabled = false` and guards the lambda.
 */
@Composable
fun BeamDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    confirm: BeamDialogAction? = null,
    dismissEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    BeamDialogFrame(
        title = title,
        message = message,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        buttons = {
            BeamDialogDismissButton(onClick = onDismissRequest, enabled = dismissEnabled)
            confirm?.let { action ->
                BeamDialogConfirmButton(
                    label = action.label,
                    onClick = action.onClick,
                    tone = BeamDialogConfirmTone.Neutral,
                    enabled = action.enabled,
                    busy = action.busy
                )
            }
        },
        content = content
    )
}
