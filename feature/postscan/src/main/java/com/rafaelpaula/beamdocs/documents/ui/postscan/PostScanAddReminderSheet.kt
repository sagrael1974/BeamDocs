package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderScheduleSummary
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetPickers
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetState
import com.rafaelpaula.beamdocs.documents.ui.contract.formatLocalizedDate
import com.rafaelpaula.beamdocs.documents.ui.contract.formatLocalizedTime
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberReminderSheetState
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * The review's reminder sheet. A document owns exactly one reminder, so reopening this sheet edits
 * [existingReminder] instead of adding a second one.
 *
 * Removal here is a plain text action, without the confirmation Detail shows: the document is still
 * under review and its reminder is pending, so nothing saved is lost by clearing the field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddReminderSheet(
    defaultTitle: String,
    initialDueDate: String?,
    source: DocumentReminderSource,
    existingReminder: DocumentDetailReminderUiModel?,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onSave: (PostScanReminderDraft) -> Unit
) {
    var title by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    val prefillDueDate = existingReminder?.dueDateIso ?: initialDueDate
    val state = rememberReminderSheetState(
        initialReminderTimeIso = existingReminder?.reminderTimeIso,
        initialOption = existingReminder?.reminderOption
    ) { today -> reminderInitialDueDate(prefillDueDate, today) }
    var hasTriedSave by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isTitleValid = title.isNotBlank()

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
                .heightIn(max = BeamUi.sheetMaxHeight)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                ReminderSheetHeader(existingReminder != null)
                if (existingReminder != null) {
                    state.dueDate?.let { dueDate ->
                        ReminderScheduleSummary(
                            dueDate = dueDate,
                            reminderTime = state.reminderTime,
                            reminderOption = state.reminderOption
                        )
                    }
                    Text(
                        text = stringResource(R.string.reminder_schedule_edit),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reminder_title_label)) },
                    singleLine = false,
                    maxLines = 2,
                    isError = hasTriedSave && !isTitleValid
                )
                ReminderScheduleRows(state = state)
                ReminderOffsetOptions(
                    options = state.options,
                    selected = state.reminderOption,
                    hasDueDate = state.hasDueDate,
                    onSelect = state::onOptionSelected
                )
                ReminderDeleteAction(
                    reminderId = existingReminder?.reminderId,
                    onDelete = onDelete
                )
            }
            ReminderSheetActions(
                onDismiss = onDismiss,
                onSave = {
                    hasTriedSave = true
                    // The refresh must not run before the title check, or a blocked save would
                    // silently drop an option the user can still see offered.
                    if (isTitleValid && state.confirmSelection()) {
                        state.dueDateIso?.let { dueDate ->
                            onSave(
                                PostScanReminderDraft(
                                    existingReminderId = existingReminder?.reminderId,
                                    title = title.trim(),
                                    dueDate = dueDate,
                                    reminderTime = state.reminderTimeIso,
                                    reminderOption = state.reminderOption,
                                    source = existingReminder?.source ?: source
                                )
                            )
                        }
                    }
                },
                enabled = isTitleValid && state.hasDueDate,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = BeamUi.compactPadding,
                        vertical = BeamUi.space8
                    )
                    .padding(bottom = BeamUi.bottomSheetBottomPadding)
            )
        }
    }

    ReminderSheetPickers(state = state)
}

/** The due date and the notification time, each opening its own picker. */
@Composable
private fun ReminderScheduleRows(state: ReminderSheetState) {
    val formattedDueDate = state.dueDate
        ?.let { dueDate -> remember(dueDate) { dueDate.formatLocalizedDate() } }
        ?: stringResource(R.string.reminder_date_unset)
    val formattedTime = remember(state.reminderTime) { state.reminderTime.formatLocalizedTime() }
    ReminderValueRow(
        label = stringResource(R.string.reminder_due_date_label),
        value = formattedDueDate,
        onClick = { state.showDatePicker = true }
    )
    ReminderValueRow(
        label = stringResource(R.string.reminder_time_label),
        value = formattedTime,
        onClick = { state.showTimePicker = true }
    )
}

/** Only an existing reminder can be removed, so the row is absent while one is being created. */
@Composable
private fun ReminderDeleteAction(
    reminderId: String?,
    onDelete: (String) -> Unit
) {
    if (reminderId == null) return
    TextButton(
        onClick = { onDelete(reminderId) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.reminder_delete),
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun ReminderSheetHeader(isEditing: Boolean) {
    Text(
        text = stringResource(
            if (isEditing) R.string.reminder_edit_title else R.string.reminder_sheet_title
        ),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    if (!isEditing) {
        Text(
            text = stringResource(R.string.reminder_sheet_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A tappable value row; tapping anywhere on it opens the matching picker. */
@Composable
private fun ReminderValueRow(
    label: String,
    value: String,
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
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = value,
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
    hasDueDate: Boolean,
    onSelect: (DocumentReminderOption) -> Unit
) {
    Text(
        text = stringResource(R.string.reminder_offset_title),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold
    )
    if (!hasDueDate) {
        Text(
            text = stringResource(R.string.reminder_options_require_date),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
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
    onSave: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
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
            enabled = enabled,
            modifier = Modifier.weight(1f)
        ) {
            Text(stringResource(R.string.reminder_save))
        }
    }
}

/** What the review's reminder sheet hands back: an edit when [existingReminderId] is set. */
data class PostScanReminderDraft(
    val existingReminderId: String?,
    val title: String,
    val dueDate: String,
    /** Local `HH:mm`, or null for the default 09:00. */
    val reminderTime: String?,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource
)

internal fun reminderInitialDueDate(
    initialDueDate: String?,
    today: LocalDate = LocalDate.now()
): LocalDate? {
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
}

internal fun String.toDisplayDueDate(): String =
    try {
        LocalDate.parse(this).formatLocalizedDate()
    } catch (_: DateTimeParseException) {
        this
    }
