package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

/**
 * Reads the legacy locator columns the 23 → 24 migration minted refs for.
 *
 * This is the only place that dereferences a `MIGRATION_PENDING` back-reference, and it exists only
 * while dual-read is active: slice 4F deletes it together with the columns it reads. Nothing above
 * [LegacyArtifactLocatorResolver] sees these values.
 */
@Dao
interface LegacyArtifactLocatorDao {

    @Query("SELECT fileUri FROM documents WHERE id = :documentId")
    suspend fun documentPdf(documentId: Long): String?

    @Query("SELECT thumbnailUri FROM documents WHERE id = :documentId")
    suspend fun documentThumbnail(documentId: Long): String?

    @Query("SELECT stagedPdfRef FROM pending_scan_sessions WHERE sessionId = :sessionId")
    suspend fun pendingScanPdf(sessionId: String): String?

    @Query("SELECT thumbnailRef FROM pending_scan_sessions WHERE sessionId = :sessionId")
    suspend fun pendingScanThumbnail(sessionId: String): String?

    @Query("SELECT layoutJson FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun ocrLayout(documentId: Long): String?

    @Query("SELECT extractedTextSnapshot FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun ocrTextSnapshot(documentId: Long): String?

    @Query("SELECT qualitySummaryJson FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun ocrQualitySummary(documentId: Long): String?

    @Query("UPDATE documents SET fileUri = :ref WHERE id = :documentId AND fileUri = :legacyValue")
    suspend fun replaceDocumentPdf(documentId: Long, legacyValue: String, ref: String): Int

    @Query("UPDATE documents SET thumbnailUri = :ref WHERE id = :documentId AND thumbnailUri = :legacyValue")
    suspend fun replaceDocumentThumbnail(documentId: Long, legacyValue: String, ref: String): Int

    @Query("UPDATE pending_scan_sessions SET stagedPdfRef = :ref WHERE sessionId = :sessionId AND stagedPdfRef = :legacyValue")
    suspend fun replacePendingScanPdf(sessionId: String, legacyValue: String, ref: String): Int

    @Query("UPDATE pending_scan_sessions SET thumbnailRef = :ref WHERE sessionId = :sessionId AND thumbnailRef = :legacyValue")
    suspend fun replacePendingScanThumbnail(sessionId: String, legacyValue: String, ref: String): Int

    @Query("UPDATE document_ocr_artifacts SET layoutJson = :ref WHERE documentId = :documentId AND layoutJson = :legacyValue")
    suspend fun replaceOcrLayout(documentId: Long, legacyValue: String, ref: String): Int

    @Query("UPDATE document_ocr_artifacts SET extractedTextSnapshot = :ref WHERE documentId = :documentId AND extractedTextSnapshot = :legacyValue")
    suspend fun replaceOcrTextSnapshot(documentId: Long, legacyValue: String, ref: String): Int

    @Query("UPDATE document_ocr_artifacts SET qualitySummaryJson = :ref WHERE documentId = :documentId AND qualitySummaryJson = :legacyValue")
    suspend fun replaceOcrQualitySummary(documentId: Long, legacyValue: String, ref: String): Int
}
