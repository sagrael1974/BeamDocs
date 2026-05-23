package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun DocumentActionsSection(
    onOpenPdf: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        DetailQuickActionButton(
            label = stringResource(R.string.open_pdf),
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            onClick = onOpenPdf,
            modifier = Modifier.weight(1f)
        )
        DetailQuickActionButton(
            label = stringResource(R.string.share),
            icon = Icons.Default.Share,
            onClick = onShare,
            modifier = Modifier.weight(1f)
        )
        DetailQuickActionButton(
            label = stringResource(R.string.rename),
            icon = Icons.Default.Edit,
            onClick = onRename,
            modifier = Modifier.weight(1f)
        )
        DetailQuickActionButton(
            label = stringResource(R.string.move_to_folder),
            icon = Icons.AutoMirrored.Filled.DriveFileMove,
            onClick = onMove,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DetailQuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
