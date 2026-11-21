package com.rafaelpaula.beamdocs.documents.data.staging

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreator
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Creates the pending Room session only after [PendingScanArtifactPipeline] has a validated staged
 * PDF. The repository-owned IO dispatcher covers the capacity read and Room write.
 */
@Singleton
class DataPendingScanSessionCreator @Inject constructor(
    private val pipeline: PendingScanArtifactPipeline,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val stagedArtifacts: PendingScanArtifactAccess,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock
) : PendingScanSessionCreator {
    override suspend fun invoke(
        request: PendingScanSessionCreationRequest
    ): PendingScanSessionCreationResult = withContext(dispatchers.io) {
        if (!checkDocumentCreationCapacity().hasCapacity) {
            return@withContext PendingScanSessionCreationResult.Failure(
                PendingScanSessionCreationFailure.DOCUMENT_CAPACITY_REACHED
            )
        }

        when (val prepared = pipeline.prepare(request)) {
            PendingScanArtifactPipelineResult.InputRejected -> failure(
                PendingScanSessionCreationFailure.IMPORT_NOT_PDF
            )
            is PendingScanArtifactPipelineResult.StorageFailure -> failure(prepared.reason)
            is PendingScanArtifactPipelineResult.ValidationFailure -> failure(prepared.error.toCreationFailure())
            is PendingScanArtifactPipelineResult.Prepared -> persist(request, prepared.artifact, prepared.metadata)
            is PendingScanArtifactPipelineResult.Fallback -> persist(request, prepared.artifact, prepared.metadata)
        }
    }

    private suspend fun persist(
        request: PendingScanSessionCreationRequest,
        artifact: PreparedPendingScanArtifact,
        metadata: PendingScanArtifactMetadata
    ): PendingScanSessionCreationResult {
        val now = clock.millis()
        val stagedRef = stagedArtifacts.register(artifact.stagedPdfPath)
        if (stagedRef == null) {
            pipeline.discard(artifact)
            privacyLogger.error(SafeErrorCode.of("pending_session_staged_register_failed"))
            return failure(PendingScanSessionCreationFailure.SAVE_IO_ERROR)
        }
        val session = PendingScanSession(
            sessionId = UUID.randomUUID().toString(),
            sourceType = request.sourceType.toDomainSourceType(),
            stagedPdfRef = stagedRef,
            displayName = metadata.displayName,
            pageCount = metadata.pageCount,
            fileSizeBytes = metadata.fileSizeBytes,
            requiresSignature = request.requiresSignature,
            status = PendingScanSessionStatus.READY_FOR_REVIEW,
            createdAt = now,
            updatedAt = now
        )
        try {
            pendingScanSessionRepository.upsertSession(session)
        } catch (cancellation: CancellationException) {
            withContext(NonCancellable) {
                stagedArtifacts.discardRegistered(stagedRef)
                pipeline.discard(artifact)
            }
            throw cancellation
        } catch (_: Exception) {
            stagedArtifacts.discardRegistered(stagedRef)
            pipeline.discard(artifact)
            privacyLogger.error(SafeErrorCode.of("pending_session_db_insert_failed"))
            return failure(PendingScanSessionCreationFailure.SESSION_SAVE_FAILED)
        }
        // The session now points at the registered copy, so the pipeline's own staged file is an
        // obsolete input like any other.
        pipeline.discard(artifact)
        return PendingScanSessionCreationResult.Success(session.sessionId, metadata.pageCount)
    }

    private fun PdfValidationError.toCreationFailure(): PendingScanSessionCreationFailure = when (this) {
        PdfValidationError.FileMissing -> PendingScanSessionCreationFailure.PDF_FILE_MISSING
        PdfValidationError.TooLarge -> PendingScanSessionCreationFailure.PDF_TOO_LARGE
        PdfValidationError.Empty -> PendingScanSessionCreationFailure.PDF_EMPTY
        PdfValidationError.TooManyPages -> PendingScanSessionCreationFailure.PDF_TOO_MANY_PAGES
        PdfValidationError.Unreadable -> PendingScanSessionCreationFailure.PDF_UNREADABLE
    }

    private fun com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType.toDomainSourceType() =
        when (this) {
            com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType.SCAN ->
                com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType.SCAN
            com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType.IMPORT ->
                com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType.IMPORT
        }

    private fun failure(reason: PendingScanSessionCreationFailure) =
        PendingScanSessionCreationResult.Failure(reason)
}
