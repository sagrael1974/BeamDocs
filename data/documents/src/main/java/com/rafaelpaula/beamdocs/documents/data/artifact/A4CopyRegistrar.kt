package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyRejection
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentA4CopyWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/**
 * Turns a document that is not A4 into a committed A4 copy.
 *
 * It owns the destructive half of the A4 flow: the normalised file, its thumbnail and its secured
 * location all exist on disk before the row that owns them, so every exit that does not commit a
 * row deletes exactly what it created — and none of them ever touches the source artifact, which
 * a caller keeps whether the copy succeeds or not.
 *
 * **Deliberately not generalised with `SignedCopyRegistrar` in `:data:signatures`.** The two share
 * the same shape — a `committed` flag plus one `discard()` helper — but differ in input (a produced
 * output here, an already-stamped file there) and in sink (`createDocumentWithinLimit` here,
 * `saveSignedCopyWithinLimit` there). Signatures are a protected area; merging ~20 common lines
 * would put one implementation in front of two different commit semantics. They converge on their
 * own once both go through the artifact committer.
 *
 * **Dispatcher:** this class owns [CoroutineDispatchers.io] for store, renderer, validation, cleanup
 * and commit work. The caller does not pick it.
 */
@Singleton
class A4CopyRegistrar @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
    private val pdfA4Normalizer: PdfA4Normalizer,
    private val eligibilityInspector: A4CopyEligibilityInspector,
    private val dispatchers: CoroutineDispatchers
) : DocumentA4CopyWriter {

    override suspend fun isA4CopyEligible(document: DocumentItem): Boolean =
        withContext(dispatchers.io) {
            eligibilityInspector.isEligible(document)
        }

    override suspend fun createA4Copy(
        source: DocumentItem,
        limit: DocumentCreationLimit
    ): A4CopyOutcome = withContext(dispatchers.io) {
        createA4CopyOnIo(source, limit)
    }

    private suspend fun createA4CopyOnIo(
        source: DocumentItem,
        limit: DocumentCreationLimit
    ): A4CopyOutcome {
        val sourcePdfPath = source.pdfPath ?: return rejected(A4CopyRejection.SourceUnavailable)

        val copyFileName = a4CopyFileName(source.fileName)
        var normalizedPath: String? = null
        val normalization = try {
            documentStore.withReadablePdfSuspending(
                sourcePdfPath,
                ReadablePdfPurpose.VALIDATION
            ) { readablePdf ->
                val outputFile = documentStore.createDocumentFile(copyFileName)
                normalizedPath = outputFile.absolutePath
                pdfA4Normalizer.normalize(readablePdf, outputFile, PdfLayoutPolicy.A4PortraitFit)
            }
        } catch (cancellation: CancellationException) {
            // Cancellation is not a business outcome: clean up what already exists on disk, then
            // let the caller's scope die instead of reporting a failed copy it never asked about.
            normalizedPath?.let(documentStore::deleteArtifact)
            throw cancellation
        } catch (_: Exception) {
            normalizedPath?.let(documentStore::deleteArtifact)
            return rejected(A4CopyRejection.NormalizationFailed)
        } ?: return rejected(A4CopyRejection.SourceUnavailable)

        if (normalization is PdfA4NormalizationResult.Failure) {
            normalizedPath?.let(documentStore::deleteArtifact)
            return rejected(A4CopyRejection.NormalizationFailed)
        }

        val outputPath = normalizedPath ?: return rejected(A4CopyRejection.OutputMissing)
        val validation = documentStore.validatePdf(outputPath)
        if (validation !is PdfValidationResult.Valid) {
            documentStore.deleteArtifact(outputPath)
            return rejected(A4CopyRejection.ValidationFailed)
        }

        val thumbnailPath = documentStore.generateThumbnail(outputPath)
        val securePdfPath = documentStore.securePdf(outputPath)
        if (securePdfPath == null) {
            documentStore.deleteArtifact(outputPath)
            thumbnailPath?.let(documentStore::deleteArtifact)
            return rejected(A4CopyRejection.SecureStoreFailed)
        }

        val creation = try {
            documentsRepository.createDocumentWithinLimit(
                request = DocumentCreationRequest(
                    fileName = copyFileName,
                    fileUri = securePdfPath,
                    thumbnailUri = thumbnailPath,
                    pageCount = validation.pageCount,
                    fileSizeBytes = validation.sizeBytes,
                    requiresSignature = false,
                    sourceType = source.sourceType
                ),
                limit = limit
            )
        } catch (cancellation: CancellationException) {
            discard(securePdfPath, thumbnailPath)
            throw cancellation
        } catch (_: Exception) {
            discard(securePdfPath, thumbnailPath)
            return rejected(A4CopyRejection.SaveFailed)
        }

        return when (creation) {
            is DocumentCreationResult.Created -> A4CopyOutcome.Created(creation.documentId)
            DocumentCreationResult.LimitReached -> {
                discard(securePdfPath, thumbnailPath)
                rejected(A4CopyRejection.LimitReached)
            }
            is DocumentCreationResult.Committed,
            DocumentCreationResult.NotFound -> {
                discard(securePdfPath, thumbnailPath)
                rejected(A4CopyRejection.SaveFailed)
            }
        }
    }

    private fun discard(pdfPath: String, thumbnailPath: String?) {
        documentStore.deleteArtifact(pdfPath)
        thumbnailPath?.let(documentStore::deleteArtifact)
    }

    private fun rejected(reason: A4CopyRejection): A4CopyOutcome = A4CopyOutcome.Rejected(reason)

    private fun a4CopyFileName(fileName: String): String {
        val currentName = DisplayNameFormatter.fromPdfFileName(fileName)
        return FileNamingUtils.sanitizePdfFileName("$currentName - A4.pdf")
    }
}
