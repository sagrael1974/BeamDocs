package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A dialog's confirm button: its label, what it does and whether it can be pressed now. */
data class BeamDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true
)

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
                    enabled = action.enabled
                )
            }
        },
        content = content
    )
}
