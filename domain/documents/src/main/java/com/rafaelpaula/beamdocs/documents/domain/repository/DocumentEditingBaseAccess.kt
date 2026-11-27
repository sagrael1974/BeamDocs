package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import java.io.File

/**
 * The page Fill and sign draws on (page tools R3, `docs/codex/PAGE_TOOLS_PLAN.md` -> 4.2): the
 * immutable source with the committed page layout applied, in display order and rotation. A document
 * whose committed layout is the source layout reads the raw [DocumentPdfPurpose.EDITOR] source as it
 * is; only a reordered or rotated revision gets a derived base.
 *
 * [DocumentPdfPurpose.EDITOR] keeps meaning "raw source": the revision save applies the layout to it
 * on every save, so the derived base is never a save input. The base is a readable copy for the
 * viewer and the Fill preview only: it is never handed to share, print or open-with.
 */
interface DocumentEditingBaseAccess {
    /** The file the viewer shows while editing, or `null` when there is none. */
    suspend fun pdfPath(documentId: Long): String?

    /** Runs [block] on the editing base; [DocumentPdfReadResult.Unavailable] when there is none. */
    suspend fun <T> withPdf(documentId: Long, block: suspend (File) -> T): DocumentPdfReadResult<T>

    /**
     * The committed layout of a reordered or rotated revision, for mapping a page index between the
     * source and the display order; `null` for the source layout or when the revision does not read.
     */
    suspend fun committedLayout(documentId: Long): PageLayout?

    /** Drops the document's base, if any; returns at once and deletes off the caller's thread. */
    fun release(documentId: Long)
}
