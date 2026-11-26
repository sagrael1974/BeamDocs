package com.rafaelpaula.beamdocs.signatures.data

import android.os.SystemClock
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** The signing-local view of the revision commit, so the save policy is testable without Room. */
fun interface RevisionPublisher {
    suspend fun publish(request: DocumentRevisionCommit): DocumentRevisionOutcome
}

/** The signing-local view of the committed revision read. */
fun interface CommittedRevisionSource {
    suspend fun read(documentId: Long): CommittedRevisionRead
}

/** The half of a revision save that needs `PdfRenderer` and files. */
interface RevisionRenderer {
    /**
     * Applies [layout] to the source and stamps [stamps] onto the result; stamp page indices are
     * output (display) pages. The output and its thumbnail are the caller's to discard.
     */
    suspend fun render(
        documentId: Long,
        outputName: String,
        layout: PageLayout,
        stamps: List<PlacedStamp>,
        inMemorySignatures: Map<String, ByteArray>
    ): RenderedRevision

    /** A fresh thumbnail of the source, for a revision that returns to it; `null` when none renders. */
    suspend fun sourceThumbnail(documentId: Long): String?

    suspend fun discard(paths: List<String>)
}

sealed interface RenderedRevision {
    class Rendered(val pdfPath: String, val thumbnailPath: String?) : RenderedRevision {
        override fun toString(): String = "Rendered(redacted)"
    }

    data class Failed(val outcome: SignedPdfOutcome) : RenderedRevision
}

@Singleton
class DefaultRevisionPublisher @Inject constructor(
    private val committer: DocumentRevisionCommitter
) : RevisionPublisher {
    override suspend fun publish(request: DocumentRevisionCommit): DocumentRevisionOutcome =
        committer.commit(request)
}

@Singleton
class DefaultCommittedRevisionSource @Inject constructor(
    private val reader: DocumentRevisionReader
) : CommittedRevisionSource {
    override suspend fun read(documentId: Long): CommittedRevisionRead = reader.read(documentId)
}

/**
 * Renders a revision from the immutable source, never from the current result, so a repeated save
 * cannot stamp an element twice. The decrypted source is only visible inside its readable scope.
 */
@Singleton
class PdfRevisionRenderer @Inject constructor(
    private val pdfAccess: DocumentPdfAccess,
    private val stamper: SourcePdfStamper,
    private val documentStore: SecureDocumentStore,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : RevisionRenderer {

    override suspend fun render(
        documentId: Long,
        outputName: String,
        layout: PageLayout,
        stamps: List<PlacedStamp>,
        inMemorySignatures: Map<String, ByteArray>
    ): RenderedRevision = producedOn(dispatchers.io, discard = ::discardRendered) {
        val startMs = SystemClock.elapsedRealtime()
        val stamped = try {
            // EDITOR is the raw source: the layout is applied here on every save, never twice.
            val read = pdfAccess.withPdf(documentId, DocumentPdfPurpose.EDITOR) { source ->
                stamper.stamp(source, outputName, layout, stamps, startMs, inMemorySignatures)
            }
            (read as? DocumentPdfReadResult.Read)?.value ?: StampedPdf.Failed(SignedPdfOutcome.UnreadablePdf)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            privacyLogger.error(SafeErrorCode.of("revision_pdf_render_failed"))
            StampedPdf.Failed(SignedPdfOutcome.UnreadablePdf)
        }
        when (stamped) {
            is StampedPdf.Failed -> RenderedRevision.Failed(stamped.outcome)
            is StampedPdf.Stamped -> adopt(stamped.outputPath)
        }
    }

    override suspend fun sourceThumbnail(documentId: Long): String? = producedOn(
        dispatchers.io,
        discard = { path -> path?.let(documentStore::deleteArtifact) }
    ) {
        try {
            val read = pdfAccess.withPdf(documentId, DocumentPdfPurpose.EDITOR) { source ->
                documentStore.generateThumbnail(source.absolutePath)
            }
            (read as? DocumentPdfReadResult.Read)?.value
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            privacyLogger.error(SafeErrorCode.of("revision_source_thumbnail_failed"))
            null
        }
    }

    override suspend fun discard(paths: List<String>) = withContext(dispatchers.io) {
        paths.forEach { path -> runCatchingNonSuspending { documentStore.deleteArtifact(path) } }
    }

    private fun discardRendered(rendered: RenderedRevision) {
        if (rendered is RenderedRevision.Rendered) {
            listOfNotNull(rendered.pdfPath, rendered.thumbnailPath).forEach(documentStore::deleteArtifact)
        }
    }

    /** A stamped file is published only once it reopens as a PDF; its thumbnail is best effort. */
    private fun adopt(pdfPath: String): RenderedRevision {
        val valid = try {
            documentStore.validatePdf(pdfPath) is PdfValidationResult.Valid
        } catch (_: Exception) {
            false
        }
        if (!valid) {
            documentStore.deleteArtifact(pdfPath)
            privacyLogger.error(SafeErrorCode.of("revision_pdf_validation_failed"))
            return RenderedRevision.Failed(SignedPdfOutcome.SaveFailed)
        }
        val thumbnail = try {
            documentStore.generateThumbnail(pdfPath)
        } catch (_: Exception) {
            privacyLogger.error(SafeErrorCode.of("revision_thumbnail_failed"))
            null
        }
        return RenderedRevision.Rendered(pdfPath, thumbnail)
    }
}

/**
 * Runs [produce] on [context] and returns the plaintext output it made. `withContext` drops a
 * finished result when the caller was cancelled meanwhile, and nobody else knows the paths then,
 * so that output is handed to [discard] instead of being left on disk.
 */
internal suspend fun <T> producedOn(
    context: CoroutineContext,
    discard: suspend (T) -> Unit,
    produce: suspend () -> T
): T {
    var produced: T? = null
    try {
        return withContext(context) { produce().also { produced = it } }
    } catch (cancellation: CancellationException) {
        produced?.let { output -> withContext(NonCancellable) { suspendRunCatching { discard(output) } } }
        throw cancellation
    }
}
