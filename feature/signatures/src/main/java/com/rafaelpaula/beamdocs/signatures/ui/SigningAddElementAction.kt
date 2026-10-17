package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDropdownMenu
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits

/**
 * The one Add action of the placement phase: a quiet text button, so Save stays the
 * single primary action, opening a small menu - Text, Date, Check mark. Text and Date
 * open the text dialog; the check mark is placed at once. At the [StampLimits] it is
 * disabled and a line under it says why.
 */
@Composable
internal fun SigningAddElementAction(
    canAdd: Boolean,
    enabled: Boolean,
    onOpenTextDialog: (StampTextRequest) -> Unit,
    onAddCheckMark: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.stamp_add_description)
    Column(modifier = modifier) {
        Box {
            TextButton(
                onClick = { expanded = true },
                enabled = enabled && canAdd,
                modifier = Modifier
                    .heightIn(min = BeamUi.minTouchTarget)
                    .semantics { contentDescription = description }
            ) {
                Icon(BeamIcons.Add, contentDescription = null, modifier = Modifier.size(BeamUi.iconSm))
                Spacer(Modifier.width(BeamUi.space8))
                Text(stringResource(R.string.stamp_add))
            }
            BeamDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                BeamMenuRow(
                    icon = BeamIcons.Edit,
                    label = stringResource(R.string.stamp_menu_text),
                    onClick = {
                        expanded = false
                        onOpenTextDialog(StampTextRequest.AddText)
                    }
                )
                BeamMenuRow(
                    icon = BeamIcons.DueDate,
                    label = stringResource(R.string.stamp_menu_date),
                    onClick = {
                        expanded = false
                        onOpenTextDialog(StampTextRequest.AddDate)
                    }
                )
                BeamMenuRow(
                    icon = BeamIcons.Check,
                    label = stringResource(R.string.stamp_menu_check),
                    onClick = {
                        expanded = false
                        onAddCheckMark()
                    }
                )
            }
        }
        if (!canAdd) {
            Text(
                text = stringResource(
                    R.string.stamp_limit_reached,
                    StampLimits.MAX_ADDED_PER_PAGE,
                    StampLimits.MAX_ADDED_PER_DOCUMENT
                ),
                style = MaterialTheme.typography.bodySmall,
                color = BeamColors.current.textSub
            )
        }
    }
}
