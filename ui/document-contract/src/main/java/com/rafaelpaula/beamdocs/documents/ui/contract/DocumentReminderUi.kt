package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The reminder pieces Detail and Post-scan render identically: the offset
 * option row, the date picker dialog and the date formatting helpers.
 *
 * The two sheets themselves stay with their screens — Post-scan edits a title
 * and Detail deletes an existing reminder, so they are not the same component.
 */
@Composable
fun ReminderOptionRow(
    option: DocumentReminderOption,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        enabled = enabled,
        color = if (selected) BeamColors.current.selectedSurface else BeamColors.current.surface,
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                enabled = enabled
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = stringResource(option.labelRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) BeamColors.current.text else BeamColors.current.textSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!enabled) {
                    Text(
                        text = stringResource(R.string.reminder_option_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = BeamColors.current.textSub,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDatePickerDialog(
    selectedDate: LocalDate,
    minDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val minDateMillis = remember(minDate) { minDate.toUtcDatePickerMillis() }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.coerceAtLeast(minDate).toUtcDatePickerMillis(),
        selectableDates = remember(minDateMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= minDateMillis
            }
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = datePickerState.selectedDateMillis
                        ?.toLocalDateFromUtcDatePickerMillis()
                        ?: selectedDate
                    onConfirm(picked)
                }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

/**
 * The notification-time picker. The 12/24-hour presentation is left to
 * Material 3, which reads the device setting itself - the sheets are feature
 * sources and must not reach for an Android system service to ask.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimePickerDialog(
    selectedTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = selectedTime.hour,
        initialMinute = selectedTime.minute
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute)) }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        TimePicker(
            state = timePickerState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16)
        )
    }
}

fun DocumentReminderOption.labelRes(): Int = when (this) {
    DocumentReminderOption.NONE -> R.string.reminder_option_none
    DocumentReminderOption.SAME_DAY -> R.string.reminder_option_same_day
    DocumentReminderOption.ONE_DAY -> R.string.reminder_option_one_day
    DocumentReminderOption.THREE_DAYS -> R.string.reminder_option_three_days
    DocumentReminderOption.SEVEN_DAYS -> R.string.reminder_option_seven_days
}

fun LocalDate.formatLocalizedDate(): String =
    format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

fun LocalDate.toReminderIsoDate(): String =
    format(DateTimeFormatter.ISO_LOCAL_DATE)

fun LocalTime.formatLocalizedTime(): String =
    format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/** The "HH:mm" form the reminder row stores and the schedule policy parses. */
fun LocalTime.toReminderIsoTime(): String =
    format(DateTimeFormatter.ofPattern("HH:mm"))

fun LocalDate.toUtcDatePickerMillis(): Long =
    atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

fun Long.toLocalDateFromUtcDatePickerMillis(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
