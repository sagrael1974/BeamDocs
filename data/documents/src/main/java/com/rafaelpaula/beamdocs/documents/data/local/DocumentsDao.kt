package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentsDao {

    @Query("SELECT * FROM documents WHERE isPending = 0 ORDER BY createdAt DESC")
    fun getAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isPending = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM documents WHERE isPending = 0")
    fun observeCommittedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM documents WHERE isPending = 0")
    suspend fun getCommittedCount(): Int

    @Query("SELECT * FROM documents WHERE isPending = 0 ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getById(id: Long): DocumentEntity?

    /**
     * Which of [ids] still have a row. Asked about one sweep batch at a time, so the orphan pass
     * never pulls the whole table in to answer a question about a handful of files.
     */
    @Query("SELECT id FROM documents WHERE id IN (:ids)")
    suspend fun existingIds(ids: List<Long>): List<Long>

    @Query("SELECT * FROM documents WHERE id = :id")
    fun observeById(id: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE isPending = 1 AND createdAt < :cutoffMillis")
    suspend fun getPendingOlderThan(cutoffMillis: Long): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE isPending = 1 AND pendingSessionId = :pendingSessionId LIMIT 1")
    suspend fun getPendingBySessionId(pendingSessionId: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DocumentEntity): Long

    @Transaction
    suspend fun createCommittedDocumentWithinLimit(
        entity: DocumentEntity,
        limit: DocumentCreationLimit
    ): DocumentCreationResult {
        require(!entity.isPending) { "Limited creation must create a committed document." }
        if (!DocumentCreationPolicy.allowsCreation(getCommittedCount(), limit)) {
            return DocumentCreationResult.LimitReached
        }
        return DocumentCreationResult.Created(insert(entity))
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingSessionDocument(entity: DocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<DocumentEntity>): List<Long>

    @Transaction
    suspend fun insertAllAtomically(entities: List<DocumentEntity>): List<Long> =
        insertAll(entities)

    @Update
    suspend fun update(entity: DocumentEntity)

    @Query("DELETE FROM documents WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM documents WHERE isPending = 0 AND fileName LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun searchByFileName(query: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isPending = 0 AND (fileName LIKE '%' || :query || '%' OR extractedText LIKE '%' || :query || '%') ORDER BY createdAt DESC")
    fun searchFullText(query: String): Flow<List<DocumentEntity>>

    @Query("UPDATE documents SET folderId = :folderId WHERE id IN (:documentIds)")
    suspend fun updateDocumentsFolder(documentIds: List<Long>, folderId: Long?)

    @Query("UPDATE documents SET requiresSignature = :requiresSignature WHERE id = :id")
    suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean)

    @Query("UPDATE documents SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE documents SET nameSource = :nameSource WHERE id = :id")
    suspend fun updateNameSource(id: Long, nameSource: DocumentNameSource)

    /** Renames a document without touching its file columns: a ref keeps its identity. */
    @Query("UPDATE documents SET fileName = :fileName, nameSource = :nameSource WHERE id = :id")
    suspend fun updateFileName(id: Long, fileName: String, nameSource: DocumentNameSource)

    @Query("UPDATE documents SET fileUri = :fileUri, thumbnailUri = :thumbnailUri WHERE id = :id")
    suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?)

    /** The raw PDF column of [id], for the materialiser of a lazily minted pending ref only. */
    @Query("SELECT fileUri FROM documents WHERE id = :id")
    suspend fun storedPdfLocator(id: Long): String?

    /**
     * Compare-and-set of the PDF column from the legacy value the materialiser copied to the ref it
     * committed. `0` means the row moved on, and the caller's transaction must not commit.
     */
    @Query("UPDATE documents SET fileUri = :encodedRef WHERE id = :id AND fileUri = :legacyLocator")
    suspend fun adoptPdfRef(id: Long, legacyLocator: String, encodedRef: String): Int

    @Query("SELECT * FROM documents WHERE isPending = 0 AND folderId = :folderId ORDER BY createdAt DESC")
    fun getByFolderId(folderId: Long): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isPending = 0 AND folderId IS NULL ORDER BY createdAt DESC")
    fun getUnfiled(): Flow<List<DocumentEntity>>

    @Query("UPDATE documents SET folderId = :newFolderId WHERE folderId = :oldFolderId")
    suspend fun updateDocumentsFolderByFolderId(oldFolderId: Long, newFolderId: Long?)

    @Query("SELECT COUNT(*) FROM documents WHERE isPending = 0 AND folderId = :folderId")
    suspend fun getDocumentCountByFolder(folderId: Long): Int

    @Query("UPDATE documents SET isPending = 0 WHERE id = :id")
    suspend fun markCommitted(id: Long)

    @Transaction
    suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: DocumentCreationLimit
    ): DocumentCreationResult {
        val pendingDocument = getById(id)
            ?.takeIf { it.isPending }
            ?: return DocumentCreationResult.NotFound
        if (!DocumentCreationPolicy.allowsCreation(getCommittedCount(), limit)) {
            return DocumentCreationResult.LimitReached
        }
        markCommitted(pendingDocument.id)
        return DocumentCreationResult.Committed(pendingDocument.id)
    }

    /** Clearing the name clears its origin; keeping the name keeps the origin it was written with. */
    @Query(
        "UPDATE documents SET category = :category, suggestedName = :suggestedName, " +
            "suggestedNameBasis = CASE WHEN :suggestedName IS NULL THEN NULL ELSE suggestedNameBasis END " +
            "WHERE id = :id"
    )
    suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?)

    @Query("""
        UPDATE documents
        SET extractedText = :text,
            ocrStatus = 'DONE',
            category = :category,
            suggestedName = :suggestedName,
            analysisType = :analysisType,
            analysisIssuer = :analysisIssuer,
            analysisDate = :analysisDate,
            analysisConfidence = :analysisConfidence,
            analysisSignalFingerprint = :analysisSignalFingerprint,
            namingFinalPrivacyBand = :namingFinalPrivacyBand,
            namingSuppressedFieldCount = :namingSuppressedFieldCount,
            suggestedNameBasis = :suggestedNameBasis
        WHERE id = :id
    """)
    suspend fun updateOcrSuccessWithAnalysis(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: String?,
        namingSuppressedFieldCount: Int,
        suggestedNameBasis: String?
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOcrArtifact(entity: DocumentOcrArtifactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOcrDerivedCache(entity: DocumentOcrDerivedCacheEntity)

    @Query("SELECT * FROM document_ocr_derived_caches WHERE documentId = :documentId")
    suspend fun getOcrDerivedCacheByDocumentId(documentId: Long): DocumentOcrDerivedCacheEntity?

    @Transaction
    suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: String?,
        namingSuppressedFieldCount: Int,
        suggestedNameBasis: String?,
        artifact: DocumentOcrArtifactEntity,
        derivedCache: DocumentOcrDerivedCacheEntity?
    ) {
        updateOcrSuccessWithAnalysis(
            id = id,
            text = text,
            category = category,
            suggestedName = suggestedName,
            analysisType = analysisType,
            analysisIssuer = analysisIssuer,
            analysisDate = analysisDate,
            analysisConfidence = analysisConfidence,
            analysisSignalFingerprint = analysisSignalFingerprint,
            namingFinalPrivacyBand = namingFinalPrivacyBand,
            namingSuppressedFieldCount = namingSuppressedFieldCount,
            suggestedNameBasis = suggestedNameBasis
        )
        upsertOcrArtifact(artifact)
        if (derivedCache != null) {
            upsertOcrDerivedCache(derivedCache)
        }
    }

    @Query("""
        UPDATE documents 
        SET category = :category, 
            suggestedName = :suggestedName,
            analysisType = :analysisType,
            analysisIssuer = :analysisIssuer,
            analysisDate = :analysisDate,
            analysisConfidence = :analysisConfidence,
            analysisSignalFingerprint = :analysisSignalFingerprint,
            namingFinalPrivacyBand = :namingFinalPrivacyBand,
            namingSuppressedFieldCount = :namingSuppressedFieldCount
        WHERE id = :id
    """)
    suspend fun updateDocumentAnalysis(
        id: Long, 
        category: String?, 
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: String?,
        namingSuppressedFieldCount: Int
    )
}
