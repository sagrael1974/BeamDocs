package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

@Composable
internal fun PostScanOverflowMenu(
    onAddReminder: () -> Unit,
    onPrint: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    IconButton(onClick = { expanded = true }) {
        Icon(
            imageVector = BeamIcons.MoreVertical,
            contentDescription = stringResource(R.string.post_scan_more_actions)
        )
    }
    BeamDropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        PostScanActionsMenuItems(
            onAddReminder = {
                expanded = false
                onAddReminder()
            },
            onPrint = {
                expanded = false
                onPrint()
            },
            onDocumentInfo = {
                expanded = false
                onDocumentInfo()
            },
            onDiscard = {
                expanded = false
                onDiscard()
            }
        )
    }
}

@Composable
private fun PostScanActionsMenuItems(
    onAddReminder: () -> Unit,
    onPrint: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    BeamMenuRow(
        icon = BeamIcons.Reminder,
        label = stringResource(R.string.post_scan_action_add_reminder),
        onClick = onAddReminder
    )
    BeamMenuRow(
        icon = BeamIcons.Print,
        label = stringResource(R.string.post_scan_action_print),
        onClick = onPrint
    )
    BeamMenuDivider()
    BeamMenuRow(
        icon = BeamIcons.Delete,
        label = stringResource(R.string.post_scan_action_discard),
        onClick = onDiscard,
        isDestructive = true
    )
    BeamMenuDivider()
    BeamMenuRow(
        icon = BeamIcons.Info,
        label = stringResource(R.string.post_scan_action_document_info),
        onClick = onDocumentInfo
    )
}
