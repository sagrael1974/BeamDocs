package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderOptionAvailability
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderScheduleSummary
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetPickers
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetState
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberReminderSheetState
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderScheduleControls
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddOrEditReminderSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit,
    onDelete: (DocumentDetailReminderUiModel) -> Unit,
    onSave: (DetailReminderDraft) -> Unit
) {
    val existingReminder = document.reminder
    val state = rememberReminderSheetState(
        initialReminderTimeIso = existingReminder?.reminderTimeIso,
        initialOption = existingReminder?.reminderOption
    ) { today -> reminderInitialDueDate(existingReminder?.dueDateIso, today) }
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
                .heightIn(max = BeamUi.sheetMaxHeight)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Text(
                    text = stringResource(
                        if (existingReminder == null) R.string.reminder_sheet_title
                        else R.string.reminder_edit_title
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (existingReminder == null) {
                    Text(
                        text = stringResource(R.string.reminder_sheet_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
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
                ReminderScheduleControls(state = state)
                ReminderOffsetOptions(
                    options = state.options,
                    selected = state.reminderOption,
                    hasDueDate = state.hasDueDate,
                    onSelect = state::onOptionSelected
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
            }
            ReminderSheetActions(
                onDismiss = onDismiss,
                onSave = {
                    // A sheet left open can outlive the moment it was offering; the refresh either
                    // confirms the choice or shows it as passed instead of saving a dead promise.
                    if (state.confirmSelection()) {
                        state.dueDateIso?.let { dueDate ->
                            onSave(
                                DetailReminderDraft(
                                    existingReminderId = existingReminder?.reminderId,
                                    dueDate = dueDate,
                                    reminderTime = state.reminderTimeIso,
                                    reminderOption = state.reminderOption,
                                    source = existingReminder?.source ?: DocumentReminderSource.MANUAL
                                )
                            )
                        }
                    }
                },
                enabled = state.hasDueDate,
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

/** What the detail sheet hands back; an edit carries [existingReminderId]. */
internal data class DetailReminderDraft(
    val existingReminderId: String?,
    val dueDate: String,
    val reminderTime: String,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource
)

/**
 * The offset options. An option whose moment has already passed stays visible
 * but disabled, so the sheet explains the gap instead of hiding it.
 */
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
            color = BeamColors.current.textSub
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

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate? =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
