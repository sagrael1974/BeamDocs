package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject

/**
 * Executes the critical, sequential half of saving a pending post-scan review.
 *
 * Folder resolution lives in `:domain:folders`, which already owns the target
 * resolver and avoids introducing a `:domain:documents` -> `:domain:folders`
 * dependency cycle. Learning and OCR enqueueing deliberately stay with the
 * caller because they are best-effort work after a successful save.
 */
class SavePostScanReviewUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val remindersRepository: DocumentRemindersRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val resolveTargetFolder: ResolveTargetFolderUseCase,
    private val recordFolderLearning: RecordFolderLearningUseCase,
    private val smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder
) {
    suspend operator fun invoke(input: PostScanReviewInput): PostScanReviewResult {
        return try {
            val trimmedName = input.name.trim()
            val titleWasCorrected = input.nameOutcome == PostScanSmartOutcome.CORRECTED &&
                trimmedName.isNotBlank() && trimmedName != input.currentName
            if (trimmedName.isNotBlank() && trimmedName != input.currentName) {
                documentsRepository.renameDocumentWithNameSource(
                    input.documentId,
                    trimmedName,
                    input.nameOutcome.toDocumentNameSource()
                )
            }
            recordSmartOutcome(input.documentId, input.nameOutcome, input.nameOutcomeFingerprintKeys)
            recordSmartOutcome(input.documentId, input.folderOutcome, input.folderOutcomeFingerprintKeys)
            if (input.nameOutcome != PostScanSmartOutcome.NONE || input.folderOutcome != PostScanSmartOutcome.NONE) {
                documentsRepository.updateSmartMetadata(input.documentId, input.category, null)
            }

            val resolvedProposedFolderId = if (input.folderId == null) {
                resolveTargetFolder(
                    category = input.category,
                    confidence = input.analysisConfidence,
                    proposedName = input.proposedFolderName,
                    creationFailureHandling = FolderCreationFailureHandling.ReturnNull
                )
            } else {
                null
            }
            val effectiveFolderId = input.folderId ?: resolvedProposedFolderId
            val folderLearning = input.folderLearning.copy(selectedFolderId = effectiveFolderId)
            recordFolderLearning.moveAndDemote(folderLearning, demoteBeforeMove = true)
            documentsRepository.updateRequiresSignature(input.documentId, input.requiresSignature)

            if (input.isPending) {
                when (documentsRepository.commitPendingDocumentWithinLimit(input.documentId, input.creationLimit)) {
                    is DocumentCreationResult.Committed -> Unit
                    DocumentCreationResult.LimitReached -> return PostScanReviewResult.LimitReached
                    DocumentCreationResult.NotFound -> error("Pending document disappeared before commit")
                    is DocumentCreationResult.Created -> error("Pending document commit returned creation result")
                }
                remindersRepository.commitPendingReminders(input.documentId)
                remindersRepository.getDocumentReminders(input.documentId)
                    .filterNot(DocumentReminder::isPending)
                    .forEach { reminder -> runCatching { reminderScheduler.schedule(reminder) } }
                if (input.sourceType == SOURCE_TYPE_SCAN) {
                    settingsRepository.incrementScanCount()
                }
            }

            PostScanReviewResult.Saved(
                PostScanReviewSaved(
                    folderLearning = folderLearning,
                    correctedTitle = trimmedName.takeIf { titleWasCorrected },
                    shouldRecordFolderLearning = input.folderId != null || resolvedProposedFolderId != null
                )
            )
        } catch (error: Exception) {
            PostScanReviewResult.Failed(error)
        }
    }

    private suspend fun recordSmartOutcome(
        documentId: Long,
        outcome: PostScanSmartOutcome,
        fingerprintKeys: List<String>
    ) {
        if (outcome == PostScanSmartOutcome.NONE) return
        when (outcome) {
            PostScanSmartOutcome.AUTO_APPLIED_UNREVIEWED,
            PostScanSmartOutcome.CONFIRMED ->
                fingerprintKeys.forEach { settingsRepository.recordSmartSuggestionAccepted(documentId, it) }
            PostScanSmartOutcome.IGNORED_IMPLICIT,
            PostScanSmartOutcome.CORRECTED,
            PostScanSmartOutcome.REJECTED ->
                fingerprintKeys.forEach { settingsRepository.recordSmartSuggestionIgnored(documentId, it) }
            PostScanSmartOutcome.NONE -> Unit
        }
        outcome.shadowEvent()?.let(smartNamingShadowStatsRecorder::recordEvent)
    }

    private fun PostScanSmartOutcome.toDocumentNameSource(): DocumentNameSource = when (this) {
        PostScanSmartOutcome.CONFIRMED,
        PostScanSmartOutcome.AUTO_APPLIED_UNREVIEWED -> DocumentNameSource.SMART_APPLIED
        else -> DocumentNameSource.USER
    }

    private fun PostScanSmartOutcome.shadowEvent(): SmartNamingShadowEvent? = when (this) {
        PostScanSmartOutcome.AUTO_APPLIED_UNREVIEWED -> SmartNamingShadowEvent.AUTO_APPLIED
        PostScanSmartOutcome.CONFIRMED -> SmartNamingShadowEvent.APPLIED
        PostScanSmartOutcome.IGNORED_IMPLICIT -> SmartNamingShadowEvent.AUTO_IGNORED
        PostScanSmartOutcome.CORRECTED -> SmartNamingShadowEvent.EDITED
        PostScanSmartOutcome.REJECTED -> SmartNamingShadowEvent.IGNORED
        PostScanSmartOutcome.NONE -> null
    }
}

data class PostScanReviewInput(
    val documentId: Long,
    val currentName: String,
    val category: String?,
    val analysisConfidence: Float?,
    val isPending: Boolean,
    val sourceType: String,
    val name: String,
    val folderId: Long?,
    val requiresSignature: Boolean,
    val proposedFolderName: String?,
    val nameOutcome: PostScanSmartOutcome,
    val folderOutcome: PostScanSmartOutcome,
    val nameOutcomeFingerprintKeys: List<String>,
    val folderOutcomeFingerprintKeys: List<String>,
    val folderLearning: FolderLearningInput,
    val creationLimit: DocumentCreationLimit
)

data class PostScanReviewSaved(
    val folderLearning: FolderLearningInput,
    val correctedTitle: String?,
    val shouldRecordFolderLearning: Boolean
)

sealed interface PostScanReviewResult {
    data class Saved(val value: PostScanReviewSaved) : PostScanReviewResult
    data object LimitReached : PostScanReviewResult
    data class Failed(val error: Exception) : PostScanReviewResult
}

enum class PostScanSmartOutcome {
    NONE,
    AUTO_APPLIED_UNREVIEWED,
    IGNORED_IMPLICIT,
    CONFIRMED,
    CORRECTED,
    REJECTED
}
