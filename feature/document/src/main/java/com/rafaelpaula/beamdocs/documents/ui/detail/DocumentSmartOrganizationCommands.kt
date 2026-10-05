package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.TitleFirstLetter
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderLearningInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.RecordFolderLearningUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.ResolveTargetFolderUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.SuggestedExistingFolder
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionFingerprint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Smart Organization on an opened document: accepting, editing, ignoring and forgetting what the
 * app proposed, and recording what the user did instead.
 *
 * Presentation stays with the caller — string resources, analytics and non-fatal logging are mapped
 * from [SmartOrganizationResult], not performed here.
 *
 * **Dispatcher.** Repositories own their dispatchers; these commands add none and must be called
 * from a coroutine.
 *
 * **Learning semantics.** An accepted or edited folder suggestion moves with
 * `demoteBeforeMove = true`: the rule that produced the rejected proposal is demoted *before* the
 * document lands, so the demotion targets the old rule and not the choice just made. An explicit
 * move the user drove themselves is not a correction of a suggestion and lives in
 * [DocumentDetailFolderCommands].
 *
 * **Category.** Category is internal classification, never a visible suggestion, so it records no
 * fingerprint and is written only when the caller passed one — i.e. the user confirmed it.
 */
class DocumentSmartOrganizationCommands @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val correctionMemoryRepository: CorrectionMemoryRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val resolveTargetFolder: ResolveTargetFolderUseCase,
    private val recordFolderLearning: RecordFolderLearningUseCase,
    private val smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder
) {

    /** Accepts the proposed name as-is. */
    suspend fun applySmartName(
        doc: DocumentDetailUiModel,
        name: String
    ): SmartOrganizationResult {
        val trimmed = name.trim().takeIf { it.isNotBlank() } ?: return SmartOrganizationResult.NoOp
        val storedName = titleCased(trimmed)
        return runCommand {
            if (storedName != doc.displayName) {
                documentsRepository.renameDocumentWithNameSource(
                    doc.id,
                    storedName,
                    DocumentNameSource.SMART_APPLIED
                )
                recordTitleCorrectionIfChanged(doc, storedName)
            }
            documentsRepository.updateSmartMetadata(doc.id, doc.category, null)
            smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.APPLIED)
            recordAcceptedNameFingerprint(doc, fallbackName = trimmed)
            SmartOrganizationResult.Applied
        }
    }

    /** Accepts the proposed folder, and the category only when the caller confirmed one. */
    suspend fun applySmartFolder(
        doc: DocumentDetailUiModel,
        folderName: String,
        category: String?
    ): SmartOrganizationResult {
        val proposed = folderName.trim().takeIf { it.isNotBlank() }
            ?: return SmartOrganizationResult.NoOp
        return runCommand {
            val effectiveCategory = category ?: doc.category
            val targetFolderId = resolveTargetFolder(
                effectiveCategory,
                doc.analysisConfidence,
                proposed,
                doc.suggestedExistingFolder()
            ) ?: return@runCommand SmartOrganizationResult.NoOp
            recordFolderLearning.moveAndRecord(
                doc.toFolderLearningInput(
                    category = effectiveCategory,
                    selectedFolderId = targetFolderId,
                    visibleFolderMemoryRuleId = doc.preferredFolderMemoryRuleId
                ),
                demoteBeforeMove = true
            )
            if (category != null && category != doc.category) {
                documentsRepository.updateSmartMetadata(doc.id, category, doc.suggestedName)
            }
            settingsRepository.recordSmartSuggestionAccepted(
                doc.id,
                SmartSuggestionFingerprint
                    .forFolder(proposed, doc.analysisConfidence)
                    .storageKey()
            )
            SmartOrganizationResult.Applied
        }
    }

    /**
     * Accepts the suggestion after the user edited it. A name equal to the proposal still counts as
     * accepted; anything else is the user's own name and is recorded as an edit.
     *
     * An import reviews its folder alone: [name] is not applied, and nothing about the stored name
     * proposal is accepted, learned or cleared.
     */
    suspend fun applyEditedSuggestion(
        doc: DocumentDetailUiModel,
        name: String,
        category: String?,
        folderName: String?,
        visibleProposedFolderName: String?
    ): SmartOrganizationResult = runCommand {
        val nameInScope = doc.allowsNameSuggestion
        val trimmed = name.trim()
        val matchesSuggestion = trimmed.isNotBlank() && trimmed == doc.suggestedName?.trim()
        val storedName = titleCased(trimmed)
        if (nameInScope && storedName.isNotBlank() && storedName != doc.displayName) {
            documentsRepository.renameDocumentWithNameSource(
                doc.id,
                storedName,
                if (matchesSuggestion) {
                    DocumentNameSource.SMART_APPLIED
                } else {
                    DocumentNameSource.USER
                }
            )
            recordTitleCorrectionIfChanged(doc, storedName)
        }
        val effectiveCategory = category ?: doc.category
        val targetFolderId = folderName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let {
                resolveTargetFolder(effectiveCategory, doc.analysisConfidence, it, doc.suggestedExistingFolder())
            }
        documentsRepository.updateSmartMetadata(
            doc.id,
            effectiveCategory,
            doc.suggestedName.takeUnless { nameInScope }
        )
        if (nameInScope) {
            smartNamingShadowStatsRecorder.recordEvent(
                if (matchesSuggestion) SmartNamingShadowEvent.APPLIED else SmartNamingShadowEvent.EDITED
            )
            recordAcceptedNameFingerprint(doc, fallbackName = null)
        }
        recordAcceptedFolderFingerprint(
            doc = doc,
            fallbackFolderName = folderName ?: visibleProposedFolderName
        )

        if (targetFolderId != null) {
            recordFolderLearning.moveAndRecord(
                doc.toFolderLearningInput(
                    category = effectiveCategory,
                    selectedFolderId = targetFolderId,
                    visibleFolderMemoryRuleId = doc.preferredFolderMemoryRuleId
                ),
                demoteBeforeMove = true
            )
        }
        SmartOrganizationResult.Applied
    }

    /** Applies a name proposal without touching classification metadata. */
    suspend fun applySuggestedName(
        doc: DocumentDetailUiModel,
        name: String
    ): SmartOrganizationResult = runCommand {
        val storedName = titleCased(name)
        documentsRepository.renameDocumentWithNameSource(
            doc.id,
            storedName,
            DocumentNameSource.SMART_APPLIED
        )
        smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.APPLIED)
        recordTitleCorrectionIfChanged(doc, storedName)
        SmartOrganizationResult.Applied
    }

    /**
     * Hides the visible suggestion without deleting classification metadata.
     *
     * The same name can surface under two strings on two surfaces: post-scan shows
     * `learnedTitleProposal`, detail shows [DocumentDetailUiModel.suggestedName]. A fingerprint is
     * recorded for every distinct value so the ignore carries across both. An import never shows a
     * name, so ignoring one decides only its folder, whatever [includeName] says.
     */
    suspend fun ignoreSuggestion(
        doc: DocumentDetailUiModel,
        proposedFolderName: String?,
        suggestedName: String?,
        includeName: Boolean = true
    ): SmartOrganizationResult {
        val nameInScope = includeName && doc.allowsNameSuggestion
        val nameKeys = if (nameInScope) nameFingerprintKeys(doc, suggestedName, doc.suggestedName) else emptyList()
        val proposedFolder = proposedFolderName?.trim()?.takeIf { it.isNotBlank() }
            ?: visibleSmartFolderName(doc)
        if (nameKeys.isEmpty() && proposedFolder == null) return SmartOrganizationResult.NoOp
        return runCommand {
            nameKeys.forEach { key ->
                settingsRepository.recordSmartSuggestionIgnored(doc.id, key)
            }
            proposedFolder?.let {
                settingsRepository.recordSmartSuggestionIgnored(
                    doc.id,
                    SmartSuggestionFingerprint
                        .forFolder(it, doc.analysisConfidence)
                        .storageKey()
                )
            }
            if (nameInScope) documentsRepository.updateSmartMetadata(doc.id, doc.category, null)
            smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.IGNORED)
            SmartOrganizationResult.Applied
        }
    }

    /** Drops every correction the user taught for this document's issuer. */
    suspend fun forgetCorrectionsForIssuer(doc: DocumentDetailUiModel): SmartOrganizationResult {
        if (doc.analysisIssuer.isNullOrBlank() || !doc.hasCorrectionMemoryForIssuer) {
            return SmartOrganizationResult.NoOp
        }
        return runCommand {
            correctionMemoryRepository.forgetCorrectionsForIssuer(doc.analysisIssuer)
            SmartOrganizationResult.Applied
        }
    }

    /**
     * Records the learning that follows a committed post-scan save. Throws, so the caller can keep
     * it best-effort and separate from the save itself.
     */
    suspend fun recordPostScanSaveLearning(
        doc: DocumentDetailUiModel,
        folderLearning: FolderLearningInput,
        correctedTitle: String?,
        shouldRecordFolderLearning: Boolean
    ) {
        correctedTitle?.let { title -> recordTitleCorrectionIfChanged(doc, title) }
        if (shouldRecordFolderLearning) {
            recordFolderLearning.record(folderLearning)
        }
    }

    /** Records a manual rename as a title correction. Throws; the caller owns the error mapping. */
    suspend fun recordTitleCorrectionIfChanged(doc: DocumentDetailUiModel, newName: String) {
        val trimmedName = newName.trim()
        if (trimmedName.isBlank() || trimmedName == doc.displayName) return
        correctionMemoryRepository.recordTitleCorrection(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            title = trimmedName,
            confidence = doc.analysisConfidence
        )
    }

    /**
     * Records a corrected document type. Without a signal fingerprint there is nothing to key the
     * correction on, so it is skipped. Throws; the caller owns the error mapping.
     */
    suspend fun recordDocumentTypeCorrectionIfAvailable(
        doc: DocumentDetailUiModel,
        correctedType: DocumentType
    ) {
        val fingerprint = doc.analysisSignalFingerprint
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return
        correctionMemoryRepository.recordDocumentTypeCorrection(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            signalFingerprint = CorrectionMemorySignalFingerprint(fingerprint),
            correctedType = correctedType,
            confidence = doc.analysisConfidence
        )
    }

    /**
     * Storage keys for every distinct visible representation of the name suggestion (deduplicated
     * after normalization). [fallbackNames] carry the values a surface actually displayed, e.g.
     * `learnedTitleProposal`, which can differ from [DocumentDetailUiModel.suggestedName].
     */
    fun nameFingerprintKeys(
        doc: DocumentDetailUiModel,
        vararg fallbackNames: String?
    ): List<String> =
        fallbackNames
            .mapNotNull { it?.trim()?.takeIf { value -> value.isNotBlank() } }
            .distinctBy { SmartSuggestionFingerprint.normalize(it) }
            .map { SmartSuggestionFingerprint.forName(it, doc.analysisConfidence).storageKey() }

    fun folderFingerprintKeys(
        doc: DocumentDetailUiModel,
        values: List<String>
    ): List<String> =
        values
            .mapNotNull { it.trim().takeIf { value -> value.isNotBlank() } }
            .distinctBy { SmartSuggestionFingerprint.normalize(it) }
            .map { SmartSuggestionFingerprint.forFolder(it, doc.analysisConfidence).storageKey() }

    private suspend fun recordAcceptedNameFingerprint(
        doc: DocumentDetailUiModel,
        fallbackName: String?
    ) {
        nameFingerprintKeys(doc, doc.suggestedName, fallbackName).forEach { key ->
            settingsRepository.recordSmartSuggestionAccepted(doc.id, key)
        }
    }

    private suspend fun recordAcceptedFolderFingerprint(
        doc: DocumentDetailUiModel,
        fallbackFolderName: String?
    ) {
        val acceptedValue = fallbackFolderName?.trim()?.takeIf { it.isNotBlank() }
            ?: visibleSmartFolderName(doc)
            ?: return
        settingsRepository.recordSmartSuggestionAccepted(
            doc.id,
            SmartSuggestionFingerprint
                .forFolder(acceptedValue, doc.analysisConfidence)
                .storageKey()
        )
    }

    private fun titleCased(name: String): String = TitleFirstLetter.apply(name, Locale.getDefault())

    private fun visibleSmartFolderName(doc: DocumentDetailUiModel): String? = doc.preferredFolderName

    private fun DocumentDetailUiModel.suggestedExistingFolder(): SuggestedExistingFolder? {
        val id = suggestedFolderId ?: return null
        val name = preferredFolderName ?: return null
        return SuggestedExistingFolder(id, name)
    }

    private suspend fun runCommand(
        block: suspend () -> SmartOrganizationResult
    ): SmartOrganizationResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SmartOrganizationResult.Failed(e)
    }
}

sealed interface SmartOrganizationResult {
    data object Applied : SmartOrganizationResult

    /** Nothing to act on: no visible suggestion, a blank input, or an unresolvable folder. */
    data object NoOp : SmartOrganizationResult

    /** Unexpected failure. The caller logs [cause] as non-fatal and shows a generic message. */
    data class Failed(val cause: Throwable) : SmartOrganizationResult
}
