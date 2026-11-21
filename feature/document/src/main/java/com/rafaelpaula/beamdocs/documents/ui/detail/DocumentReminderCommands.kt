package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Reminder writes for the document detail screen, as commands.
 *
 * Observation stays with the caller: the detail flow combines
 * [DocumentRemindersRepository.observeDocumentReminders] with the document itself, so only the
 * write side lives here.
 *
 * **Dispatcher.** The repository and the scheduler own their dispatchers; these commands add none
 * and must be called from a coroutine.
 *
 * **One reminder per document.** The write replaces any sibling row, so the work scheduled for a
 * displaced reminder is cancelled right after a successful save. That cancellation is best-effort
 * and never fails the write; a leftover worker without a record finishes without notifying.
 *
 * **Scheduling semantics.** A pending document is not scheduled — its reminder is persisted and the
 * post-scan save schedules it once the document is committed. Scheduling failures on a committed
 * document stay best-effort and never fail the write, exactly as before this type existed.
 *
 * **Cancellation after the write.** Scheduling does not suspend, so the caller's cancellation can
 * only arrive with the write itself — including after the write committed, when the repository
 * reports it on return. The command then ends there: the stored reminder has no alarm until the next
 * reschedule, which runs only on boot and on a time or time-zone change. That gap is older than this
 * type and is kept.
 */
class DocumentReminderCommands @Inject constructor(
    private val remindersRepository: DocumentRemindersRepository,
    private val reminderScheduler: ReminderScheduler,
    private val deleteDocumentReminderUseCase: DeleteDocumentReminderUseCase,
    private val clock: Clock
) {

    /**
     * Creates a reminder, or updates the one named by [DocumentReminderRequest.existingReminderId].
     * An update keeps the original id and creation time.
     */
    suspend fun upsert(
        request: DocumentReminderRequest
    ): DocumentReminderCommandResult = try {
        val nowMillis = clock.millis()
        val existingReminder = request.existingReminderId?.let { remindersRepository.getReminder(it) }
        val reminder = DocumentReminder(
            reminderId = existingReminder?.reminderId ?: UUID.randomUUID().toString(),
            documentId = request.documentId,
            title = request.title.trim().ifBlank { request.fallbackTitle },
            dueDate = request.dueDate,
            reminderTime = request.reminderTime,
            reminderOption = request.reminderOption,
            source = request.source,
            isPending = request.isPending,
            createdAt = existingReminder?.createdAt ?: nowMillis,
            updatedAt = nowMillis
        )
        val displacedReminderIds = remindersRepository.upsertReminder(reminder)
        displacedReminderIds.forEach { displacedId ->
            runCatchingNonSuspending { reminderScheduler.cancel(displacedId) }
        }
        if (!request.isPending) {
            runCatchingNonSuspending { reminderScheduler.schedule(reminder) }
        }
        DocumentReminderCommandResult.Saved
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        DocumentReminderCommandResult.Failed(e)
    }

    suspend fun delete(reminderId: String): DocumentReminderCommandResult = try {
        deleteDocumentReminderUseCase(reminderId)
        DocumentReminderCommandResult.Deleted
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        DocumentReminderCommandResult.Failed(e)
    }
}

data class DocumentReminderRequest(
    val documentId: Long,
    val existingReminderId: String?,
    val title: String,
    /** Used when [title] is blank — the document's display name. */
    val fallbackTitle: String,
    val dueDate: String,
    /** Local `HH:mm`, or null for the default 09:00. */
    val reminderTime: String?,
    val reminderOption: DocumentReminderOption,
    val source: DocumentReminderSource,
    val isPending: Boolean
)

sealed interface DocumentReminderCommandResult {
    data object Saved : DocumentReminderCommandResult
    data object Deleted : DocumentReminderCommandResult

    /** Unexpected failure. The caller logs [cause] as non-fatal and shows a generic message. */
    data class Failed(val cause: Throwable) : DocumentReminderCommandResult
}
