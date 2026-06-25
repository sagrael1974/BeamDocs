package com.rafaelpaula.beamdocs.settings.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignatureSourceSelectionSheet(
    onScan: () -> Unit,
    onPick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetContentSpacing),
            verticalArrangement = Arrangement.spacedBy(BeamUi.sheetContentSpacing)
        ) {
            Text(
                text = stringResource(R.string.settings_add_signature),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            SignatureSourceItem(
                icon = Icons.Default.CameraAlt,
                title = stringResource(R.string.scan_signature),
                onClick = onScan
            )
            SignatureSourceItem(
                icon = Icons.Default.PhotoLibrary,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_delete_signature_confirm_title)) },
        text = { Text(stringResource(R.string.settings_delete_signature_confirm_body)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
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
