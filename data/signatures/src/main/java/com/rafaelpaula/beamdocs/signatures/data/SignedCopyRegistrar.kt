package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentCreationCapacity
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfResult
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a stamped signed PDF into a committed document row.
 *
 * It exists apart from the signing repository because it is the destructive half of signing: the
 * signed file is on disk before the row that owns it, so every exit that does not commit a row has
 * to delete what it created. That is the part worth testing on its own — the stamping half needs a
 * `PdfRenderer` and cannot run in a unit test at all.
 *
 * [capacity] is exposed separately so the caller can refuse a full library *before* rasterising a
 * document it would then have to throw away.
 */
@Singleton
class SignedCopyRegistrar @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val documentsRepository: DocumentsRepository,
    private val artifactCommitter: SignedCopyArtifactCommitter,
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val privacyLogger: PrivacyLogger
) {

    suspend fun capacity(): DocumentCreationCapacity = checkDocumentCreationCapacity()

    suspend fun register(
        sourceDocumentId: Long,
        stampedPdfPath: String,
        sourceFileName: String,
        pageCount: Int,
        capacity: DocumentCreationCapacity
    ): SignedPdfOutcome {
        val validation = try {
            documentStore.validatePdf(stampedPdfPath) as? PdfValidationResult.Valid
        } catch (cancellation: CancellationException) {
            documentStore.deleteArtifact(stampedPdfPath)
            throw cancellation
        } catch (_: Exception) {
            documentStore.deleteArtifact(stampedPdfPath)
            privacyLogger.error(SafeErrorCode.of("signed_copy_validation_failed"))
            return SignedPdfOutcome.SaveFailed
        } ?: run {
            documentStore.deleteArtifact(stampedPdfPath)
            return SignedPdfOutcome.SaveFailed
        }
        val thumbnailPath = try {
            documentStore.generateThumbnail(stampedPdfPath)
        } catch (cancellation: CancellationException) {
            documentStore.deleteArtifact(stampedPdfPath)
            throw cancellation
        } catch (_: Exception) {
            documentStore.deleteArtifact(stampedPdfPath)
            privacyLogger.error(SafeErrorCode.of("signed_copy_thumbnail_failed"))
            return SignedPdfOutcome.SaveFailed
        }
        var declined: SignedPdfOutcome = SignedPdfOutcome.SaveFailed
        val commit = try {
            artifactCommitter.commit(stampedPdfPath, thumbnailPath) { pdfRef, thumbnailRef ->
                when (
                    val creation = documentsRepository.saveSignedCopyWithinLimit(
                        sourceDocumentId = sourceDocumentId,
                        fileName = SignedCopyNaming.storedName(sourceFileName),
                        fileUri = pdfRef,
                        thumbnailUri = thumbnailRef,
                        pageCount = pageCount,
                        fileSizeBytes = validation.sizeBytes,
                        limit = capacity.limit
                    )
                ) {
                    is DocumentCreationResult.Created -> {
                        // The original flag and the copy row share the commit transaction. A copy
                        // that exists therefore never leaves the original falsely pending signing.
                        documentsRepository.updateRequiresSignature(sourceDocumentId, false)
                        creation.documentId
                    }
                    DocumentCreationResult.LimitReached -> {
                        declined = SignedPdfOutcome.LimitReached
                        null
                    }
                    is DocumentCreationResult.Committed,
                    DocumentCreationResult.NotFound -> null
                }
            }
        } catch (cancellation: CancellationException) {
            discard(stampedPdfPath, thumbnailPath)
            throw cancellation
        } catch (_: Exception) {
            discard(stampedPdfPath, thumbnailPath)
            privacyLogger.error(SafeErrorCode.of("signed_copy_persist_failed"))
            return SignedPdfOutcome.SaveFailed
        }

        return when (commit) {
            is SignedCopyCommitResult.Committed -> SignedPdfOutcome.Success(
                SignedPdfResult(loadCommittedDocument(commit.documentId))
            )
            SignedCopyCommitResult.ArtifactWriteFailed -> {
                discard(stampedPdfPath, thumbnailPath)
                SignedPdfOutcome.SaveFailed
            }
            SignedCopyCommitResult.RowNotWritten -> {
                discard(stampedPdfPath, thumbnailPath)
                declined
            }
        }
    }

    private suspend fun loadCommittedDocument(documentId: Long) = try {
        documentsRepository.getDocument(documentId)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        // The commit has already closed its intent. Reporting it as a save failure would lie and
        // invite a second signed copy, while the nullable result lets the host refresh normally.
        privacyLogger.error(SafeErrorCode.of("signed_copy_read_after_commit_failed"))
        null
    }

    private fun discard(
        pdfPath: String,
        thumbnailPath: String?,
        outcome: SignedPdfOutcome = SignedPdfOutcome.SaveFailed
    ): SignedPdfOutcome {
        documentStore.deleteArtifact(pdfPath)
        thumbnailPath?.let(documentStore::deleteArtifact)
        return outcome
    }
}
