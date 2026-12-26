package com.rafaelpaula.beamdocs.documents.ui.detail.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderOptionAvailability
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderOptionRow
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderScheduleControls
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderScheduleSummary
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetPickers
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderSheetState
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberReminderSheetState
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

    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = BeamSheetTokens.reminderMaxHeight)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                ReminderSheetHeader(isEdit = existingReminder != null, state = state)
                ReminderScheduleControls(
                    state = state,
                    modifier = Modifier.padding(horizontal = BeamSheetTokens.reminderTileInset)
                )
                ReminderOffsetOptions(
                    options = state.options,
                    selected = state.reminderOption,
                    hasDueDate = state.hasDueDate,
                    onSelect = state::onOptionSelected
                )
                if (existingReminder != null) {
                    TextButton(
                        onClick = { onDelete(existingReminder) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BeamSheetTokens.reminderTileInset, vertical = BeamUi.space4)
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
                    .padding(horizontal = BeamSheetTokens.reminderTileInset)
                    .padding(top = BeamSheetTokens.reminderButtonsPaddingTop, bottom = BeamUi.bottomSheetBottomPadding)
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

/** The title and, under it, what a new reminder is for or the schedule an existing one has now. */
@Composable
private fun ReminderSheetHeader(isEdit: Boolean, state: ReminderSheetState) {
    Text(
        text = stringResource(if (isEdit) R.string.reminder_edit_title else R.string.reminder_sheet_title),
        modifier = Modifier
            .padding(horizontal = BeamSheetTokens.contentInset)
            .padding(top = BeamSheetTokens.titlePaddingTop),
        style = MaterialTheme.typography.headlineMedium
    )
    if (!isEdit) {
        Text(
            text = stringResource(R.string.reminder_sheet_body),
            modifier = Modifier
                .padding(horizontal = BeamSheetTokens.contentInset)
                .padding(top = BeamUi.space6, bottom = BeamSheetTokens.reminderButtonsPaddingTop),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.textSub
        )
        return
    }
    state.dueDate?.let { dueDate ->
        ReminderScheduleSummary(
            dueDate = dueDate,
            reminderTime = state.reminderTime,
            reminderOption = state.reminderOption,
            modifier = Modifier
                .padding(horizontal = BeamSheetTokens.reminderTileInset)
                .padding(top = BeamSheetTokens.titlePaddingBottom)
        )
    }
    ReminderSectionLabel(R.string.reminder_schedule_edit)
}

/** The small heading above the tiles of an edit and above the options. */
@Composable
private fun ReminderSectionLabel(textRes: Int) {
    Text(
        text = stringResource(textRes),
        modifier = Modifier
            .padding(horizontal = BeamSheetTokens.contentInset)
            .padding(top = BeamUi.space16, bottom = BeamUi.space4),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = BeamColors.current.textSub
    )
}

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
    ReminderSectionLabel(R.string.reminder_offset_title)
    if (!hasDueDate) {
        Text(
            text = stringResource(R.string.reminder_options_require_date),
            modifier = Modifier.padding(horizontal = BeamSheetTokens.contentInset),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.textSub
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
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

/**
 * Cancel at its own width and Save on the rest of the row. When both labels do not fit side by side on
 * one line each, as at large text, Save takes a row of its own under Cancel.
 */
@Composable
private fun ReminderSheetActions(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamSheetTokens.reminderButtonGap),
        verticalArrangement = Arrangement.spacedBy(BeamSheetTokens.reminderButtonGap)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = BeamSheetTokens.reminderButtonMinHeight),
            shape = RoundedCornerShape(BeamRadius.pill),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
            border = BorderStroke(BeamDialogTokens.destructiveCancelBorder, BeamDialogTokens.destructiveCancelOutline),
            contentPadding = PaddingValues(
                horizontal = BeamDialogTokens.destructiveCancelPadding,
                vertical = BeamDialogTokens.destructiveButtonPaddingVertical
            )
        ) {
            Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleSmall)
        }
        Button(
            onClick = onSave,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                // The row breaks before Save already when its label would need a second line.
                .width(IntrinsicSize.Max)
                .heightIn(min = BeamSheetTokens.reminderButtonMinHeight),
            shape = RoundedCornerShape(BeamRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary,
                disabledContainerColor = palette.text.copy(alpha = BeamStateAlpha.DisabledContainer),
                disabledContentColor = palette.disabledContent
            ),
            contentPadding = PaddingValues(
                horizontal = BeamSheetTokens.reminderSavePadding,
                vertical = BeamDialogTokens.destructiveButtonPaddingVertical
            )
        ) {
            Icon(BeamIcons.Check, contentDescription = null, modifier = Modifier.size(BeamUi.iconMd))
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.reminder_save),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate? =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
