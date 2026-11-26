package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors

@Composable
fun DeleteFolderConfirmDialog(
    folderName: String,
    documentCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BeamDestructiveConfirmDialog(
        title = stringResource(R.string.delete_folder_title),
        message = "${stringResource(R.string.delete_folder_confirm_prefix)} '$folderName' ${stringResource(R.string.delete_folder_confirm_suffix)}",
        confirmLabel = stringResource(R.string.delete_folder_action),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        supportingContent = {
            if (documentCount > 0) {
                Text(
                    text = pluralStringResource(
                        R.plurals.documents_kept_explanation_count,
                        documentCount,
                        documentCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = BeamColors.current.textSub
                )
            }
        }
    )
}

