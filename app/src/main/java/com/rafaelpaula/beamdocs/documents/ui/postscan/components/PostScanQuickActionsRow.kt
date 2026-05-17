package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun PostScanQuickActionsRow(
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDiscard: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        QuickActionButton(
            label = stringResource(R.string.post_scan_action_preview),
            icon = Icons.Default.Visibility,
            onClick = onPreview,
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            label = stringResource(R.string.post_scan_action_share),
            icon = Icons.Default.Share,
            onClick = onShare,
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            label = stringResource(R.string.post_scan_action_print),
            icon = Icons.Default.Print,
            onClick = onPrint,
            modifier = Modifier.weight(1f)
        )
        QuickActionButton(
            label = stringResource(R.string.post_scan_action_discard),
            icon = Icons.Default.DeleteOutline,
            onClick = onDiscard,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionButton(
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
