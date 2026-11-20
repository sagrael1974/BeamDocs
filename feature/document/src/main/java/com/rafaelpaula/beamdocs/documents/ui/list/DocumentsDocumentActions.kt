package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The single- and multi-document actions of the list, mapped onto screen events.
 *
 * The destructive flow keeps its two steps: [requestDeleteConfirmation] only asks, and nothing is
 * removed until the route sends the confirmed ids back through [confirmDelete].
 *
 * **Dispatcher.** [DocumentCommands] and [DocumentQueries] own their IO; these must be called from a coroutine.
 */
class DocumentsDocumentActions @Inject constructor(
    private val documentCommands: DocumentCommands,
    private val documentQueries: DocumentQueries,
    private val deleteDocument: DeleteDocumentUseCase,
    private val deleteDocumentReminder: DeleteDocumentReminderUseCase,
    private val errorTracker: ErrorTracker
) {

    suspend fun sign(events: DocumentsListEventEmitter, id: Long, thumbnailUri: String?) {
        try {
            events.send(DocumentsEvent.NavigateToSignDocument(id, thumbnailUri))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "sign_document_action_failed")
            events.send(DocumentsEvent.Error(R.string.signature_error_document))
        }
    }

    suspend fun toggleFavorite(events: DocumentsListEventEmitter, id: Long, isFavorite: Boolean) {
        try {
            documentCommands.updateFavorite(id, isFavorite)
            events.send(DocumentsEvent.FavoriteChanged(isFavorite))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "toggle_favorite_failed")
            events.send(DocumentsEvent.Error(R.string.error_save_changes_failed))
        }
    }

    /**
     * Both share paths re-read the rows they are about to share: a list row carries no resolved
     * artifact path (slice 4C-4), and the share sheet is a user action on a bounded selection, so
     * one read per shared document is affordable where one per list emit would not be.
     */
    suspend fun share(
        events: DocumentsListEventEmitter,
        ids: List<Long>,
        asSelection: Boolean
    ) {
        if (ids.isEmpty()) return
        try {
            val documents = ids.mapNotNull { documentQueries.getDocument(it) }
            if (documents.isEmpty()) {
                events.send(DocumentsEvent.Error(R.string.error_share_no_app))
                return
            }
            events.send(
                if (asSelection) {
                    DocumentsEvent.ShareSelectedDocuments(documents)
                } else {
                    DocumentsEvent.ShareDocument(documents.first())
                }
            )
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "share_selected_failed")
            events.send(DocumentsEvent.Error(R.string.error_share_no_app))
        }
    }

    suspend fun requestDeleteConfirmation(events: DocumentsListEventEmitter, ids: List<Long>) {
        if (ids.isEmpty()) return
        events.send(DocumentsEvent.RequestDeleteConfirmation(ids))
    }

    /**
     * [onDeleted] runs after the rows are gone and before the result is announced, so the list
     * never announces a count it still holds in its selection.
     */
    suspend fun confirmDelete(
        events: DocumentsListEventEmitter,
        ids: List<Long>,
        onDeleted: (List<Long>) -> Unit
    ) {
        if (ids.isEmpty()) return
        try {
            deleteDocument(ids)
            onDeleted(ids)
            events.send(DocumentsEvent.DocumentsDeleted(ids.size))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "confirm_delete_document_failed")
            events.send(DocumentsEvent.Error(R.string.error_delete_failed))
        }
    }

    suspend fun deleteReminder(events: DocumentsListEventEmitter, reminderId: String) {
        try {
            deleteDocumentReminder(reminderId)
            events.send(DocumentsEvent.ReminderDeleted)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "delete_reminder_failed")
            events.send(DocumentsEvent.Error(R.string.error_delete_failed))
        }
    }
}
