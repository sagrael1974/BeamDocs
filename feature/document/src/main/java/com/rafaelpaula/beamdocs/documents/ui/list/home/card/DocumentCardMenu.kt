package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuDivider
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.signingEntryThumbnailUri
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * A card always owns one 48 dp menu slot. Selection only changes its
 * visibility and accessibility, never the title's available width.
 */
@Composable
internal fun DocumentTrailingSlot(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    selectionActive: Boolean,
    presentation: DocumentCardPresentation,
    onAction: (DocumentsAction) -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val actionVisible = !selectionActive
    Box(
        modifier = modifier.size(BeamUi.minTouchTarget),
        contentAlignment = Alignment.Center
    ) {
        HomeDocumentMenu(
            document = document,
            reminder = reminder,
            presentation = presentation,
            onAction = onAction,
            onExpandedChange = onMenuExpandedChange,
            enabled = actionVisible,
            modifier = Modifier
                .alpha(if (actionVisible) 1f else 0f)
                .semantics {
                    if (!actionVisible) hideFromAccessibility()
                }
        )
    }
}

@Composable
internal fun HomeDocumentMenu(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    presentation: DocumentCardPresentation = DocumentCardPresentation.Standard,
    onAction: (DocumentsAction) -> Unit,
    onExpandedChange: (Boolean) -> Unit = {},
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) showMenu = false
    }
    LaunchedEffect(showMenu) {
        onExpandedChange(showMenu)
    }
    DisposableEffect(Unit) {
        onDispose {
            onExpandedChange(false)
        }
    }
    val menuDescription = stringResource(R.string.cd_document_options)
    Box(modifier = modifier.size(BeamUi.minTouchTarget)) {
        Box(
            modifier = Modifier
                .size(BeamUi.minTouchTarget)
                .semantics {
                    contentDescription = menuDescription
                }
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = { showMenu = true }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.MoreVertical,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.documentTrailingActionIconSize)
            )
        }
        BeamDropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = DpOffset(x = 0.dp, y = BeamUi.space24)
        ) {
            DocumentCardMenuItems(
                document = document,
                reminder = reminder,
                scope = presentation.menuScope,
                onAction = { action ->
                    showMenu = false
                    onAction(action)
                }
            )
        }
    }
}

@Composable
private fun DocumentCardMenuItems(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    scope: DocumentCardMenuScope,
    onAction: (DocumentsAction) -> Unit
) {
    if (scope == DocumentCardMenuScope.Full && !document.isSignedCopy) {
        BeamMenuRow(
            icon = BeamIcons.Signature,
            label = stringResource(R.string.action_sign_now),
            onClick = {
                onAction(
                    DocumentsAction.SignNow(
                        id = document.id,
                        thumbnailUri = signingEntryThumbnailUri(document.thumbnailUri, document.pageCount)
                    )
                )
            }
        )
    }
    BeamMenuRow(
        icon = BeamIcons.Reminder,
        label = stringResource(
            if (reminder == null) R.string.reminder_sheet_title else R.string.reminder_edit_title
        ),
        onClick = { onAction(DocumentsAction.AddReminderClick(document.id, document.thumbnailUri)) }
    )
    if (reminder != null) {
        BeamMenuRow(
            icon = BeamIcons.Close,
            label = stringResource(R.string.reminder_delete),
            onClick = { onAction(DocumentsAction.DeleteReminderClick(reminder)) }
        )
    }
    if (scope != DocumentCardMenuScope.Full) return
    BeamMenuRow(
        icon = BeamIcons.Folder,
        label = stringResource(R.string.detail_action_move_short),
        onClick = { onAction(DocumentsAction.SingleMoveOpened(document.id)) }
    )
    BeamMenuRow(
        icon = BeamIcons.Favorite,
        label = stringResource(
            if (document.isFavorite) {
                R.string.action_remove_from_favorites
            } else {
                R.string.action_add_to_favorites
            }
        ),
        onClick = {
            onAction(DocumentsAction.ToggleFavorite(document.id, !document.isFavorite))
        }
    )
    BeamMenuRow(
        icon = BeamIcons.Share,
        label = stringResource(R.string.action_share),
        onClick = { onAction(DocumentsAction.ShareClick(document)) }
    )
    BeamMenuDivider()
    BeamMenuRow(
        icon = BeamIcons.Delete,
        label = stringResource(R.string.action_delete),
        onClick = { onAction(DocumentsAction.DeleteClick(document.id)) },
        isDestructive = true
    )
}
