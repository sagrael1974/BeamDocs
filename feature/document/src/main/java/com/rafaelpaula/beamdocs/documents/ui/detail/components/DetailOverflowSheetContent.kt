package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel

/** The divider between two groups of the Detail overflow sheet. */
internal const val DetailOverflowDividerTag = "detail_overflow_divider"

/**
 * Więcej in four groups without headers (`podglad-b-more`, D6): organise (rename, folder), output
 * (print, open externally, original), information (info, forget the issuer pattern), delete. Rows are
 * list-row height, and the sheet scrolls when a large font no longer fits it.
 */
@Composable
internal fun DetailOverflowSheetContent(
    document: DocumentDetailUiModel,
    actions: DetailOverflowActions
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeamUi.space16)
            .padding(bottom = BeamUi.space20)
    ) {
        DetailOverflowAction(BeamIcons.Edit, stringResource(R.string.rename), actions.onRename)
        DetailOverflowAction(BeamIcons.Folder, stringResource(R.string.move_to_folder), actions.onMoveToFolder)
        DetailOverflowDivider()
        DetailOverflowAction(BeamIcons.Print, stringResource(R.string.post_scan_action_print), actions.onPrint)
        DetailOverflowAction(
            BeamIcons.External,
            stringResource(R.string.detail_action_open_externally),
            actions.onOpenExternally
        )
        if (document.hasOriginal) {
            DetailOverflowAction(
                BeamIcons.PdfDocument,
                stringResource(R.string.detail_action_show_original),
                actions.onShowOriginal
            )
        }
        DetailOverflowDivider()
        DetailOverflowAction(
            BeamIcons.Info,
            stringResource(R.string.post_scan_action_document_info),
            actions.onDocumentInfo
        )
        if (document.hasCorrectionMemoryForIssuer) {
            DetailOverflowAction(
                BeamIcons.Restore,
                stringResource(R.string.correction_memory_forget_issuer_action),
                actions.onForgetCorrectionMemory
            )
        }
        DetailOverflowDivider()
        DetailOverflowAction(
            BeamIcons.Delete,
            stringResource(R.string.delete),
            actions.onDelete,
            destructive = true
        )
    }
}

@Composable
private fun DetailOverflowDivider() {
    HorizontalDivider(
        modifier = Modifier
            .testTag(DetailOverflowDividerTag)
            .padding(vertical = BeamUi.space8),
        color = BeamColors.current.borderSoft
    )
}

@Composable
private fun DetailOverflowAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    BeamMenuRow(
        icon = icon,
        label = label,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.listRowMinHeight),
        isDestructive = destructive
    )
}
