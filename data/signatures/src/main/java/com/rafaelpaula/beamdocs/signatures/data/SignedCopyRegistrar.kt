package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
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
    private val checkDocumentCreationCapacity: CheckDocumentCreationCapacityUseCase,
    private val privacyLogger: PrivacyLogger
) {

    suspend fun capacity(): DocumentCreationCapacity = checkDocumentCreationCapacity()

    suspend fun register(
        sourceDocumentId: Long,
        stampedPdfPath: String,
        fileName: String,
        pageCount: Int,
        capacity: DocumentCreationCapacity
    ): SignedPdfOutcome {
        var pdfPath = stampedPdfPath
        var thumbnailPath: String? = null
        var committed = false
        return runCatching {
            val sizeBytes = (documentStore.validatePdf(pdfPath) as? PdfValidationResult.Valid)?.sizeBytes
            thumbnailPath = documentStore.generateThumbnail(pdfPath)
            val securePdf = documentStore.securePdf(pdfPath)
                ?: return discard(pdfPath, thumbnailPath)
            pdfPath = securePdf
            val creation = documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = sourceDocumentId,
                fileName = fileName,
                fileUri = securePdf,
                thumbnailUri = thumbnailPath,
                pageCount = pageCount,
                fileSizeBytes = sizeBytes,
                limit = capacity.limit
            )
            when (creation) {
                is DocumentCreationResult.Created -> {
                    committed = true
                    // Only a committed copy clears the flag on the original: a discarded attempt
                    // must leave the document still asking to be signed.
                    documentsRepository.updateRequiresSignature(sourceDocumentId, false)
                    SignedPdfOutcome.Success(
                        SignedPdfResult(documentsRepository.getDocument(creation.documentId))
                    )
                }
                DocumentCreationResult.LimitReached ->
                    discard(pdfPath, thumbnailPath, SignedPdfOutcome.LimitReached)
                is DocumentCreationResult.Committed,
                DocumentCreationResult.NotFound -> discard(pdfPath, thumbnailPath)
            }
        }.getOrElse { error ->
            // A committed row owns its artifacts from here on; only an attempt that never reached
            // one cleans up after itself.
            if (!committed) discard(pdfPath, thumbnailPath)
            if (error is CancellationException) throw error
            privacyLogger.error(SafeErrorCode.of("signed_copy_persist_failed"))
            SignedPdfOutcome.SaveFailed
        }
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
