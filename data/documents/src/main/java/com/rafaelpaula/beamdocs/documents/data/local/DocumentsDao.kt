package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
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

    @Query("SELECT id FROM documents WHERE isPending = 1 AND createdAt < :cutoffMillis")
    suspend fun getPendingIdsOlderThan(cutoffMillis: Long): List<Long>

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

    /**
     * Renames a legacy-path document after its file moved to [fileUri]. Only the name and the PDF
     * column change; a Save, a folder move or OCR that landed since the caller's read stays.
     */
    @Query("UPDATE documents SET fileName = :fileName, nameSource = :nameSource, fileUri = :fileUri WHERE id = :id")
    suspend fun updateLegacyRename(id: Long, fileName: String, nameSource: DocumentNameSource, fileUri: String)

    /**
     * Compare-and-set of both storage columns from the values the storage migration checked. `0`
     * means a ref landed since that check, and a path must not go back over it.
     */
    @Query(
        "UPDATE documents SET fileUri = :fileUri, thumbnailUri = :thumbnailUri " +
            "WHERE id = :id AND fileUri = :expectedFileUri AND thumbnailUri IS :expectedThumbnailUri"
    )
    suspend fun updateDocumentStorage(
        id: Long,
        expectedFileUri: String,
        expectedThumbnailUri: String?,
        fileUri: String,
        thumbnailUri: String?
    ): Int

    /**
     * Compare-and-set of the thumbnail column from the value a repair read to the ref it committed.
     * `0` means the column moved on while the repair ran.
     */
    @Query("UPDATE documents SET thumbnailUri = :thumbnailUri WHERE id = :id AND thumbnailUri IS :expected")
    suspend fun replaceThumbnail(id: Long, expected: String?, thumbnailUri: String): Int

    /**
     * The OCR state of [id] and nothing else: the save state, name, folder and file columns stay as
     * the last writer left them. [clearAnalysis] drops the smart metadata of a text that is no longer
     * current; `suggestedNameBasis` is left as it is, which is what the full-row write did too.
     */
    @Query("""
        UPDATE documents
        SET extractedText = :text,
            ocrStatus = :status,
            category = CASE WHEN :clearAnalysis THEN NULL ELSE category END,
            suggestedName = CASE WHEN :clearAnalysis THEN NULL ELSE suggestedName END,
            analysisType = CASE WHEN :clearAnalysis THEN NULL ELSE analysisType END,
            analysisIssuer = CASE WHEN :clearAnalysis THEN NULL ELSE analysisIssuer END,
            analysisDate = CASE WHEN :clearAnalysis THEN NULL ELSE analysisDate END,
            analysisConfidence = CASE WHEN :clearAnalysis THEN NULL ELSE analysisConfidence END,
            analysisSignalFingerprint = CASE WHEN :clearAnalysis THEN NULL ELSE analysisSignalFingerprint END,
            namingFinalPrivacyBand = CASE WHEN :clearAnalysis THEN NULL ELSE namingFinalPrivacyBand END,
            namingSuppressedFieldCount = CASE WHEN :clearAnalysis THEN 0 ELSE namingSuppressedFieldCount END
        WHERE id = :id
    """)
    suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus, clearAnalysis: Boolean)

    /**
     * The revision columns of [id], for `RoomDocumentRevisionRows` inside its commit transaction
     * only. A cleared signature request clears the column; otherwise it keeps what the row holds.
     */
    @Query("""
        UPDATE documents
        SET revisionNumber = :revisionNumber,
            currentPdfRef = :currentPdfRef,
            editingPayloadRef = :editingPayloadRef,
            signatureSnapshotRef = :signatureSnapshotRef,
            thumbnailUri = :thumbnailUri,
            requiresSignature = CASE WHEN :clearsSignatureRequest THEN 0 ELSE requiresSignature END
        WHERE id = :id
    """)
    suspend fun publishRevision(
        id: Long,
        revisionNumber: Long,
        currentPdfRef: String?,
        editingPayloadRef: String?,
        signatureSnapshotRef: String?,
        thumbnailUri: String?,
        clearsSignatureRequest: Boolean
    )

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

    @Query("SELECT * FROM document_ocr_derived_caches WHERE documentId = :documentId")
    suspend fun getOcrDerivedCacheByDocumentId(documentId: Long): DocumentOcrDerivedCacheEntity?

    /** D1b retirement: nothing writes this table any more, so a batch needs no compare-and-set. */
    @Query(
        "DELETE FROM document_ocr_derived_caches WHERE documentId IN " +
            "(SELECT documentId FROM document_ocr_derived_caches LIMIT :limit)"
    )
    suspend fun deleteOcrDerivedCacheBatch(limit: Int): Int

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
        artifact: DocumentOcrArtifactEntity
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
