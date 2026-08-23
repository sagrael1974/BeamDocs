package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.LearnedTitleProposal
import com.rafaelpaula.beamdocs.documents.domain.intelligence.LearnedTitleProposalPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentDueDateCandidateDetector
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.ResolveTargetFolderUseCase
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject

/**
 * Everything the detail screen shows about a document that is not stored on the document row:
 * the preferred folder, the learned title proposal, correction-memory presence, the smart
 * suggestion fingerprints already seen, the OCR layout and a due-date candidate.
 *
 * Loaded after the document itself so the screen can render immediately, then refine.
 *
 * **Dispatcher.** Several of these reads hit the database and the OCR layout blob, so the caller
 * runs this on the default IO dispatcher; the loader adds no dispatching of its own.
 *
 * **Smart Organization.** Anything gated on OCR — the due-date candidate and the layout — is read
 * only once [OcrStatus.DONE] is reached, and a due date already in the past is dropped rather than
 * offered as a reminder.
 */
class DocumentDetailEnrichmentLoader @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val correctionMemoryRepository: CorrectionMemoryRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val resolveTargetFolder: ResolveTargetFolderUseCase,
    private val dueDateCandidateDetector: DocumentDueDateCandidateDetector,
    private val a4CopyWriter: DocumentA4CopyWriter
) {

    suspend fun load(doc: DocumentItem): DocumentDetailEnrichment {
        val categoryFolderSuggestion = computeFolderSuggestion(doc.category, doc.analysisConfidence)
        val folderableCategory = categoryFolderSuggestion.allowedCategoryKey()
        val memoryFolderSuggestion = if (folderableCategory != null) {
            correctionMemoryRepository.getPreferredFolderForAnalysis(
                analysisType = doc.analysisType,
                issuer = doc.analysisIssuer,
                confidence = doc.analysisConfidence
            )
        } else {
            null
        }
        val preferredFolder = memoryFolderSuggestion?.folder
            ?: folderableCategory?.let { foldersRepository.getPreferredFolderForCategory(it) }

        val preferredFolderName = preferredFolder?.name
            ?: resolveTargetFolder(
                doc.category,
                doc.analysisConfidence,
                proposedName = null,
                allowCategoryAliasWhenProposalMissing = true
            )
                ?.let { foldersRepository.getFolderById(it) }
                ?.name
        val proposedNewFolderCategoryKey = folderableCategory
            ?.takeIf { doc.folderId == null }
            ?.takeIf { preferredFolderName == null }
            ?.takeIf {
                FolderSuggestionConfidence.fromAnalysisConfidence(doc.analysisConfidence) ==
                    FolderSuggestionConfidence.HIGH
            }
        val folderName = doc.folderId
            ?.let { foldersRepository.getFolderById(it) }
            ?.name
        val learnedTitleProposal = resolveLearnedTitleProposal(doc)
        val hasCorrectionMemoryForIssuer = correctionMemoryRepository
            .hasCorrectionsForIssuer(doc.analysisIssuer)
        val ignoredSmartFingerprintKeys = settingsRepository.getIgnoredSmartSuggestionKeys(doc.id)
        val acceptedSmartFingerprintKeys = settingsRepository.getAcceptedSmartSuggestionKeys(doc.id)
        val ocrLayoutJson = if (doc.ocrStatus == OcrStatus.DONE) {
            documentsRepository.getReadyOcrLayoutJson(doc.id)
        } else {
            null
        }
        val dueDateCandidate = if (doc.ocrStatus == OcrStatus.DONE) {
            dueDateCandidateDetector.detect(doc.extractedText)
                ?.takeIf { it.isTodayOrFuture() }
        } else {
            null
        }
        val canCreateA4Copy = a4CopyWriter.isA4CopyEligible(doc)
        return DocumentDetailEnrichment(
            preferredFolderName = preferredFolderName,
            preferredFolderId = preferredFolder?.id,
            proposedNewFolderCategoryKey = proposedNewFolderCategoryKey,
            preferredFolderMemoryRuleId = memoryFolderSuggestion?.sourceRuleId,
            learnedTitleProposal = learnedTitleProposal?.name,
            canAutoPrefillLearnedTitle = learnedTitleProposal?.canAutoPrefill == true,
            hasCorrectionMemoryForIssuer = hasCorrectionMemoryForIssuer,
            ignoredSmartFingerprintKeys = ignoredSmartFingerprintKeys,
            acceptedSmartFingerprintKeys = acceptedSmartFingerprintKeys,
            folderName = folderName,
            ocrLayoutJson = ocrLayoutJson,
            dueDateCandidate = dueDateCandidate,
            canCreateA4Copy = canCreateA4Copy
        )
    }

    private suspend fun resolveLearnedTitleProposal(doc: DocumentItem): LearnedTitleProposal? {
        val signal = correctionMemoryRepository.getTitleMemorySignal(
            analysisType = doc.analysisType,
            issuer = doc.analysisIssuer,
            title = doc.suggestedName,
            confidence = doc.analysisConfidence,
            analysisDate = doc.analysisDate,
            createdAtMillis = doc.createdAt
        ) ?: return null
        return LearnedTitleProposalPolicy.resolve(
            normalizedTitleKey = signal.normalizedTitleKey,
            positiveCount = signal.positiveCount,
            negativeCount = signal.negativeCount,
            score = signal.score,
            scoreGap = signal.scoreGap,
            currentName = DisplayNameFormatter.fromPdfFileName(doc.fileName)
        )
    }

    private fun computeFolderSuggestion(
        category: String?,
        analysisConfidence: Float?
    ): FolderSuggestion =
        FolderSuggestionPolicy.computeFolderSuggestion(
            categoryKey = category,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(analysisConfidence)
        )

    private fun FolderSuggestion.allowedCategoryKey(): String? =
        (this as? FolderSuggestion.Allowed)?.categoryKey

    private fun DocumentDueDateCandidate.isTodayOrFuture(): Boolean =
        try {
            !LocalDate.parse(dueDate).isBefore(LocalDate.now())
        } catch (_: DateTimeParseException) {
            false
        }
}

data class DocumentDetailEnrichment(
    val preferredFolderName: String?,
    val preferredFolderId: Long?,
    val proposedNewFolderCategoryKey: String?,
    val preferredFolderMemoryRuleId: String?,
    val learnedTitleProposal: String?,
    val canAutoPrefillLearnedTitle: Boolean,
    val hasCorrectionMemoryForIssuer: Boolean,
    val ignoredSmartFingerprintKeys: Set<String>,
    val acceptedSmartFingerprintKeys: Set<String>,
    val folderName: String?,
    val ocrLayoutJson: String?,
    val dueDateCandidate: DocumentDueDateCandidate?,
    /** Resolved by the A4 eligibility path, not by this loader. */
    val canCreateA4Copy: Boolean
)
