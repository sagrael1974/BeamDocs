package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT

@Composable
internal fun DiscardScanDialog(
    sourceType: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isImport = sourceType == SOURCE_TYPE_IMPORT
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isImport) R.string.post_scan_discard_import_title else R.string.post_scan_discard_title
                )
            )
        },
        text = {
            Text(
                stringResource(
                    if (isImport) R.string.post_scan_discard_import_body else R.string.post_scan_discard_body
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(
                        if (isImport) R.string.post_scan_discard_import_confirm else R.string.post_scan_discard_confirm
                    ),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
