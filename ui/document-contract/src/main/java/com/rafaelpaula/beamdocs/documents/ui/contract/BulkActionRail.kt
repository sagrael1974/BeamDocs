package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The selection actions down a navigation rail, where the tabs were: the same actions as
 * [BulkActionBar], in the same order, each with its icon above its label, and `Usuń` in the same
 * More sheet. Labels wrap within the rail rather than shrink or ellipsize.
 */
@Composable
fun BulkActionRail(
    onMoveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Keyed on enabled for the same reason as the bar: leaving selection drops an open sheet.
    val moreSheet = remember(enabled) { BulkSelectionMoreSheetState() }
    val actions = bulkActions(
        onMoveClick = onMoveClick,
        onShareClick = onShareClick,
        onMoreClick = moreSheet::open
    )
    if (enabled) {
        BulkSelectionMoreSheet(state = moreSheet, onDeleteClick = onDeleteClick)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        actions.forEach { action ->
            BulkActionStacked(action = action, enabled = enabled, modifier = Modifier.fillMaxWidth())
        }
    }
}
