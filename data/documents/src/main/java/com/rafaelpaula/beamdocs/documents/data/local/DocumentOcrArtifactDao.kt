package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DocumentOcrArtifactDao {

    @Query("SELECT * FROM document_ocr_artifacts WHERE documentId = :documentId")
    suspend fun getByDocumentId(documentId: Long): DocumentOcrArtifactEntity?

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
