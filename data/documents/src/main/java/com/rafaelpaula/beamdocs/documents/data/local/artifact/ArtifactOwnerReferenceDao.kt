package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

/**
 * Asks whether any owner column still points at an encoded ref.
 *
 * This is the belt-and-braces half of commit recovery: a journal row that closes transactionally
 * with the owning write should never coexist with an owner reference, and recovery must never
 * delete an artifact a row does own. The columns listed here are exactly the owner columns the
 * 26 -> 27 upgrade rewrote to refs, so the two stay in step; a session's thumbnail column counts
 * only while the session is unclaimed ([pendingScanSessionsReference]).
 */
@Dao
interface ArtifactOwnerReferenceDao {

    @Query(
        "SELECT EXISTS(SELECT 1 FROM documents WHERE fileUri = :ref OR thumbnailUri = :ref " +
            "OR currentPdfRef = :ref OR editingPayloadRef = :ref OR signatureSnapshotRef = :ref " +
            "OR sourceThumbnailRef = :ref)"
    )
    suspend fun documentsReference(ref: String): Boolean

    /**
     * A session always owns its staged PDF, and owns its thumbnail only while it names no document
     * (SEC2a). Once finalized, the document is the thumbnail's only owner: sessions written before
     * SEC2a still hold the same ref in `thumbnailRef`, and counting it would let a kept session
     * outvote the document's deletion and leave the file behind with nothing naming it. The
     * condition is `documentId`, not the status: a discard marks the session DISCARDED, which
     * leaves `documentId` set, before the document is deleted.
     */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM pending_scan_sessions " +
            "WHERE stagedPdfRef = :ref OR (thumbnailRef = :ref AND documentId IS NULL))"
    )
    suspend fun pendingScanSessionsReference(ref: String): Boolean

    @Query(
        "SELECT EXISTS(SELECT 1 FROM document_ocr_artifacts " +
            "WHERE layoutJson = :ref OR extractedTextSnapshot = :ref OR qualitySummaryJson = :ref)"
    )
    suspend fun ocrArtifactsReference(ref: String): Boolean
}

/**
 * Whether any owner column names [encodedRef] (the `ArtifactRefCodec` form, never a storage key).
 * The one owner check: commit recovery's claim and the orphan thumbnail sweep both ask it, so a new
 * owner column added to this DAO reaches both.
 */
internal suspend fun ArtifactOwnerReferenceDao.isReferencedByOwner(encodedRef: String): Boolean =
    documentsReference(encodedRef) ||
        pendingScanSessionsReference(encodedRef) ||
        ocrArtifactsReference(encodedRef)
