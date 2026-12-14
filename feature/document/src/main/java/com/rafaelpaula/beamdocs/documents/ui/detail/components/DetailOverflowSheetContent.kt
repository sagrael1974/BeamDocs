package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel

@Composable
internal fun DetailOverflowSheetContent(
    document: DocumentDetailUiModel,
    actions: DetailOverflowActions
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16)
            .padding(bottom = BeamUi.space20)
    ) {
        DetailOverflowAction(
            icon = BeamIcons.Edit,
            label = stringResource(R.string.rename),
            onClick = actions.onRename
        )
        DetailOverflowAction(
            icon = BeamIcons.Folder,
            label = stringResource(R.string.move_to_folder),
            onClick = actions.onMoveToFolder
        )
        DetailOverflowAction(
            icon = BeamIcons.Info,
            label = stringResource(R.string.post_scan_action_document_info),
            onClick = actions.onDocumentInfo
        )
        DetailOverflowAction(
            icon = BeamIcons.Document,
            label = stringResource(R.string.document_type_picker_action),
            onClick = actions.onChangeDocumentType
        )
        if (document.hasCorrectionMemoryForIssuer) {
            DetailOverflowAction(
                icon = BeamIcons.Restore,
                label = stringResource(R.string.correction_memory_forget_issuer_action),
                onClick = actions.onForgetCorrectionMemory
            )
        }
        if (document.hasOriginal) {
            DetailOverflowAction(
                icon = BeamIcons.PdfDocument,
                label = stringResource(R.string.detail_action_show_original),
                onClick = actions.onShowOriginal
            )
        }
        DetailOverflowAction(
            icon = BeamIcons.External,
            label = stringResource(R.string.detail_action_open_externally),
            onClick = actions.onOpenExternally
        )
        DetailOverflowAction(
            icon = BeamIcons.Print,
            label = stringResource(R.string.post_scan_action_print),
            onClick = actions.onPrint
        )
        DetailOverflowAction(
            icon = if (document.isFavorite) BeamIcons.Favorite else BeamIcons.Favorite,
            label = stringResource(
                if (document.isFavorite) {
                    R.string.action_remove_from_favorites
                } else {
                    R.string.action_add_to_favorites
                }
            ),
            onClick = actions.onToggleFavorite
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = BeamUi.space8),
            color = BeamColors.current.borderSoft
        )
        DetailOverflowAction(
            icon = BeamIcons.Delete,
            label = stringResource(R.string.delete),
            onClick = actions.onDelete,
            destructive = true
        )
    }
}

@Composable
private fun DetailOverflowAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    BeamMenuRow(
        icon = icon,
        label = label,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(),
        enabled = enabled,
        isDestructive = destructive
    )
}
