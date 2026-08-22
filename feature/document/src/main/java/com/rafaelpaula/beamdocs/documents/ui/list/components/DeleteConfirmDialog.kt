package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog

@Composable
fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    BeamDestructiveConfirmDialog(
        title = stringResource(R.string.delete_confirm_title),
        message = stringResource(R.string.delete_confirm_message),
        confirmLabel = stringResource(R.string.delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

