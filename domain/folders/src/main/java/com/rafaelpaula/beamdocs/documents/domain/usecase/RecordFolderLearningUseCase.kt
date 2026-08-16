package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import javax.inject.Inject

/**
 * Owns the Smart Organization effects of an explicit folder choice.
 *
 * Post-scan save keeps selection learning best-effort and delayed until after a
 * successful commit, while Detail actions persist it in their main action
 * sequence. The two entry points below preserve those distinct failure modes.
 */
class RecordFolderLearningUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val correctionMemoryRepository: CorrectionMemoryRepository
) {
    suspend fun moveAndRecord(
        input: FolderLearningInput,
        demoteBeforeMove: Boolean
    ) {
        moveAndDemote(input, demoteBeforeMove)
        record(input)
    }

    suspend fun moveAndDemote(
        input: FolderLearningInput,
        demoteBeforeMove: Boolean
    ) {
        if (demoteBeforeMove) demoteIfCorrected(input)
        documentsRepository.moveDocumentsToFolder(listOf(input.documentId), input.selectedFolderId)
        if (!demoteBeforeMove) demoteIfCorrected(input)
    }

    suspend fun record(input: FolderLearningInput) {
        foldersRepository.recordFolderPreference(input.category, input.selectedFolderId)
        correctionMemoryRepository.recordFolderCorrection(
            analysisType = input.analysisType,
            issuer = input.issuer,
            folderId = input.selectedFolderId,
            confidence = input.confidence
        )
    }

    private suspend fun demoteIfCorrected(input: FolderLearningInput) {
        val ruleId = input.preferredFolderMemoryRuleId ?: return
        if (input.preferredFolderId != input.selectedFolderId) {
            correctionMemoryRepository.demoteRule(ruleId, FOLDER_CORRECTED_REASON)
        }
    }

    private companion object {
        const val FOLDER_CORRECTED_REASON = "folder_corrected"
    }
}

data class FolderLearningInput(
    val documentId: Long,
    val category: String?,
    val analysisType: String?,
    val issuer: String?,
    val confidence: Float?,
    val selectedFolderId: Long?,
    val preferredFolderId: Long?,
    val preferredFolderMemoryRuleId: String?
)
