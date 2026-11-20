package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SourceNamingPolicy
import com.rafaelpaula.beamdocs.documents.domain.naming.TitleFirstLetter
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Executes the critical, sequential half of saving a pending post-scan review.
 *
 * Folder resolution lives in `:domain:folders`, which already owns the target
 * resolver and avoids introducing a `:domain:documents` -> `:domain:folders`
 * dependency cycle. Learning and OCR enqueueing deliberately stay with the
 * caller because they are best-effort work after a successful save.
 */
class SavePostScanReviewUseCase @Inject constructor(
    private val documentCommands: DocumentCommands,
    private val pendingDocuments: PendingDocuments,
    private val remindersRepository: DocumentRemindersRepository,
    private val settingsRepository: DocumentSettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val recordFolderLearning: RecordFolderLearningUseCase,
    private val smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder
) {
    suspend operator fun invoke(input: PostScanReviewInput): PostScanReviewResult {
        return try {
            val nameOutcome = input.nameOutcome.takeIf {
                SourceNamingPolicy.allowsNameSuggestion(input.sourceType)
            } ?: PostScanSmartOutcome.NONE
            val locale = Locale.getDefault()
            val trimmedName = TitleFirstLetter.apply(input.name.trim(), locale)
            // An untouched name that only gains its capital letter keeps its source: an import stays
            // GENERATED, as it did before the casing rule existed.
            val nameWasEdited = trimmedName.isNotBlank() &&
                trimmedName != TitleFirstLetter.apply(input.currentName, locale)
            val titleWasCorrected = nameOutcome == PostScanSmartOutcome.CORRECTED && nameWasEdited
            if (trimmedName.isNotBlank() && trimmedName != input.currentName) {
                documentCommands.renameDocumentWithNameSource(
                    input.documentId,
                    trimmedName,
                    if (nameWasEdited) nameOutcome.toDocumentNameSource() else input.currentNameSource
                )
            }
            recordSmartOutcome(input.documentId, nameOutcome, input.nameOutcomeFingerprintKeys)
            recordSmartOutcome(input.documentId, input.folderOutcome, input.folderOutcomeFingerprintKeys)
            if (nameOutcome.isResolved || input.folderOutcome.isResolved) {
                documentCommands.updateSmartMetadata(input.documentId, input.category, null)
            }

            // Folder creation is a user-confirmed UI action. Save only persists
            // a folder that is already selected; it never creates one implicitly.
            val effectiveFolderId = input.folderId
            val folderLearning = input.folderLearning.copy(selectedFolderId = effectiveFolderId)
            recordFolderLearning.moveAndDemote(folderLearning, demoteBeforeMove = true)
            documentCommands.updateRequiresSignature(input.documentId, input.requiresSignature)

            if (input.isPending) {
                when (pendingDocuments.commitPendingDocumentWithinLimit(input.documentId, input.creationLimit)) {
                    is DocumentCreationResult.Committed -> Unit
                    DocumentCreationResult.LimitReached -> return PostScanReviewResult.LimitReached
                    DocumentCreationResult.NotFound -> error("Pending document disappeared before commit")
                    is DocumentCreationResult.Created -> error("Pending document commit returned creation result")
                }
                remindersRepository.commitPendingReminders(input.documentId)
                remindersRepository.getDocumentReminders(input.documentId)
                    .filterNot(DocumentReminder::isPending)
                    .forEach { reminder -> runCatchingNonSuspending { reminderScheduler.schedule(reminder) } }
                if (input.sourceType == SOURCE_TYPE_SCAN) {
                    settingsRepository.incrementScanCount()
                }
            }

            PostScanReviewResult.Saved(
                PostScanReviewSaved(
                    folderLearning = folderLearning,
                    correctedTitle = trimmedName.takeIf { titleWasCorrected },
                    shouldRecordFolderLearning = input.folderId != null
                )
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            PostScanReviewResult.Failed(error)
        }
    }

    private suspend fun recordSmartOutcome(
        documentId: Long,
        outcome: PostScanSmartOutcome,
        fingerprintKeys: List<String>
    ) {
        if (!outcome.isResolved) return
        when (outcome) {
            PostScanSmartOutcome.AUTO_APPLIED_UNREVIEWED,
            PostScanSmartOutcome.CONFIRMED ->
                fingerprintKeys.forEach { settingsRepository.recordSmartSuggestionAccepted(documentId, it) }
            PostScanSmartOutcome.IGNORED_IMPLICIT,
            PostScanSmartOutcome.CORRECTED,
            PostScanSmartOutcome.REJECTED ->
                fingerprintKeys.forEach { settingsRepository.recordSmartSuggestionIgnored(documentId, it) }
            PostScanSmartOutcome.NONE,
            PostScanSmartOutcome.DEFERRED -> Unit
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
        PostScanSmartOutcome.NONE,
        PostScanSmartOutcome.DEFERRED -> null
    }
}

data class PostScanReviewInput(
    val documentId: Long,
    /** The name as stored, before the title casing the review shows. */
    val currentName: String,
    val currentNameSource: DocumentNameSource,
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
    DEFERRED,
    AUTO_APPLIED_UNREVIEWED,
    IGNORED_IMPLICIT,
    CONFIRMED,
    CORRECTED,
    REJECTED
}

private val PostScanSmartOutcome.isResolved: Boolean
    get() = this != PostScanSmartOutcome.NONE && this != PostScanSmartOutcome.DEFERRED
