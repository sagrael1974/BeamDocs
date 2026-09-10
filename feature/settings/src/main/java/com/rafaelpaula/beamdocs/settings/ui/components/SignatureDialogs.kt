package com.rafaelpaula.beamdocs.settings.ui.components

import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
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
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
            SignatureSourceItem(
                icon = BeamIcons.Edit,
                title = stringResource(R.string.signature_draw),
                onClick = onDraw
            )
            SignatureSourceItem(
                icon = BeamIcons.Scan,
                title = stringResource(R.string.scan_signature),
                onClick = onScan
            )
            SignatureSourceItem(
                icon = BeamIcons.Import,
                title = stringResource(R.string.pick_signature),
                onClick = onPick
            )
            Spacer(Modifier.height(BeamUi.space16))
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

@Composable
private fun SignatureSourceItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = palette.actionDefaultContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg),
                tint = palette.primaryPressed
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
