package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import javax.inject.Inject

/**
 * The detail screen's A4-copy action.
 *
 * Everything physical — reading the source, normalising, validating, securing, committing and the
 * cleanup of every failed branch — belongs to [DocumentA4CopyWriter] in the data layer. What stays
 * here is what the screen owns: the preflight that refuses a full library before any work starts,
 * the eligibility question, the mapping to a UI outcome, and the post-commit OCR enqueue, which is
 * best effort and must not undo a copy that already committed.
 */
class CreateA4CopyUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val a4CopyWriter: DocumentA4CopyWriter,
    private val ocrScheduler: OcrScheduler,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase
) {
    suspend operator fun invoke(documentId: Long): CreateA4CopyResult {
        val source = documentsRepository.getDocument(documentId)
            ?: return CreateA4CopyResult.Failure(CreateA4CopyError.DocumentMissing)
        val creationCapacity = checkDocumentCreationCapacity()
        if (!creationCapacity.hasCapacity) {
            return CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached)
        }
        if (!a4CopyWriter.isA4CopyEligible(source)) {
            return CreateA4CopyResult.Failure(CreateA4CopyError.NotEligible)
        }

        return when (val outcome = a4CopyWriter.createA4Copy(source, creationCapacity.limit)) {
            is A4CopyOutcome.Created -> {
                enqueueOcrBestEffort(outcome.documentId)
                CreateA4CopyResult.Success(outcome.documentId)
            }
            is A4CopyOutcome.Rejected ->
                CreateA4CopyResult.Failure(outcome.reason.toError())
        }
    }

    private suspend fun enqueueOcrBestEffort(documentId: Long) {
        suspendRunCatching {
            documentsRepository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        }.onFailure {
            suspendRunCatching {
                documentsRepository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun A4CopyRejection.toError(): CreateA4CopyError = when (this) {
        A4CopyRejection.SourceUnavailable -> CreateA4CopyError.SourceUnavailable
        A4CopyRejection.NormalizationFailed -> CreateA4CopyError.NormalizationFailed
        A4CopyRejection.OutputMissing -> CreateA4CopyError.OutputMissing
        A4CopyRejection.ValidationFailed -> CreateA4CopyError.ValidationFailed
        A4CopyRejection.SecureStoreFailed -> CreateA4CopyError.SecureStoreFailed
        A4CopyRejection.LimitReached -> CreateA4CopyError.LimitReached
        A4CopyRejection.SaveFailed -> CreateA4CopyError.SaveFailed
    }
}

sealed interface CreateA4CopyResult {
    data class Success(val documentId: Long) : CreateA4CopyResult
    data class Failure(val error: CreateA4CopyError) : CreateA4CopyResult
}

enum class CreateA4CopyError {
    DocumentMissing,
    NotEligible,
    SourceUnavailable,
    NormalizationFailed,
    OutputMissing,
    ValidationFailed,
    SecureStoreFailed,
    LimitReached,
    SaveFailed
}
