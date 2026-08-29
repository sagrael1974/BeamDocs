package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One grouped schedule control with separately tappable due-date and notification-time rows.
 * The shared surface keeps both reminder sheets visually and behaviorally aligned.
 */
@Composable
fun ReminderScheduleControls(
    state: ReminderSheetState,
    modifier: Modifier = Modifier
) {
    val formattedDueDate = state.dueDate
        ?.let { dueDate -> remember(dueDate) { dueDate.formatLocalizedDate() } }
        ?: stringResource(R.string.reminder_date_unset)
    val formattedTime = remember(state.reminderTime) { state.reminderTime.formatLocalizedTime() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BeamColors.current.surfaceMuted,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.md)
    ) {
        Column {
            ReminderScheduleControlRow(
                label = stringResource(R.string.reminder_due_date_label),
                value = formattedDueDate,
                onClick = { state.showDatePicker = true }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = BeamUi.space12),
                color = BeamColors.current.divider
            )
            ReminderScheduleControlRow(
                label = stringResource(R.string.reminder_time_label),
                value = formattedTime,
                onClick = { state.showTimePicker = true }
            )
        }
    }
}

@Composable
private fun ReminderScheduleControlRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = androidx.compose.ui.graphics.Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = BeamColors.current.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BeamColors.current.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = BeamColors.current.textSub
                )
            }
            Icon(
                imageVector = BeamIcons.ChevronRight,
                contentDescription = null,
                tint = BeamColors.current.iconSecondary
            )
        }
    }
}
