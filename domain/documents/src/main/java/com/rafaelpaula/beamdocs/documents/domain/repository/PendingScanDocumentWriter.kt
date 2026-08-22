package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * Turns a finalized scan session into the pending document row that owns its artifacts.
 *
 * The whole staged-to-document handoff lives behind this one call: promoting the staged PDF,
 * rendering the thumbnail, adopting both under refs and writing the row that names them. It is one
 * call on purpose - a caller that promoted the PDF itself would have to hold the locator the
 * promotion produced, and for a session created before the ref shape that locator is a file path.
 * Nothing above the data layer ever holds it now.
 *
 * What comes back identifies whether this invocation created the canonical row or discovered the
 * row another invocation already created. Every artifact a losing or failed attempt created is
 * taken back before it returns, so the caller has nothing to clean up either.
 */
interface PendingScanDocumentWriter {

    /** Saves the pending row of [pendingSessionId]. The session must exist and be finalizable. */
    suspend fun savePendingDocument(pendingSessionId: String): PendingScanDocumentResult
}

sealed interface PendingScanDocumentResult {

    /** This invocation wrote the document and atomically finalized its session. */
    data class Created(val documentId: Long) : PendingScanDocumentResult

    /** Another invocation already owns the canonical document for this session. */
    data class Existing(val documentId: Long) : PendingScanDocumentResult

    /** The session is gone, or its staged PDF could not be turned into a document artifact. */
    data object PdfUnavailable : PendingScanDocumentResult

    /** The artifacts were produced but the row was declined; nothing survived the attempt. */
    data object NotWritten : PendingScanDocumentResult
}
