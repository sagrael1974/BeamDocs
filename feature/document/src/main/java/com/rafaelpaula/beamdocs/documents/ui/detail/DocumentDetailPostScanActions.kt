package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderLearningInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanReviewResult
import com.rafaelpaula.beamdocs.documents.domain.usecase.PostScanSmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Saving and discarding the post-scan review of a pending document.
 *
 * The save itself — what is written, in which order, and whether the document counts against the
 * creation limit — belongs to [DocumentPostScanReviewCommands]. What this adds is the outcome the
 * user sees and the learning that follows a successful save.
 *
 * **Learning is not part of the save.** It runs in its own coroutine after the navigation event, so
 * a failure to record a preference can never fail or delay a save the user already completed.
 *
 * **Dispatcher.** The commands own their IO. The discard cleanup runs on the provided IO dispatcher
 * and is [NonCancellable], because the screen is already leaving when it starts.
 */
class DocumentDetailPostScanActions @Inject constructor(
    private val postScanReviewCommands: DocumentPostScanReviewCommands,
    private val smartOrganization: DocumentSmartOrganizationCommands,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val repository: DocumentsRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val errorTracker: ErrorTracker,
    private val dispatchers: CoroutineDispatchers
) {

    /**
     * Saves the review. The screen always computes per-field outcomes (Slice 3/5):
     * [SmartOutcome.NONE] means no visible suggestion for that field, so it records nothing —
     * equivalent to a plain manual save.
     */
    suspend fun save(
        scope: CoroutineScope,
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        action: DocumentDetailAction.SavePostScanReview
    ) {
        val result = postScanReviewCommands.save(inputFor(doc, action))
        when (result) {
            is PostScanReviewResult.Saved -> {
                events.send(DocumentDetailEvent.PostScanReviewSaved)
                recordSaveLearning(
                    scope = scope,
                    doc = doc,
                    folderLearning = result.value.folderLearning,
                    correctedTitle = result.value.correctedTitle,
                    shouldRecordFolderLearning = result.value.shouldRecordFolderLearning
                )
            }
            PostScanReviewResult.LimitReached ->
                events.send(DocumentDetailEvent.NavigateToPaywall(PaywallSource.DOCUMENT_LIMIT))
            is PostScanReviewResult.Failed -> {
                errorTracker.logNonFatal(result.error, "post_scan_review_save_failed")
                events.send(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed))
            }
        }
    }

    /**
     * Drops a pending document the user decided not to keep. A document that is no longer pending
     * was already saved, so discarding it only leaves the screen.
     */
    fun discard(
        scope: CoroutineScope,
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel
    ) {
        if (!doc.isPending) {
            events.trySend(DocumentDetailEvent.NavigateBack)
            return
        }
        events.trySend(DocumentDetailEvent.PostScanReviewDiscarded)
        scope.launch(dispatchers.io + NonCancellable) {
            try {
                deleteDocument(doc.id)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                errorTracker.logNonFatal(e, "discard_post_scan_cleanup_failed")
            }
        }
    }

    private suspend fun inputFor(
        doc: DocumentDetailUiModel,
        action: DocumentDetailAction.SavePostScanReview
    ) = PostScanReviewInput(
        documentId = doc.id,
        currentName = doc.storedName,
        currentNameSource = doc.nameSource,
        category = doc.category,
        analysisConfidence = doc.analysisConfidence,
        isPending = doc.isPending,
        sourceType = doc.sourceType,
        name = action.name,
        folderId = action.folderId,
        requiresSignature = action.requiresSignature,
        proposedFolderName = action.proposedFolderName,
        nameOutcome = action.nameOutcome.toPostScanSmartOutcome(),
        folderOutcome = action.folderOutcome.toPostScanSmartOutcome(),
        nameOutcomeFingerprintKeys = smartOrganization.nameFingerprintKeys(
            doc,
            action.visibleSuggestedName,
            action.name
        ),
        folderOutcomeFingerprintKeys = smartOrganization.folderFingerprintKeys(
            doc,
            listOfNotNull(action.folderSuggestionName ?: action.proposedFolderName)
        ),
        folderLearning = doc.toFolderLearningInput(
            category = action.folderLearningCategory ?: doc.category,
            selectedFolderId = null,
            visibleFolderMemoryRuleId = action.visibleFolderMemoryRuleId
        ),
        creationLimit = checkDocumentCreationCapacity.resolveLimit()
    )

    private fun recordSaveLearning(
        scope: CoroutineScope,
        doc: DocumentDetailUiModel,
        folderLearning: FolderLearningInput,
        correctedTitle: String?,
        shouldRecordFolderLearning: Boolean
    ) {
        scope.launch {
            suspendRunCatching {
                smartOrganization.recordPostScanSaveLearning(
                    doc = doc,
                    folderLearning = folderLearning,
                    correctedTitle = correctedTitle,
                    shouldRecordFolderLearning = shouldRecordFolderLearning
                )
            }.onFailure { error ->
                errorTracker.logNonFatal(error, "post_scan_review_learning_failed")
            }
        }
    }

    private fun SmartOutcome.toPostScanSmartOutcome(): PostScanSmartOutcome = when (this) {
        SmartOutcome.NONE -> PostScanSmartOutcome.NONE
        SmartOutcome.DEFERRED -> PostScanSmartOutcome.DEFERRED
        SmartOutcome.AUTO_APPLIED_UNREVIEWED -> PostScanSmartOutcome.AUTO_APPLIED_UNREVIEWED
        SmartOutcome.IGNORED_IMPLICIT -> PostScanSmartOutcome.IGNORED_IMPLICIT
        SmartOutcome.CONFIRMED -> PostScanSmartOutcome.CONFIRMED
        SmartOutcome.CORRECTED -> PostScanSmartOutcome.CORRECTED
        SmartOutcome.REJECTED -> PostScanSmartOutcome.REJECTED
    }
}
