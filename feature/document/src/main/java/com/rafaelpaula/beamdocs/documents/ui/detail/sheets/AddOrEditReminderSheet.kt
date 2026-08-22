package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderOptionAvailability
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderDatePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.formatLocalizedDate
import com.rafaelpaula.beamdocs.documents.ui.contract.toReminderIsoDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddOrEditReminderSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit,
    onDelete: (DocumentDetailReminderUiModel) -> Unit,
    onSave: (String?, String, DocumentReminderOption, DocumentReminderSource) -> Unit
) {
    val existingReminder = document.reminder
    val zone = remember { ZoneId.systemDefault() }
    val now = remember { Instant.now() }
    val today = remember { LocalDate.now(zone) }
    var dueDate by remember(existingReminder?.dueDateIso) {
        mutableStateOf(reminderInitialDueDate(existingReminder?.dueDateIso, today))
    }
    var reminderOption by remember(existingReminder?.reminderOption) {
        mutableStateOf(
            ReminderSchedulePolicy.resolveSelection(
                current = existingReminder?.reminderOption,
                dueDate = dueDate.toReminderIsoDate(),
                now = now,
                zone = zone
            )
        )
    }
    val reminderOptions = remember(dueDate) {
        ReminderSchedulePolicy.availability(
            dueDate = dueDate.toReminderIsoDate(),
            now = now,
            zone = zone
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val formattedDueDate = remember(dueDate) { dueDate.formatLocalizedDate() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.reminder_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.reminder_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReminderDueDateRow(
                formattedDueDate = formattedDueDate,
                onClick = { showDatePicker = true }
            )
            ReminderOffsetOptions(
                options = reminderOptions,
                selected = reminderOption,
                onSelect = { reminderOption = it }
            )
            if (existingReminder != null) {
                TextButton(
                    onClick = { onDelete(existingReminder) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.reminder_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            ReminderSheetActions(
                onDismiss = onDismiss,
                onSave = {
                    onSave(
                        existingReminder?.reminderId,
                        dueDate.toReminderIsoDate(),
                        reminderOption,
                        existingReminder?.source ?: DocumentReminderSource.MANUAL
                    )
                }
            )
        }
    }

    if (showDatePicker) {
        ReminderDatePickerDialog(
            selectedDate = dueDate,
            minDate = today,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate ->
                dueDate = selectedDate
                reminderOption = ReminderSchedulePolicy.resolveSelection(
                    current = reminderOption,
                    dueDate = selectedDate.toReminderIsoDate(),
                    now = now,
                    zone = zone
                )
                showDatePicker = false
            }
        )
    }
}

/**
 * The offset options. An option whose moment has already passed stays visible
 * but disabled, so the sheet explains the gap instead of hiding it.
 */
@Composable
private fun ReminderOffsetOptions(
    options: List<ReminderOptionAvailability>,
    selected: DocumentReminderOption,
    onSelect: (DocumentReminderOption) -> Unit
) {
    Text(
        text = stringResource(R.string.reminder_offset_title),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        options.forEach { entry ->
            ReminderOptionRow(
                option = entry.option,
                selected = selected == entry.option,
                onClick = { onSelect(entry.option) },
                enabled = entry.isAvailable
            )
        }
    }
}

/** The due-date row; tapping anywhere on it opens the date picker. */
@Composable
private fun ReminderDueDateRow(
    formattedDueDate: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.md)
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
                    text = stringResource(R.string.reminder_due_date_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BeamColors.current.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formattedDueDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = BeamColors.current.textSub
                )
            }
        }
    }
}

@Composable
private fun ReminderSheetActions(
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.cancel))
        }
        Button(
            onClick = onSave,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.reminder_save))
        }
    }
}

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
        ?: today
