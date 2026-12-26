package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.SignatureSourceOption
import com.rafaelpaula.beamdocs.core.ui.components.SignatureSourceOptions
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignatureSourceSelectionSheet(
    isReplacing: Boolean,
    onDraw: () -> Unit,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onDismiss: () -> Unit
) {
    // Opens at its full height and scrolls when large text makes it taller than the window.
    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetContentSpacing),
            verticalArrangement = Arrangement.spacedBy(BeamUi.sheetContentSpacing)
        ) {
            Text(
                text = stringResource(
                    if (isReplacing) R.string.settings_signature_replace_title else R.string.settings_signature_add_title
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            // Where the result goes, stated before the user picks how to create it.
            Text(
                text = stringResource(
                    if (isReplacing) R.string.settings_signature_replace_body else R.string.settings_signature_add_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Same actions, labels, icons and order as the document signing sheet.
            SignatureSourceOptions(
                options = listOf(
                    SignatureSourceOption(BeamIcons.Edit, stringResource(R.string.signature_draw), onDraw),
                    SignatureSourceOption(BeamIcons.Scan, stringResource(R.string.scan_signature), onScan),
                    SignatureSourceOption(BeamIcons.Import, stringResource(R.string.pick_signature), onPick)
                )
            )
            Spacer(Modifier.height(BeamUi.space8))
        }
    }
}

@Composable
internal fun DeleteSignatureConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    BeamDestructiveConfirmDialog(
        title = stringResource(R.string.settings_delete_signature_confirm_title),
        message = stringResource(R.string.settings_delete_signature_confirm_body),
        confirmLabel = stringResource(R.string.delete),
        onConfirm = {
            onConfirm()
            onDismiss()
        },
        onDismiss = onDismiss
    )
}
