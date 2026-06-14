package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddSourceSheet(
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    onScan: () -> Unit,
    onImportPdf: () -> Unit,
    onScanToSign: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.add_document_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (!isPro) {
                Text(
                    text = stringResource(R.string.scan_pages_remaining, remainingScanPages, scanPageLimit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ActionRow(
                icon = Icons.Default.CameraAlt,
                title = stringResource(R.string.scan_paper_document),
                subtitle = stringResource(R.string.scan_paper_document_hint),
                onClick = onScan
            )
            ActionRow(
                icon = Icons.Default.Description,
                title = stringResource(R.string.import_pdf),
                subtitle = stringResource(R.string.import_pdf_hint),
                onClick = onImportPdf
            )
            ActionRow(
                icon = Icons.Default.Draw,
                title = stringResource(R.string.scan_for_signature),
                subtitle = stringResource(R.string.scan_for_signature_hint),
                onClick = onScanToSign
            )
            Spacer(Modifier.height(BeamUi.space12))
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BeamRadius.pill))
            .clickable(onClick = onClick)
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            shape = RoundedCornerShape(BeamRadius.md)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative
                modifier = Modifier.padding(BeamUi.space8).size(BeamUi.iconMd),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(BeamUi.space12))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
