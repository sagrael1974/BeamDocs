package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT

@Composable
internal fun DiscardScanDialog(
    sourceType: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isImport = sourceType == SOURCE_TYPE_IMPORT
    BeamDestructiveConfirmDialog(
        title = stringResource(
            if (isImport) R.string.post_scan_discard_import_title else R.string.post_scan_discard_title
        ),
        message = stringResource(
            if (isImport) R.string.post_scan_discard_import_body else R.string.post_scan_discard_body
        ),
        confirmLabel = stringResource(
            if (isImport) R.string.post_scan_discard_import_confirm else R.string.post_scan_discard_confirm
        ),
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
