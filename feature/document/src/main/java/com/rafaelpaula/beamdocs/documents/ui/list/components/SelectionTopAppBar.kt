package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Shared selection-mode header for every document list surface.
 * Its vertical footprint matches the regular top-level header so entering
 * multi-select does not move the list or document cards.
 * Bulk actions (move / share / delete) live in the bottom
 * action bar; see [BulkActionBar].
 */
@Composable
fun SelectionTopAppBar(
    selectedCount: Int,
    onClearSelection: () -> Unit
) {
    BeamTopLevelHeader(
        modifier = Modifier.padding(horizontal = BeamUi.space16),
        titleContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClearSelection) {
                    Icon(
                        imageVector = BeamIcons.Close,
                        contentDescription = stringResource(R.string.cd_clear_selection)
                    )
                }
                Spacer(Modifier.width(BeamUi.space12))
                Text(
                    text = stringResource(R.string.selection_count, selectedCount),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        // Reserve the second line so every multi-select surface keeps its list anchor.
        subtitleContent = { Spacer(Modifier.height(BeamUi.space20)) }
    )
}
