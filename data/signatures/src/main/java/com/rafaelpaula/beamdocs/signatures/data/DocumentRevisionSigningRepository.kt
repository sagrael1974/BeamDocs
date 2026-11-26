package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionOutput
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionSignature
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElement
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableElementContent
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionElement
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionPageLayoutRules
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionSaveOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.committedSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.committedSnapshotOf
import com.rafaelpaula.beamdocs.signatures.domain.model.onDisplayPage
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * Saves and reopens editable revisions of one document. Unlike a signed copy this never creates a
 * row and never consumes capacity: the logical document is counted once, editing it at the limit
 * included.
 *
 * Every save renders from the immutable source and publishes through the revision commit, which
 * rejects a save started from an older revision. A signature already owned by the document is kept
 * by ref; a signature new to the session is copied into a snapshot the document owns from then on,
 * so changing or deleting the saved default never alters a committed revision.
 */
@Singleton
class DocumentRevisionSigningRepository @Inject constructor(
    private val documentsRepository: DocumentQueries,
    private val revisions: CommittedRevisionSource,
    private val renderer: RevisionRenderer,
    private val publisher: RevisionPublisher,
    private val savedSignatures: SavedSignatureRepository,
    private val privacyLogger: PrivacyLogger
) : DocumentRevisionRepository {

    override suspend fun loadRevision(documentId: Long): RevisionLoadOutcome {
        val document = documentsRepository.getDocument(documentId) ?: return RevisionLoadOutcome.DocumentMissing
        val committed = (revisions.read(documentId) as? CommittedRevisionRead.Read)?.revision
            ?: return RevisionLoadOutcome.Unreadable
        val bytes = committed.elements ?: return RevisionLoadOutcome.Loaded(
            EditableRevision(committed.revision, emptyList(), null, document.sourceLayout())
        )
        val decoded = try {
            EditableDocumentElementsCodec.decode(bytes, committed.source, committed.revision, document.pageCount)
        } finally {
            bytes.fill(0)
        }
        val payload = decoded?.takeIf { it.elements.ownsOnly(committed.signature) }
            ?: return RevisionLoadOutcome.Unreadable.also {
                privacyLogger.error(SafeErrorCode.of("revision_payload_rejected"))
            }
        // Until the editor shows a layout (page tools R3) it would edit and save the source order,
        // silently dropping the committed layout; such a revision does not open for editing yet.
        if (!payload.layout.isSource) {
            return RevisionLoadOutcome.Unreadable.also {
                privacyLogger.error(SafeErrorCode.of("revision_layout_not_editable"))
            }
        }
        return RevisionLoadOutcome.Loaded(
            EditableRevision(
                committed.revision, payload.elements.map { it.toRevisionElement() }, committed.signaturePng, payload.layout
            )
        )
    }

    override suspend fun saveRevision(
        documentId: Long,
        expectedRevision: Long,
        layout: PageLayout?,
        elements: List<RevisionElement>
    ): RevisionSaveOutcome {
        val document = documentsRepository.getDocument(documentId) ?: return RevisionSaveOutcome.DocumentMissing
        val committed = (revisions.read(documentId) as? CommittedRevisionRead.Read)?.revision
            ?: return RevisionSaveOutcome.SaveFailed
        // A save renders from the new elements; of the old payload it needs only whether one exists
        // and its page layout.
        val hasPayload = committed.elements != null
        val decodedLayout = committed.elements?.let { bytes ->
            try {
                EditableDocumentElementsCodec.decode(bytes, committed.source, committed.revision, document.pageCount)?.layout
            } finally {
                bytes.fill(0)
            }
        }
        if (committed.revision != expectedRevision) return RevisionSaveOutcome.Stale
        // A payload that does not decode may hold any layout, and a save without a layout (`null`,
        // until page tools R3) would silently drop a committed reorder or rotation, an empty save
        // included; both are refused before anything is rendered or published.
        if ((hasPayload && decodedLayout == null) || (layout == null && decodedLayout?.isSource == false)) {
            return RevisionSaveOutcome.SaveFailed.also {
                privacyLogger.error(SafeErrorCode.of("revision_layout_not_editable"))
            }
        }
        // A document without pages has nothing to lay out or place on.
        val sourceLayout = document.sourceLayout() ?: return RevisionSaveOutcome.InvalidPlacement
        val committedLayout = decodedLayout ?: sourceLayout
        val target = layout ?: sourceLayout
        if (target.pageCount != document.pageCount) return RevisionSaveOutcome.InvalidPlacement
        // P3-a: a page with an element keeps its committed rotation; it may move (K2).
        if (!RevisionPageLayoutRules.keepsRotationOfPagesWithElements(
                committedLayout, target, elements.map { it.placement.pageIndex }
            )
        ) {
            return RevisionSaveOutcome.InvalidPlacement
        }
        if (RevisionPageLayoutRules.isReset(elements, target)) return reset(document, committed)

        val signatureElement = elements.filter { it.content is StampContent.Signature }
        if (signatureElement.size > 1) return RevisionSaveOutcome.InvalidPlacement
        val signature = signatureElement.singleOrNull()?.let { element ->
            signatureOf(element.content as StampContent.Signature, committed) ?: return RevisionSaveOutcome.SignatureMissing
        }
        // The same validation the payload will meet, before anything is rendered.
        val preview = elements.toPayload(document, committed, target, expectedRevision + 1, committed.signature ?: PLACEHOLDER)
        if (preview?.isValid() != true) return RevisionSaveOutcome.InvalidPlacement

        val inMemory = signature?.let { mapOf(it.ref to it.png) }.orEmpty()
        // Elements keep source pages in the payload (K2); the output shows them on the display page.
        val stamps = elements.map { element -> element.stamp.let { it.copy(placement = it.placement.onDisplayPage(target)) } }
        val rendered = renderer.render(documentId, document.fileName, target, stamps, inMemory)
        val output = when (rendered) {
            is RenderedRevision.Failed -> return rendered.outcome.toSaveOutcome()
            is RenderedRevision.Rendered -> rendered
        }
        val request = DocumentRevisionCommit(
            documentId = documentId,
            expectedRevision = expectedRevision,
            output = DocumentRevisionOutput.Edited(
                currentPdfSourcePath = output.pdfPath,
                thumbnailSourcePath = output.thumbnailPath,
                signature = signature?.commit ?: RevisionSignature.None,
                payload = { revision, snapshot ->
                    elements.toPayload(document, committed, target, revision, snapshot ?: PLACEHOLDER)
                        ?.takeIf { it.isValid() }
                        ?.let(EditableDocumentElementsCodec::encode)
                }
            ),
            clearsSignatureRequest = signature != null
        )
        return publish(request, listOfNotNull(output.pdfPath, output.thumbnailPath))
    }

    private suspend fun reset(document: DocumentItem, committed: CommittedRevision): RevisionSaveOutcome {
        // A new empty session has nothing to save; only an edited document can return to its source.
        if (committed.elements == null) return RevisionSaveOutcome.InvalidPlacement
        val thumbnail = renderer.sourceThumbnail(document.id)
        val request = DocumentRevisionCommit(
            documentId = document.id,
            expectedRevision = committed.revision,
            output = DocumentRevisionOutput.Reset(thumbnail),
            clearsSignatureRequest = false
        )
        return publish(request, listOfNotNull(thumbnail))
    }

    private suspend fun publish(request: DocumentRevisionCommit, outputs: List<String>): RevisionSaveOutcome {
        val outcome = try {
            publisher.publish(request)
        } catch (cancellation: CancellationException) {
            renderer.discard(outputs)
            throw cancellation
        } catch (_: Exception) {
            DocumentRevisionOutcome.Failed
        }
        if (outcome !is DocumentRevisionOutcome.Committed) renderer.discard(outputs)
        return when (outcome) {
            is DocumentRevisionOutcome.Committed -> RevisionSaveOutcome.Saved(outcome.revision, refreshed(request.documentId))
            DocumentRevisionOutcome.Stale -> RevisionSaveOutcome.Stale
            DocumentRevisionOutcome.DocumentMissing -> RevisionSaveOutcome.DocumentMissing
            DocumentRevisionOutcome.Failed -> RevisionSaveOutcome.SaveFailed.also {
                privacyLogger.error(SafeErrorCode.of("revision_publish_failed"))
            }
        }
    }

    /** The revision is committed; a failed refresh must not be reported as a failed save. */
    private suspend fun refreshed(documentId: Long): DocumentItem? = try {
        documentsRepository.getDocument(documentId)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        privacyLogger.error(SafeErrorCode.of("revision_read_after_commit_failed"))
        null
    }

    private suspend fun signatureOf(content: StampContent.Signature, committed: CommittedRevision): SessionSignature? {
        if (content.ref.isBlank()) return null
        val snapshot = committedSnapshotOf(content)
        if (snapshot != null) {
            // Only the snapshot this document owns can be kept; any other ref is not ours to stamp.
            if (snapshot != committed.signature) return null
            val png = committed.signaturePng ?: return null
            return SessionSignature(content.ref, png, RevisionSignature.Keep)
        }
        val png = savedSignatures.loadSignatureBytes(content.ref) ?: return null
        return SessionSignature(content.ref, png, RevisionSignature.New(png))
    }

    private fun List<RevisionElement>.toPayload(
        document: DocumentItem,
        committed: CommittedRevision,
        layout: PageLayout,
        revision: Long,
        snapshot: DocumentThumbnailRef
    ): EditableDocumentElements? = try {
        EditableDocumentElements(
            source = committed.source,
            revision = revision,
            pageCount = document.pageCount,
            layout = layout,
            elements = map { element ->
                EditableDocumentElement(
                    id = element.id,
                    content = when (val content = element.content) {
                        is StampContent.Signature -> EditableElementContent.Signature(snapshot)
                        is StampContent.Text -> EditableElementContent.Text(content.text, content.kind)
                    },
                    placement = element.placement,
                    aspectRatio = element.aspectRatio
                )
            }
        )
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun DocumentItem.sourceLayout(): PageLayout? = pageCount.takeIf { it > 0 }?.let(PageLayout::identity)

    private fun List<EditableDocumentElement>.ownsOnly(signature: DocumentThumbnailRef?): Boolean =
        all { element ->
            val content = element.content
            content !is EditableElementContent.Signature || content.snapshot == signature
        }

    private fun EditableDocumentElement.toRevisionElement(): RevisionElement = RevisionElement(
        id = id,
        content = when (val value = content) {
            is EditableElementContent.Signature -> committedSignature(value.snapshot)
            is EditableElementContent.Text -> StampContent.Text(value.text, value.kind)
        },
        placement = placement,
        aspectRatio = aspectRatio
    )

    private fun SignedPdfOutcome.toSaveOutcome(): RevisionSaveOutcome = when (this) {
        SignedPdfOutcome.SignatureMissing -> RevisionSaveOutcome.SignatureMissing
        SignedPdfOutcome.InvalidPlacement -> RevisionSaveOutcome.InvalidPlacement
        SignedPdfOutcome.TooLarge -> RevisionSaveOutcome.TooLarge
        SignedPdfOutcome.TooManyPages -> RevisionSaveOutcome.TooManyPages
        SignedPdfOutcome.UnreadablePdf -> RevisionSaveOutcome.UnreadablePdf
        SignedPdfOutcome.DocumentMissing -> RevisionSaveOutcome.DocumentMissing
        SignedPdfOutcome.SaveFailed -> RevisionSaveOutcome.SaveFailed
    }

    private class SessionSignature(val ref: String, val png: ByteArray, val commit: RevisionSignature)

    private companion object {
        /** Stands in for a snapshot not reserved yet; validation does not depend on its identity. */
        val PLACEHOLDER = DocumentThumbnailRef(ArtifactId("00000000-0000-4000-8000-000000000000"))
    }
}
