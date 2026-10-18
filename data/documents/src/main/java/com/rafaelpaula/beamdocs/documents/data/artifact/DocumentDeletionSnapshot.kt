package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind

/**
 * Everything a document owns, read before anything is written.
 *
 * The snapshot has to be taken first, and that is not an implementation preference: after
 * `DELETE FROM documents` the source columns are gone and the CASCADE has taken the OCR rows with
 * them. The current order — files first, row second — exists precisely because nobody could read
 * those columns afterwards. Reading them once, up front, is what makes the safe order possible.
 *
 * The three groups are disjoint and each has exactly one disposal route. Nothing here decides by
 * inspecting a value's shape: the OCR columns hold either a stored artifact's locator or the text
 * inline, and both are [OcrTextValue] — asking "does this look like a path" is the mistake this
 * taxonomy exists to prevent.
 */
class DocumentDeletionSnapshot(
    val documentId: Long,
    /** Registry-backed PDF and thumbnail: journal, then retire through the state machine. */
    val typedArtifacts: List<TypedArtifactDeletion>,
    /** Pre-registry PDF and thumbnail: a durable intent, written before the transaction. */
    val legacyArtifacts: List<LegacyArtifactTarget>,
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
        get() = typedArtifacts.isEmpty() && legacyArtifacts.isEmpty() && ocrTextValues.isEmpty()
}

/**
 * A legacy locator plus the registry record that may accompany it.
 *
 * [artifactId] is present when the upgrade minted a `MIGRATION_PENDING` row for this column — which
 * happens lazily, on read, so "a registry record exists but no escrow does" is a real combination
 * and not a corner case.
 */
class LegacyArtifactTarget(
    val kind: ArtifactKind,
    val locator: String,
    val artifactId: String?
) {
    override fun toString(): String = "LegacyArtifactTarget(redacted)"
}

/** Reads a document's artifacts before its row is removed. */
interface DocumentDeletionSnapshotReader {
    suspend fun snapshot(documentId: Long): DocumentDeletionSnapshot?
}

