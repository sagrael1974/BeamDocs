package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions

@Composable
internal fun DocumentActionsSection(
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit
) {
    BeamQuickActions(
        actions = listOf(
            BeamQuickAction(
                label = stringResource(R.string.share),
                icon = BeamIcons.Share,
                onClick = onShare
            ),
            BeamQuickAction(
                label = stringResource(R.string.rename),
                icon = BeamIcons.Edit,
                onClick = onRename
            ),
            BeamQuickAction(
                label = stringResource(R.string.move_to_folder),
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                onClick = onMove
            )
        )
    )
}
