package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListActions

/**
 * The document list overflow entries. Stated once so the list top bar, the header toolbar and the
 * folder interior's bar (S3-B3c) cannot drift apart: all offer import and sort, in this order, and
 * all close the menu before acting.
 */
@Composable
internal fun DocumentsOverflowMenu(
    expanded: Boolean,
    actions: DocumentsListActions,
    onDismissRequest: () -> Unit
) {
    BeamDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) {
        BeamMenuRow(
            icon = BeamIcons.PdfDocument,
            label = stringResource(R.string.import_pdf),
            enabled = actions.importAction.enabled,
            onClick = {
                onDismissRequest()
                actions.importAction.onClick()
            }
        )
        BeamMenuRow(
            icon = BeamIcons.Filter,
            label = stringResource(R.string.sort_title),
            onClick = {
                onDismissRequest()
                actions.onSortClick()
            }
        )
    }
}
