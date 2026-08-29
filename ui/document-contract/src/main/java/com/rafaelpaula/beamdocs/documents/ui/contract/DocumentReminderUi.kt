package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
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

/** A read-only summary separates the current schedule from the controls that change it. */
@Composable
fun ReminderScheduleSummary(
    dueDate: LocalDate,
    reminderTime: LocalTime,
    reminderOption: DocumentReminderOption,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = BeamColors.current.surfaceRaised,
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            ReminderScheduleSummaryValue(
                icon = BeamIcons.DueDate,
                label = stringResource(R.string.reminder_summary_due_date_label),
                value = dueDate.formatLocalizedDate()
            )
            ReminderScheduleSummaryValue(
                icon = BeamIcons.NotificationTime,
                label = stringResource(R.string.reminder_summary_notification_label),
                value = if (reminderOption == DocumentReminderOption.NONE) {
                    stringResource(reminderOption.labelRes())
                } else {
                    stringResource(
                        R.string.reminder_summary_notification_time,
                        stringResource(reminderOption.labelRes()),
                        reminderTime.formatLocalizedTime()
                    )
                }
            )
        }
    }
}

@Composable
private fun ReminderScheduleSummaryValue(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(BeamColors.current.surfaceMuted, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BeamColors.current.primary
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.text,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDatePickerDialog(
    selectedDate: LocalDate?,
    minDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val minDateMillis = remember(minDate) { minDate.toUtcDatePickerMillis() }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate
            ?.coerceAtLeast(minDate)
            ?.toUtcDatePickerMillis(),
        initialDisplayedMonthMillis = selectedDate
            ?.coerceAtLeast(minDate)
            ?.toUtcDatePickerMillis()
            ?: minDateMillis,
        selectableDates = remember(minDateMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= minDateMillis
            }
        }
    )
    ReminderPickerDialog(
        onDismiss = onDismiss,
        onConfirm = {
            val picked = datePickerState.selectedDateMillis
                ?.toLocalDateFromUtcDatePickerMillis()
            if (picked != null) onConfirm(picked)
        },
        confirmEnabled = datePickerState.selectedDateMillis != null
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
    ReminderPickerDialog(
        onDismiss = onDismiss,
        onConfirm = { onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute)) }
    ) {
        TimePicker(
            state = timePickerState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16)
        )
    }
}

/**
 * The container both reminder pickers sit in.
 *
 * The calendar grid is seven interactive cells wide plus its horizontal
 * padding, so a date picker genuinely needs the full picker width and can
 * neither reflow nor compress - which is why Material 3 demands that width
 * outright. But a raised display density shrinks the screen below it (320 dp
 * at density 540 on a 1080 px panel), and a demanded width simply overhangs
 * the window: first the confirm button, then the last calendar column.
 *
 * So the dialog is scaled to fit instead of being cropped to fit. Shrinking
 * the density keeps every proportion intact and keeps touch targets aligned
 * with what is drawn, and at the usual density the factor is 1 and nothing
 * changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPickerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.wrapContentHeight(),
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val outerDensity = LocalDensity.current
            val fitScale = (maxWidth / BeamUi.pickerDialogMaxWidth).coerceAtMost(1f)
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = outerDensity.density * fitScale,
                    fontScale = outerDensity.fontScale
                )
            ) {
                ReminderPickerSurface(
                    onDismiss = onDismiss,
                    onConfirm = onConfirm,
                    confirmEnabled = confirmEnabled,
                    content = content
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderPickerSurface(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean,
    content: @Composable () -> Unit
) {
    val colors = DatePickerDefaults.colors()
    Surface(
        modifier = Modifier
            .width(BeamUi.pickerDialogMaxWidth)
            .heightIn(max = BeamUi.pickerDialogMaxHeight),
        shape = DatePickerDefaults.shape,
        color = colors.containerColor,
        tonalElevation = DatePickerDefaults.TonalElevation
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween) {
            // Fill is false so the dialog may collapse around a shorter picker
            // instead of always claiming the full maximum height.
            Box(modifier = Modifier.weight(1f, fill = false)) { content() }
            FlowRow(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = BeamUi.space6, bottom = BeamUi.space8),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                    Text(stringResource(R.string.confirm))
                }
            }
        }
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
