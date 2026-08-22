package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Renders the preview of a finalized scan, and owns the file it produced until someone adopts it.
 *
 * Split out of [PendingScanDocumentRegistrar] because the two answer different questions: this one
 * knows where the pixels come from, the registrar knows what a document row is worth. Neither needs
 * the other's dependencies.
 *
 * **Two sources, one order.** The staged artifact is the source, read through
 * [DocumentArtifactStore] rather than as a path. A session that still holds a legacy staged locator
 * has had that file consumed by its own promotion - `securePdf` encrypts and deletes the plaintext -
 * so for those the identical bytes are taken from the promoted copy instead. Both locators are
 * resolved here; neither shape ever leaves the data layer.
 *
 * **A failed render is not an error.** Every branch that cannot produce a preview returns `null`,
 * and the save carries on without one.
 *
 * **Dispatcher:** [CoroutineDispatchers.io] for the renderer and the cleanup; the artifact store
 * owns its own.
 */
@Singleton
class PendingScanThumbnailRenderer @Inject constructor(
    private val artifactStore: DocumentArtifactStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    /**
     * Renders a preview of [staged], falling back to [documentPdfLocator] when the staged artifact
     * is no longer readable. The returned file belongs to the caller until it is adopted or
     * [discard]ed.
     */
    suspend fun render(staged: StagedPdfRef?, documentPdfLocator: String): String? = try {
        fromStagedArtifact(staged) ?: fromPromotedCopy(documentPdfLocator)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        warnRenderFailed()
        null
    }

    /**
     * [NonCancellable] because one of its callers is the cancellation branch itself: a render no row
     * will ever own has to go even when the scope that asked for it is dying.
     */
    suspend fun discard(renderedPath: String?) {
        renderedPath ?: return
        withContext(NonCancellable + dispatchers.io) { documentStore.deleteArtifact(renderedPath) }
    }

    private suspend fun fromStagedArtifact(staged: StagedPdfRef?): String? {
        staged ?: return null
        val read = artifactStore.withReadableArtifact(staged, ReadablePdfPurpose.THUMBNAIL) { pdf ->
            documentStore.generateThumbnail(pdf.absolutePath)
        }
        return when (read) {
            is ArtifactReadResult.Success -> read.value
            ArtifactReadResult.Missing, is ArtifactReadResult.Failed -> null
        }
    }

    private suspend fun fromPromotedCopy(documentPdfLocator: String): String? {
        // A pre-ref pending session can still yield the encrypted path returned by `securePdf`.
        // `DocumentArtifactPaths` intentionally refuses legacy document-PDF columns, so accept a
        // non-ref locator only in this private compatibility fallback; it never crosses the layer.
        val promoted = artifactPaths.pdfPath(documentPdfLocator)
            ?: documentPdfLocator.takeUnless(ArtifactRefCodec::looksLikeRef)
            ?: return null.also { warnRenderFailed() }
        return withContext(dispatchers.io) { documentStore.generateThumbnail(promoted) }
            ?: null.also { warnRenderFailed() }
    }

    private fun warnRenderFailed() {
        privacyLogger.warn(SafeErrorCode.of("pending_session_thumbnail_failed"))
    }
}
