package com.rafaelpaula.beamdocs.documents.data.artifact

/**
 * Everything a document owns, read before anything is written.
 *
 * The snapshot has to be taken first, and that is not an implementation preference: after
 * `DELETE FROM documents` the source columns are gone and the CASCADE has taken the OCR rows with
 * them. The current order — files first, row second — exists precisely because nobody could read
 * those columns afterwards. Reading them once, up front, is what makes the safe order possible.
 *
 * The two groups are disjoint and each has exactly one disposal route. A PDF or thumbnail column
 * that holds a legacy path belongs to neither (D3 group 2): its file is left where it is. Nothing
 * here decides by inspecting a value's shape: the OCR columns hold either a stored artifact's
 * locator or the text inline, and both are [OcrTextValue] — asking "does this look like a path" is
 * the mistake this taxonomy exists to prevent.
 */
class DocumentDeletionSnapshot(
    val documentId: Long,
    /** Registry-backed PDF and thumbnail: journal, then retire through the state machine. */
    val typedArtifacts: List<TypedArtifactDeletion>,
    /**
     * Five columns — three in `document_ocr_artifacts`, two in `document_ocr_derived_caches`. All
     * go to `deleteTextArtifact`, never to `deleteArtifact`, and none of them is journalled.
     */
    val ocrTextValues: List<String>,
    /** Opaque token of the row as read; the deletion refuses a row that changed since. */
    internal val fingerprint: Any
) {
    override fun toString(): String = "DocumentDeletionSnapshot(redacted)"

    val isEmpty: Boolean
        get() = typedArtifacts.isEmpty() && ocrTextValues.isEmpty()
}

/** Reads a document's artifacts before its row is removed. */
interface DocumentDeletionSnapshotReader {
    suspend fun snapshot(documentId: Long): DocumentDeletionSnapshot?
}

