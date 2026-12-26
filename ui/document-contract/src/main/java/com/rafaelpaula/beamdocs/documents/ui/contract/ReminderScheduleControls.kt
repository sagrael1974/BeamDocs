package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSheetIconTile
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The two tiles that set a reminder's date and time (board B-Przypomnienie); each opens its picker. */
@Composable
fun ReminderScheduleControls(
    state: ReminderSheetState,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val formattedDueDate = state.dueDate
        ?.let { dueDate -> remember(dueDate) { dueDate.formatLocalizedDate() } }
        ?: stringResource(R.string.reminder_date_unset)
    val formattedTime = remember(state.reminderTime) { state.reminderTime.formatLocalizedTime() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamSheetTokens.reminderTileGap)
    ) {
        ReminderScheduleTile(
            label = stringResource(R.string.reminder_due_date_label),
            value = formattedDueDate,
            onClick = { state.showDatePicker = true }
        ) {
            BeamSheetIconTile(BeamIcons.DueDate, container = palette.warningCont, content = palette.onWarningCont)
        }
        ReminderScheduleTile(
            label = stringResource(R.string.reminder_time_label),
            value = formattedTime,
            onClick = { state.showTimePicker = true }
        ) {
            BeamSheetIconTile(BeamIcons.NotificationTime, container = palette.primaryCont, content = palette.onPrimaryCont)
        }
    }
}

@Composable
private fun ReminderScheduleTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(BeamSheetTokens.reminderTileRadius),
        color = BeamColors.current.bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamSheetTokens.reminderTileMinHeight)
                .padding(horizontal = BeamSheetTokens.reminderTilePadding, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamSheetTokens.reminderTilePadding)
        ) {
            icon()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = BeamColors.current.textSub
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = BeamColors.current.text
                )
            }
        }
    }
}
