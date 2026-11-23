package com.rafaelpaula.beamdocs.documents.data.staging

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreator
import com.rafaelpaula.beamdocs.documents.data.artifact.CommitArtifactSource
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitFailure
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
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
 * PDF, and adopts that PDF through [DocumentArtifactCommitter] in the same commit as the session
 * row. The repository-owned IO dispatcher covers the capacity read; the committer owns its own.
 */
@Singleton
class DataPendingScanSessionCreator @Inject constructor(
    private val pipeline: PendingScanArtifactPipeline,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val committer: DocumentArtifactCommitter,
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

    /**
     * Adopts the staged PDF under a fresh `STAGED_PDF` ref and writes the session that owns it in
     * one commit (SEC2h-a): the ref is reserved and journalled before the copy, and the session row
     * and the journal close share one transaction. A kill between the copy and that transaction
     * leaves an open journal row, which recovery takes back once no session names the ref.
     *
     * The committer takes the reserved copy back on every exit that does not commit. Nothing here
     * removes a ref: after a committed row that would delete a live session's PDF. What stays this
     * method's job is the pipeline's plaintext, which goes on every path, cancellation included.
     */
    private suspend fun persist(
        request: PendingScanSessionCreationRequest,
        artifact: PreparedPendingScanArtifact,
        metadata: PendingScanArtifactMetadata
    ): PendingScanSessionCreationResult {
        val now = clock.millis()
        val sessionId = UUID.randomUUID().toString()
        val sources = listOf(CommitArtifactSource.File(ArtifactKind.STAGED_PDF, artifact.stagedPdfPath))
        val committed = try {
            committer.commitArtifacts(sources) { refs ->
                val session = PendingScanSession(
                    sessionId = sessionId,
                    sourceType = request.sourceType.toDomainSourceType(),
                    // Exactly the encoded ref: recovery's owner check compares this string.
                    stagedPdfRef = ArtifactRefCodec.encode(refs.single()),
                    displayName = metadata.displayName,
                    pageCount = metadata.pageCount,
                    fileSizeBytes = metadata.fileSizeBytes,
                    requiresSignature = request.requiresSignature,
                    status = PendingScanSessionStatus.READY_FOR_REVIEW,
                    createdAt = now,
                    updatedAt = now
                )
                pendingScanSessionRepository.upsertSession(session)
                session
            }
        } catch (cancellation: CancellationException) {
            // Rolled back: the committer already took the copy back. Committed: the session keeps
            // it. Either way only the pipeline's plaintext is left to clean up here.
            withContext(NonCancellable) { pipeline.discard(artifact) }
            throw cancellation
        } catch (_: Exception) {
            pipeline.discard(artifact)
            privacyLogger.error(SafeErrorCode.of(SESSION_WRITE_FAILED))
            return failure(PendingScanSessionCreationFailure.SESSION_SAVE_FAILED)
        }
        // Committed or not, the pipeline's own files are obsolete inputs now.
        pipeline.discard(artifact)
        return when (committed) {
            is DocumentCommitResult.Committed ->
                PendingScanSessionCreationResult.Success(committed.value.sessionId, metadata.pageCount)
            is DocumentCommitResult.Failed -> {
                val reason = committed.reason.toCreationFailure()
                privacyLogger.error(
                    SafeErrorCode.of(
                        if (reason == PendingScanSessionCreationFailure.SAVE_IO_ERROR) STAGED_COPY_FAILED
                        else SESSION_WRITE_FAILED
                    )
                )
                failure(reason)
            }
        }
    }

    private fun DocumentCommitFailure.toCreationFailure(): PendingScanSessionCreationFailure = when (this) {
        DocumentCommitFailure.RESERVATION_FAILED,
        DocumentCommitFailure.COPY_FAILED -> PendingScanSessionCreationFailure.SAVE_IO_ERROR
        DocumentCommitFailure.ROW_NOT_WRITTEN -> PendingScanSessionCreationFailure.SESSION_SAVE_FAILED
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

    private companion object {
        const val STAGED_COPY_FAILED = "pending_session_staged_register_failed"
        const val SESSION_WRITE_FAILED = "pending_session_db_insert_failed"
    }
}
