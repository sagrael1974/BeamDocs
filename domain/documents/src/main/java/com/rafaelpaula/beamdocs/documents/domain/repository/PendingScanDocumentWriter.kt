package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef

/**
 * Turns a finalized scan session into the pending document row that owns its artifacts.
 *
 * The whole staged-to-document handoff lives behind this one call: promoting the staged PDF,
 * rendering the thumbnail, adopting both under refs and writing the row that names them. It is one
 * call on purpose - a caller that promoted the PDF itself would have to hold the locator the
 * promotion produced, and for a session created before the ref shape that locator is a file path.
 * Nothing above the data layer ever holds it now.
 *
 * What comes back is a [PendingScanDocumentResult]: an id and a typed thumbnail ref, or the reason
 * no row exists. Every artifact a failed attempt created is taken back before it returns, so the
 * caller has nothing to clean up either.
 */
interface PendingScanDocumentWriter {

    /** Saves the pending row of [pendingSessionId]. The session must exist and be finalizable. */
    suspend fun savePendingDocument(pendingSessionId: String): PendingScanDocumentResult
}

sealed interface PendingScanDocumentResult {

    /**
     * The row exists. [thumbnail] is `null` when none could be rendered - a document without a
     * preview is still a saved document.
     */
    data class Saved(
        val documentId: Long,
        val thumbnail: DocumentThumbnailRef?
    ) : PendingScanDocumentResult

    /** The session is gone, or its staged PDF could not be turned into a document artifact. */
    data object PdfUnavailable : PendingScanDocumentResult

    /** The artifacts were produced but the row was declined; nothing survived the attempt. */
    data object NotWritten : PendingScanDocumentResult
}
