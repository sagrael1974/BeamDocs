package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.TitleFirstLetter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import java.util.Locale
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
    private val repository: DocumentsRepository,
    private val smartOrganization: DocumentSmartOrganizationCommands,
    private val pdfCommands: DocumentPdfCommands,
    private val deleteDocument: DeleteDocumentUseCase,
    private val errorTracker: ErrorTracker
) {

    suspend fun toggleFavorite(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        isFavorite: Boolean
    ) {
        try {
            repository.updateFavorite(doc.id, isFavorite)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "detail_toggle_favorite_failed")
            events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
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
            repository.updateDocumentAnalysis(
                id = doc.id,
                category = documentType.categoryKey,
                suggestedName = doc.suggestedName,
                analysisType = documentType.name,
                analysisIssuer = doc.analysisIssuer,
                analysisDate = doc.analysisDate,
                analysisConfidence = doc.analysisConfidence,
                analysisSignalFingerprint = doc.analysisSignalFingerprint,
                namingFinalPrivacyBand = doc.namingFinalPrivacyBand,
                namingSuppressedFieldCount = doc.namingSuppressedFieldCount
            )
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

    suspend fun delete(events: DocumentDetailEventEmitter, doc: DocumentDetailUiModel) {
        try {
            deleteDocument(doc.id)
            events.send(DocumentDetailEvent.NavigateBack)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            errorTracker.logNonFatal(e, "delete_document_failed")
            events.send(DocumentDetailEvent.ShowError(R.string.error_delete_failed))
        }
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
