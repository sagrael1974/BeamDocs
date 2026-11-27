package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevision
import com.rafaelpaula.beamdocs.documents.data.artifact.CommittedRevisionRead
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one decode of a committed revision payload: the revision load, the revision save and the
 * editing base read it the same way. `null` when there is no payload or it does not decode. The
 * decrypted bytes are wiped either way.
 */
internal fun CommittedRevision.decodePayload(pageCount: Int): EditableDocumentElements? {
    val bytes = elements ?: return null
    return try {
        EditableDocumentElementsCodec.decode(bytes, source, revision, pageCount)
    } finally {
        bytes.fill(0)
    }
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
    private val revisions: CommittedRevisionSource
) : CommittedLayoutSource {
    override suspend fun read(documentId: Long): CommittedLayout {
        val document = documents.getDocument(documentId) ?: return CommittedLayout.Source
        val committed = (revisions.read(documentId) as? CommittedRevisionRead.Read)?.revision
            ?: return CommittedLayout.Source
        // The layout read needs no signature; the decrypted snapshot is wiped at once.
        committed.signaturePng?.fill(0)
        if (committed.elements == null) return CommittedLayout.Source
        val layout = committed.decodePayload(document.pageCount)?.layout ?: return CommittedLayout.Unreadable
        return if (layout.isSource) CommittedLayout.Source else CommittedLayout.Applied(committed.revision, layout)
    }
}
