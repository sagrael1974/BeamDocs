package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Shared confirmation dialog for irreversible local actions.
 *
 * It keeps destructive decisions visually consistent across document, folder,
 * reminder, signature and scan-discard flows while allowing a small optional
 * explanatory block. The frame is [BeamDialogFrame]'s; only the confirm tone is
 * decided here. [confirmEnabled] keeps a confirm that is already running from
 * being pressed twice.
 */
@Composable
fun BeamDestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    BeamDialogFrame(
        title = title,
        message = message,
        onDismissRequest = onDismiss,
        modifier = modifier,
        buttons = {
            BeamDialogDismissButton(onClick = onDismiss)
            BeamDialogConfirmButton(
                label = confirmLabel,
                onClick = onConfirm,
                tone = BeamDialogConfirmTone.Destructive,
                enabled = confirmEnabled
            )
        },
        content = supportingContent
    )
}
