package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.TitleFirstLetter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * The actions that change one opened document: its favorite flag, its name, its type, its A4 copy
 * and its deletion.
 *
 * Renaming and changing the type also feed correction memory, which is
 * [DocumentSmartOrganizationCommands]' decision, not this one — a correction is recorded only after
 * the change itself succeeded, so a failed write never teaches anything.
 *
 * **Dispatcher.** The repository owns its IO; these must be called from a coroutine.
 */
class DocumentDetailDocumentActions @Inject constructor(
    private val repository: DocumentCommands,
    private val smartOrganization: DocumentSmartOrganizationCommands,
    private val pdfCommands: DocumentPdfCommands,
    private val deleteDocument: DeleteDocumentUseCase,
    private val errorTracker: ErrorTracker
) {

    private val favoriteWriteInFlight = AtomicBoolean(false)

    /**
     * A toggle that arrives while the previous favourite write is still running is dropped: the shown
     * flag has not changed yet, so a quick second tap on the star would ask for the same value again
     * and say "Oznaczono jako ważny" twice.
     */
    suspend fun toggleFavorite(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        isFavorite: Boolean
    ) {
        if (!favoriteWriteInFlight.compareAndSet(false, true)) return
        try {
            toggleDetailFavorite(repository, events, doc.id, isFavorite) { e ->
                errorTracker.logNonFatal(e, "detail_toggle_favorite_failed")
            }
        } finally {
            favoriteWriteInFlight.set(false)
        }
    }

    suspend fun rename(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        newName: String
    ) {
        val storedName = TitleFirstLetter.apply(newName, Locale.getDefault())
        try {
            repository.renameDocument(doc.id, storedName)
            smartOrganization.recordTitleCorrectionIfChanged(doc, storedName)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "rename_document_failed")
            events.send(DocumentDetailEvent.ShowError(R.string.error_rename_failed))
        }
    }

    suspend fun changeDocumentType(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        documentType: DocumentType
    ) {
        if (doc.analysisType == documentType.name && doc.category == documentType.categoryKey) return
        try {
            repository.updateManualDocumentType(doc.id, documentType)
            smartOrganization.recordDocumentTypeCorrectionIfAvailable(doc, documentType)
            events.send(DocumentDetailEvent.ShowMessage(R.string.document_type_picker_saved))
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "change_document_type_failed")
            events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
        }
    }

    /**
     * [setProcessing] is cleared before the outcome is announced, so the workspace never shows a
     * result while it still looks busy.
     */
    suspend fun createA4Copy(
        events: DocumentDetailEventEmitter,
        documentId: Long,
        setProcessing: (Boolean) -> Unit
    ) {
        setProcessing(true)
        val result = try {
            pdfCommands.createA4Copy(documentId)
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            CreateA4CopyResult.Failure(CreateA4CopyError.SaveFailed)
        } finally {
            setProcessing(false)
        }
        when (result) {
            is CreateA4CopyResult.Success ->
                events.send(DocumentDetailEvent.ShowMessage(R.string.detail_a4_copy_success))
            is CreateA4CopyResult.Failure -> {
                if (result.error == CreateA4CopyError.LimitReached) {
                    events.send(DocumentDetailEvent.NavigateToPaywall(PaywallSource.DOCUMENT_LIMIT))
                } else {
                    events.send(DocumentDetailEvent.ShowError(R.string.detail_a4_copy_error))
                }
            }
        }
    }

    /**
     * Shares the original under the document's own name. The original's path lives only in this
     * one event: the loaded model keeps the current file, so ordinary Share never inherits it.
     */
    suspend fun shareOriginal(events: DocumentDetailEventEmitter, doc: DocumentDetailUiModel) {
        val originalPath = pdfCommands.originalSharePath(doc.id)
        events.send(
            originalPath
                ?.let { DocumentDetailEvent.ShareDocument(doc.copy(pdfPath = it)) }
                ?: DocumentDetailEvent.ShowError(R.string.error_file_missing)
        )
    }

    /**
     * Returns the outcome instead of announcing it: the workspace decides whether the screen that
     * asked still shows this document. A cancelled caller gets neither outcome — the committed part
     * of the deletion finishes on its own, and there is no screen left to leave.
     */
    suspend fun delete(doc: DocumentDetailUiModel): DocumentDeleteResult =
        try {
            deleteDocument(doc.id)
            currentCoroutineContext().ensureActive()
            DocumentDeleteResult.Deleted
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "delete_document_failed")
            DocumentDeleteResult.Failed
        }

    /**
     * Deletes a document whose file is already gone, so there is no loaded model to delete from.
     * A failure is swallowed on purpose: the workspace cannot show anything for a document that is
     * not there, and leaving would be blocked otherwise.
     */
    suspend fun deleteOrphan(events: DocumentDetailEventEmitter, documentId: Long) {
        suspendRunCatching { deleteDocument(documentId) }
        events.send(DocumentDetailEvent.NavigateBack)
    }
}

/**
 * Writes the favourite flag and says what happened (`podglad-b-favourite`, row 8): success in the past
 * tense ("Oznaczono jako ważny" / "Usunięto z ważnych") through the ordinary [DocumentDetailEvent.ShowMessage],
 * a failure as [R.string.error_save_changes_failed] after [onFailure]. A cancelled caller hears nothing,
 * also when the write itself completed. Top level so the star's device test drives this same code with a
 * fake repository; [DocumentDetailDocumentActions.toggleFavorite] is its only production caller.
 */
internal suspend fun toggleDetailFavorite(
    repository: DocumentCommands,
    events: DocumentDetailEventEmitter,
    documentId: Long,
    isFavorite: Boolean,
    onFailure: (Exception) -> Unit
) {
    try {
        repository.updateFavorite(documentId, isFavorite)
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        onFailure(e)
        events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
        return
    }
    currentCoroutineContext().ensureActive()
    events.send(
        DocumentDetailEvent.ShowMessage(
            if (isFavorite) R.string.favorite_marked_message else R.string.favorite_unmarked_message
        )
    )
}

/** How a delete started from the workspace ended, for the caller to announce. */
enum class DocumentDeleteResult { Deleted, Failed }
