package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import javax.inject.Inject

/**
 * The reminder actions of the detail screen, mapped onto screen events.
 *
 * Scheduling and notification semantics stay in [DocumentReminderCommands]. The one thing decided
 * here is that the confirmation carries
 * [DocumentDetailAction.AddDocumentReminder.notification] as the shell resolved it at save time: a
 * reminder that cannot notify is still saved, but says which switch is off.
 *
 * **Dispatcher.** The commands own their IO; these must be called from a coroutine.
 */
class DocumentDetailReminderActions @Inject constructor(
    private val reminderCommands: DocumentReminderCommands,
    private val errorTracker: ErrorTracker
) {

    suspend fun upsert(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        action: DocumentDetailAction.AddDocumentReminder
    ) = reminderCommands.upsert(
        DocumentReminderRequest(
            documentId = doc.id,
            existingReminderId = action.existingReminderId,
            title = action.title,
            fallbackTitle = doc.displayName,
            dueDate = action.dueDate,
            reminderTime = action.reminderTime,
            reminderOption = action.reminderOption,
            source = action.source,
            isPending = doc.isPending
        )
    ).emitOutcome(
        events = events,
        failureCode = "add_document_reminder_failed",
        successEvent = DocumentDetailEvent.ReminderSaved(action.notification)
    )

    suspend fun delete(events: DocumentDetailEventEmitter, reminderId: String) =
        reminderCommands.delete(reminderId)
            .emitOutcome(
                events = events,
                failureCode = "delete_document_reminder_failed",
                successEvent = DocumentDetailEvent.ShowMessage(R.string.reminder_deleted)
            )

    private suspend fun DocumentReminderCommandResult.emitOutcome(
        events: DocumentDetailEventEmitter,
        failureCode: String,
        successEvent: DocumentDetailEvent
    ) {
        when (this) {
            DocumentReminderCommandResult.Saved,
            DocumentReminderCommandResult.Deleted -> events.send(successEvent)
            is DocumentReminderCommandResult.Failed -> {
                errorTracker.logNonFatal(cause, failureCode)
                events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }
}
