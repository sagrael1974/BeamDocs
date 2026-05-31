package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem

@Composable
internal fun MySignatureSection(
    savedSignature: SignatureItem?,
    onAddClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    if (savedSignature == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.settings_my_signature_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAddClick,
                modifier = Modifier.height(BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamRadius.md)
            ) {
                Icon(
                    Icons.Default.Gesture,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.signatureActionIconSize)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(stringResource(R.string.settings_add_signature))
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(
                        width = BeamUi.signaturePreviewWidth,
                        height = BeamUi.signaturePreviewHeight
                    )
                    .clip(RoundedCornerShape(BeamRadius.md))
                    .clickable { onReplaceClick() },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(BeamUi.borderHairline, MaterialTheme.colorScheme.outlineVariant)
            ) {
                AsyncImage(
                    model = savedSignature.filePath,
                    contentDescription = stringResource(R.string.cd_signature_preview),
                    modifier = Modifier.padding(BeamUi.signaturePreviewPadding),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.width(BeamUi.space16))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.signatureContentSpacing)
            ) {
                Text(
                    text = stringResource(R.string.settings_signature_saved_local),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.premium_status_saved_locally),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onReplaceClick,
                    shape = RoundedCornerShape(BeamRadius.md)
                ) {
                    Text(stringResource(R.string.settings_replace_signature))
                }
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.settings_delete_signature),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
