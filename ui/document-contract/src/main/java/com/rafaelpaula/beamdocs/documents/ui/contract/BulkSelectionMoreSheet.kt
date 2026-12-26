package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.components.BeamActionSheetItem
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Whether the selection bar's More sheet is open.
 *
 * Local UI state only: the route still owns the selection and every operation. The bar is
 * composed even outside selection mode, so its owner recreates this state whenever selection
 * ends; a new selection therefore always starts with the sheet closed.
 */
@Stable
internal class BulkSelectionMoreSheetState {
    var isOpen by mutableStateOf(false)
        private set

    fun open() {
        isOpen = true
    }

    /** Back, the dismiss gesture or a tap outside close the sheet and nothing else. */
    fun dismiss() {
        isOpen = false
    }

    /**
     * Closes the sheet, then runs [action]. A second tap while the sheet is leaving is ignored,
     * so the action runs exactly once per opening.
     */
    fun choose(action: () -> Unit) {
        if (!isOpen) return
        isOpen = false
        action()
    }
}

/** The actions of the selection bar that do not earn a place on the bar itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BulkSelectionMoreSheet(
    state: BulkSelectionMoreSheetState,
    onDeleteClick: () -> Unit
) {
    if (!state.isOpen) return
    BeamBottomSheet(onDismissRequest = state::dismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.bulk_selection_caption),
                style = MaterialTheme.typography.titleMedium,
                color = BeamColors.current.text,
                modifier = Modifier
                    .padding(horizontal = BeamSheetTokens.contentInset)
                    .padding(bottom = BeamUi.space12)
            )
            BeamActionSheetItem(
                icon = BeamIcons.Delete,
                label = stringResource(R.string.bulk_action_delete),
                onClick = { state.choose(onDeleteClick) },
                isDestructive = true
            )
        }
    }
}
