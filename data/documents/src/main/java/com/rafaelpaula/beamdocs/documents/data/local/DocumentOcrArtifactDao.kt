package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DocumentOcrArtifactDao {

    @Query("SELECT * FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun getByDocumentId(documentId: Long): DocumentOcrArtifactEntity?

    /**
     * The three columns that may name an OCR result file, for the orphan text sweep (SEC2j). The
     * caller keeps [documentIds] under SQLite's bound-variable limit.
     */
    @Query(
        """
        SELECT documentId, qualitySummaryJson, layoutJson, extractedTextSnapshot
        FROM document_ocr_artifacts WHERE documentId IN (:documentIds)
        """
    )
    suspend fun getResultColumns(documentIds: List<Long>): List<OcrResultColumns>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentOcrArtifactEntity)

    @Query(
        """
        UPDATE document_ocr_artifacts
        SET status = :status,
            errorCode = :errorCode,
            needsReprocess = :needsReprocess,
            updatedAt = :updatedAt
        WHERE documentId = :documentId
        """
    )
    suspend fun updateStatus(
        documentId: Long,
        status: String,
        errorCode: String?,
        needsReprocess: Boolean,
        updatedAt: Long
    )

    @Query("DELETE FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun deleteByDocumentId(documentId: Long)
}

/** The stored values of a document's OCR result columns, each a locator, a path or inline text. */
data class OcrResultColumns(
    val documentId: Long,
    val qualitySummaryJson: String?,
    val layoutJson: String?,
    val extractedTextSnapshot: String?
)
