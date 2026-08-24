package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailAction
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import javax.inject.Inject

/**
 * The Smart Organization actions of the detail screen, mapped onto screen events.
 *
 * Every rule — what a suggestion means, what is recorded, what is demoted — stays in
 * [DocumentSmartOrganizationCommands]. This only decides what the user is told about the outcome.
 *
 * **Dispatcher.** The commands own their IO; these must be called from a coroutine.
 */
class DocumentDetailSmartActions @Inject constructor(
    private val smartOrganization: DocumentSmartOrganizationCommands,
    private val errorTracker: ErrorTracker
) {

    suspend fun applySmartName(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        name: String
    ) = smartOrganization.applySmartName(doc, name)
        .emitOutcome(events, "apply_smart_name_failed")

    suspend fun applySmartFolder(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        folderName: String,
        category: String?
    ) = smartOrganization.applySmartFolder(doc, folderName, category)
        .emitOutcome(events, "apply_smart_folder_failed")

    suspend fun applyEditedSuggestion(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        action: DocumentDetailAction.ApplySmartEditedSuggestion
    ) = smartOrganization.applyEditedSuggestion(
        doc = doc,
        name = action.name,
        category = action.category,
        folderName = action.folderName,
        visibleProposedFolderName = action.visibleProposedFolderName
    ).emitOutcome(events, "apply_smart_edited_suggestion_failed")

    /** Ignoring is silent: nothing is confirmed and nothing is shown when it fails. */
    suspend fun ignoreSuggestion(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        proposedFolderName: String?,
        suggestedName: String?
    ) = smartOrganization.ignoreSuggestion(doc, proposedFolderName, suggestedName)
        .emitOutcome(
            events = events,
            failureCode = "ignore_smart_suggestion_failed",
            failureMessage = null,
            appliedEvent = null
        )

    suspend fun applySuggestedName(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel,
        name: String
    ) = smartOrganization.applySuggestedName(doc, name)
        .emitOutcome(
            events = events,
            failureCode = "rename_document_failed",
            failureMessage = R.string.error_rename_failed,
            appliedEvent = null
        )

    suspend fun forgetCorrectionsForIssuer(
        events: DocumentDetailEventEmitter,
        doc: DocumentDetailUiModel
    ) = smartOrganization.forgetCorrectionsForIssuer(doc)
        .emitOutcome(
            events = events,
            failureCode = "forget_correction_memory_for_issuer_failed",
            failureMessage = R.string.error_save_changes_failed,
            appliedEvent = DocumentDetailEvent.ShowMessage(
                R.string.correction_memory_forget_issuer_done
            )
        )

    /**
     * Maps a Smart Organization result onto the screen. A no-op emits nothing; a failure is logged
     * under [failureCode] and shown as [failureMessage], unless the action is silent.
     */
    private suspend fun SmartOrganizationResult.emitOutcome(
        events: DocumentDetailEventEmitter,
        failureCode: String,
        failureMessage: Int? = R.string.error_apply_suggestion_failed,
        appliedEvent: DocumentDetailEvent? = DocumentDetailEvent.SmartSuggestionApplied
    ): SmartOrganizationResult {
        when (this) {
            SmartOrganizationResult.Applied -> appliedEvent?.let { events.send(it) }
            SmartOrganizationResult.NoOp -> Unit
            is SmartOrganizationResult.Failed -> {
                errorTracker.logNonFatal(cause, failureCode)
                failureMessage?.let { events.send(DocumentDetailEvent.ShowError(it)) }
            }
        }
        return this
    }
}
