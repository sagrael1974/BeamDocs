package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionReader
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayoutQuery
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import javax.inject.Inject
import javax.inject.Singleton

/** What a committed revision's payload holds; see [readPayload]. */
internal sealed interface CommittedPayload {
    /** No payload: nothing beyond the source was committed, so the layout is the source layout (K1). */
    data object None : CommittedPayload

    class Decoded(val payload: EditableDocumentElements) : CommittedPayload {
        override fun toString(): String = "Decoded(redacted)"
    }

    /** A payload that does not decode: it may hold any layout and any elements. */
    data object Undecodable : CommittedPayload
}

/**
 * The one read of a committed revision payload: the revision load, the revision save and the
 * editing base read it the same way, and "no payload is the source layout, not a damaged payload"
 * is decided in [classifyCommittedPayload] only. The decrypted bytes are wiped either way.
 */
internal fun CommittedRevision.readPayload(pageCount: Int): CommittedPayload =
    try {
        classifyCommittedPayload(elements, source, revision, pageCount)
    } finally {
        elements?.fill(0)
    }

/**
 * The none / decoded / undecodable classification of decrypted payload bytes, shared by
 * [readPayload] and the layout-only read [CommittedLayoutReader.read]. It never wipes: each
 * buffer's owner does.
 */
internal fun classifyCommittedPayload(
    bytes: ByteArray?,
    source: DocumentPdfRef,
    revision: Long,
    pageCount: Int
): CommittedPayload {
    bytes ?: return CommittedPayload.None
    return EditableDocumentElementsCodec.decode(bytes, source, revision, pageCount)
        ?.let(CommittedPayload::Decoded)
        ?: CommittedPayload.Undecodable
}

/** The page layout a document's committed revision carries. */
sealed interface CommittedLayout {
    /**
     * Nothing committed beyond the source, the source layout, or a revision that does not read
     * (missing document, unreadable row or asset): the raw source is the base, as before page tools
     * R3a. Such a revision does not open in Fill either (`loadRevision` is `Unreadable`).
     */
    data object Source : CommittedLayout

    /** A reordered or rotated revision. */
    class Applied(val revision: Long, val layout: PageLayout) : CommittedLayout {
        override fun toString(): String = "Applied(revision=$revision, $layout)"
    }

    /** A payload that does not decode: it may hold any layout, so no base is shown. */
    data object Unreadable : CommittedLayout
}

/** The signing-local view of the committed layout, so the editing base is testable without Room. */
fun interface CommittedLayoutSource {
    suspend fun read(documentId: Long): CommittedLayout
}

@Singleton
class CommittedLayoutReader @Inject constructor(
    private val documents: DocumentQueries,
    private val revisions: CommittedRevisionSource,
    private val revisionReader: DocumentRevisionReader
) : CommittedLayoutSource, CommittedPageLayoutQuery {
    override suspend fun read(documentId: Long): CommittedLayout {
        val document = documents.getDocument(documentId) ?: return CommittedLayout.Source
        val committed = (revisions.read(documentId) as? CommittedRevisionRead.Read)?.revision
            ?: return CommittedLayout.Source
        // The layout read needs no signature; the decrypted snapshot is wiped at once.
        committed.signaturePng?.fill(0)
        val payload = committed.readPayload(document.pageCount)
        if (payload == CommittedPayload.Undecodable) return CommittedLayout.Unreadable
        return payload.nonSourceLayout()?.let { CommittedLayout.Applied(committed.revision, it) }
            ?: CommittedLayout.Source
    }

    /**
     * Page tools R3c: the layout of exactly [expectedRevision], decoded inside the borrowed payload
     * read, so the decrypted bytes never leave the IO context and the signature is never read.
     * Another revision, a wrong [pageCount] or a payload that does not decode is
     * [CommittedPageLayout.Unknown]. No document lookup: the caller names the page count it shows.
     */
    override suspend fun read(documentId: Long, expectedRevision: Long, pageCount: Int): CommittedPageLayout =
        revisionReader.withLayoutPayload(documentId) { revision, source, payload ->
            if (revision != expectedRevision) return@withLayoutPayload CommittedPageLayout.Unknown
            val read = classifyCommittedPayload(payload, source, revision, pageCount)
            if (read == CommittedPayload.Undecodable) return@withLayoutPayload CommittedPageLayout.Unknown
            read.nonSourceLayout()?.let(CommittedPageLayout::Applied) ?: CommittedPageLayout.Source
        }
}

/**
 * The reordered or rotated layout a readable payload commits, or `null` when it commits the source
 * layout (no payload, or a decoded source-order layout). Both reads decide "source or applied" here;
 * each maps [CommittedPayload.Undecodable] itself before asking.
 */
private fun CommittedPayload.nonSourceLayout(): PageLayout? =
    (this as? CommittedPayload.Decoded)?.payload?.layout?.takeUnless { it.isSource }
