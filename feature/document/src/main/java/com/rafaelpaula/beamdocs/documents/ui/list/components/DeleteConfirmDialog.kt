package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog

/** Confirms deleting [count] selected documents; the wording follows the count in every locale. */
@Composable
fun DeleteConfirmDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    BeamDestructiveConfirmDialog(
        title = pluralStringResource(R.plurals.delete_documents_confirm_title, count, count),
        message = pluralStringResource(R.plurals.delete_documents_confirm_message, count, count),
        confirmLabel = stringResource(R.string.delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

