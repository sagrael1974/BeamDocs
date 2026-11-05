package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

/**
 * Asks whether any owner column still points at an encoded ref.
 *
 * This is the belt-and-braces half of commit recovery: a journal row that closes transactionally
 * with the owning write should never coexist with an owner reference, and recovery must never
 * delete an artifact a row does own. The columns listed here are exactly the owner columns the
 * 26 -> 27 upgrade rewrote to refs, so the two stay in step.
 */
@Dao
interface ArtifactOwnerReferenceDao {

    @Query(
        "SELECT EXISTS(SELECT 1 FROM documents WHERE fileUri = :ref OR thumbnailUri = :ref " +
            "OR currentPdfRef = :ref OR editingPayloadRef = :ref OR signatureSnapshotRef = :ref " +
            "OR sourceThumbnailRef = :ref)"
    )
    suspend fun documentsReference(ref: String): Boolean

    @Query(
        "SELECT EXISTS(SELECT 1 FROM pending_scan_sessions " +
            "WHERE stagedPdfRef = :ref OR thumbnailRef = :ref)"
    )
    suspend fun pendingScanSessionsReference(ref: String): Boolean

    @Query(
        "SELECT EXISTS(SELECT 1 FROM document_ocr_artifacts " +
            "WHERE layoutJson = :ref OR extractedTextSnapshot = :ref OR qualitySummaryJson = :ref)"
    )
    suspend fun ocrArtifactsReference(ref: String): Boolean
}
