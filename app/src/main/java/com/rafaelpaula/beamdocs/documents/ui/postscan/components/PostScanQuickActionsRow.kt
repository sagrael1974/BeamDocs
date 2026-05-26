package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun PostScanQuickActionsRow(
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDiscard: () -> Unit
) {
    val palette = postScanPalette()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        PostScanActionPill(
                label = stringResource(R.string.post_scan_action_preview),
                icon = Icons.Default.Visibility,
                onClick = onPreview,
            palette = palette,
            modifier = Modifier.weight(1f)
        )
        PostScanActionPill(
                label = stringResource(R.string.post_scan_action_share),
                icon = Icons.Default.Share,
            onClick = onShare,
            palette = palette,
            modifier = Modifier.weight(1f)
        )
        PostScanActionPill(
                label = stringResource(R.string.post_scan_action_print),
                icon = Icons.Default.Print,
            onClick = onPrint,
            palette = palette,
            modifier = Modifier.weight(1f)
        )
        PostScanActionPill(
                label = stringResource(R.string.post_scan_action_discard),
                icon = Icons.Default.DeleteOutline,
                onClick = onDiscard,
            destructive = true,
            palette = palette,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PostScanActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    palette: PostScanPalette,
    destructive: Boolean = false
) {
    val contentColor = if (destructive) {
        palette.danger
    } else {
        palette.primary
    }
    val containerColor = if (destructive) {
        palette.dangerCont
    } else {
        palette.surfaceVar
    }
    Column(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(horizontal = BeamUi.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(BeamRadius.md),
            color = containerColor,
            modifier = Modifier.size(BeamUi.actionIconContainer)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(BeamUi.iconLg)
                )
            }
        }
        Text(
            text = label,
            style = BeamType.actionLabel,
            color = if (destructive) contentColor else palette.textSub,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
