package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderDecision
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderDecisionPolicy
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderSuggestion
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentDueDateCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.LearnedTitleProposal
import com.rafaelpaula.beamdocs.documents.domain.intelligence.LearnedTitleProposalPolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentDueDateCandidateDetector
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.folders.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayoutQuery
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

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
    private val documentsRepository: DocumentOcrState,
    private val foldersRepository: FoldersRepository,
    private val correctionMemoryRepository: CorrectionMemoryRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val dueDateCandidateDetector: DocumentDueDateCandidateDetector,
    private val a4CopyWriter: DocumentA4CopyWriter,
    private val pageLayoutQuery: CommittedPageLayoutQuery,
    private val clock: Clock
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
        val folderDecision = if (folderableCategory != null) {
            val folders = foldersRepository.getFolders().first()
            val memoryFolder = memoryFolderSuggestion?.folder
                ?.takeIf { remembered -> folders.any { it.id == remembered.id } }
            FolderDecisionPolicy.decide(
                categoryKey = folderableCategory,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(doc.analysisConfidence),
                folders = folders,
                memoryFolder = memoryFolder,
                preferredFolder = if (memoryFolder == null) {
                    foldersRepository.getPreferredFolderForCategory(folderableCategory)
                } else {
                    null
                }
            )
        } else {
            FolderDecision.None
        }
        val existingFolder = folderDecision as? FolderDecision.ExistingFolder
        val memoryRuleId = memoryFolderSuggestion?.sourceRuleId
            ?.takeIf { existingFolder?.source == FolderDecision.Source.MEMORY }
        // Only a remembered or preferred folder is a learning signal; an alias match is not.
        val preferredFolder = existingFolder?.folder
            ?.takeIf { existingFolder.source != FolderDecision.Source.ALIAS }
        val preferredFolderName = existingFolder?.folder?.name
        val proposedNewFolderCategoryKey = (folderDecision as? FolderDecision.ProposedCategory)
            ?.categoryKey
            ?.takeIf { doc.folderId == null }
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
        val ocrPageLayout = readOcrPageLayout(doc, ocrLayoutJson)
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
            suggestedFolderId = existingFolder?.folder?.id,
            proposedNewFolderCategoryKey = proposedNewFolderCategoryKey,
            preferredFolderMemoryRuleId = memoryRuleId,
            learnedTitleProposal = learnedTitleProposal?.name,
            canAutoPrefillLearnedTitle = learnedTitleProposal?.canAutoPrefill == true,
            hasCorrectionMemoryForIssuer = hasCorrectionMemoryForIssuer,
            ignoredSmartFingerprintKeys = ignoredSmartFingerprintKeys,
            acceptedSmartFingerprintKeys = acceptedSmartFingerprintKeys,
            folderName = folderName,
            ocrLayoutJson = ocrLayoutJson,
            ocrPageLayout = ocrPageLayout,
            dueDateCandidate = dueDateCandidate,
            canCreateA4Copy = canCreateA4Copy
        )
    }

    /**
     * The displayed page order the OCR coverage notice maps to (page tools R3c). Only a document
     * with a layout JSON (so OCR is done) and an edited revision is looked up; a failed lookup is
     * [CommittedPageLayout.Unknown], so the notice shows its title only. Nothing is logged.
     */
    private suspend fun readOcrPageLayout(doc: DocumentItem, ocrLayoutJson: String?): CommittedPageLayout {
        if (ocrLayoutJson.isNullOrBlank() || doc.revision <= 0L) return CommittedPageLayout.Source
        return try {
            pageLayoutQuery.read(doc.id, doc.revision, doc.pageCount)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            CommittedPageLayout.Unknown
        }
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
            !LocalDate.parse(dueDate).isBefore(LocalDate.now(clock))
        } catch (_: DateTimeParseException) {
            false
        }
}

data class DocumentDetailEnrichment(
    val preferredFolderName: String?,
    val preferredFolderId: Long?,
    /** The folder [preferredFolderName] names, whichever rule chose it. */
    val suggestedFolderId: Long?,
    val proposedNewFolderCategoryKey: String?,
    val preferredFolderMemoryRuleId: String?,
    val learnedTitleProposal: String?,
    val canAutoPrefillLearnedTitle: Boolean,
    val hasCorrectionMemoryForIssuer: Boolean,
    val ignoredSmartFingerprintKeys: Set<String>,
    val acceptedSmartFingerprintKeys: Set<String>,
    val folderName: String?,
    val ocrLayoutJson: String?,
    val ocrPageLayout: CommittedPageLayout,
    val dueDateCandidate: DocumentDueDateCandidate?,
    /** Resolved by the A4 eligibility path, not by this loader. */
    val canCreateA4Copy: Boolean
)
