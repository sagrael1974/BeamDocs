package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActionStyle
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions

@Composable
internal fun PostScanQuickActionsRow(
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onDiscard: () -> Unit
) {
    BeamQuickActions(
        actions = listOf(
            BeamQuickAction(
                label = stringResource(R.string.post_scan_action_preview),
                icon = Icons.Default.Visibility,
                onClick = onPreview
            ),
            BeamQuickAction(
                label = stringResource(R.string.post_scan_action_share),
                icon = Icons.Default.Share,
                onClick = onShare
            ),
            BeamQuickAction(
                label = stringResource(R.string.post_scan_action_print),
                icon = Icons.Default.Print,
                onClick = onPrint
            ),
            BeamQuickAction(
                label = stringResource(R.string.post_scan_action_discard),
                icon = Icons.Default.DeleteOutline,
                onClick = onDiscard,
                style = BeamQuickActionStyle.Destructive
            )
        )
    )
}
