package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderDatePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.formatLocalizedDate
import com.rafaelpaula.beamdocs.documents.ui.contract.toReminderIsoDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddReminderSheet(
    defaultTitle: String,
    initialDueDate: String?,
    source: DocumentReminderSource,
    onDismiss: () -> Unit,
    onSave: (String, String, DocumentReminderOption, DocumentReminderSource) -> Unit
) {
    var title by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    val zone = remember { ZoneId.systemDefault() }
    val now = remember { Instant.now() }
    val today = remember { LocalDate.now(zone) }
    var dueDate by remember(initialDueDate) {
        mutableStateOf(reminderInitialDueDate(initialDueDate, today))
    }
    var reminderOption by remember {
        mutableStateOf(
            ReminderSchedulePolicy.resolveSelection(
                current = null,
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
    var hasTriedSave by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isTitleValid = title.isNotBlank()
    val formattedDueDate = remember(dueDate) { dueDate.formatLocalizedDate() }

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
            ReminderSheetHeader()
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.reminder_title_label)) },
                singleLine = false,
                maxLines = 2,
                isError = hasTriedSave && !isTitleValid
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
            ReminderSheetActions(
                onDismiss = onDismiss,
                onSave = {
                    hasTriedSave = true
                    if (isTitleValid) {
                        onSave(title.trim(), dueDate.toReminderIsoDate(), reminderOption, source)
                    }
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

@Composable
private fun ReminderSheetHeader() {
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
}

@Composable
private fun ReminderDueDateRow(
    formattedDueDate: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(R.string.reminder_due_date_label),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formattedDueDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = BeamIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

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

internal fun reminderInitialDueDate(
    initialDueDate: String?,
    today: LocalDate = LocalDate.now()
): LocalDate {
    val fallback = today.plusDays(1)
    val parsed = initialDueDate
        ?.takeIf { it.isNotBlank() }
        ?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    return parsed
        ?.takeIf { !it.isBefore(today) }
        ?: fallback
}

internal fun String.toDisplayDueDate(): String =
    try {
        LocalDate.parse(this).formatLocalizedDate()
    } catch (_: DateTimeParseException) {
        this
    }
