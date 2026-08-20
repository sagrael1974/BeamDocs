package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrDerivedCacheEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentStorageLocation
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class DocumentsRepositoryImpl @Inject constructor(
    private val dao: DocumentsDao,
    private val artifactDao: DocumentOcrArtifactDao,
    private val documentStore: SecureDocumentStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val artifactRefs: DocumentArtifactRefs,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) : DocumentsRepository {

    override fun getDocuments(): Flow<List<DocumentItem>> =
        dao.getAll().map { list ->
            val startedAt = System.currentTimeMillis()
            mapDocumentsForDisplay(list).also {
                logDocumentsMapTiming(
                    startedAt = startedAt,
                    count = list.size,
                    thumbnailCount = list.count { entity -> !entity.thumbnailUri.isNullOrBlank() },
                    source = "list"
                )
            }
        }

    override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> =
        dao.getRecent(limit.coerceAtLeast(0)).map { list ->
            val startedAt = System.currentTimeMillis()
            mapDocumentsForDisplay(list).also {
                logDocumentsMapTiming(
                    startedAt = startedAt,
                    count = list.size,
                    thumbnailCount = list.count { entity -> !entity.thumbnailUri.isNullOrBlank() },
                    source = "recent"
                )
            }
        }

    override fun getDocumentCount(): Flow<Int> = dao.observeCommittedCount()

    override suspend fun getDocumentStorageLocations(): List<DocumentStorageLocation> =
        withContext(dispatchers.io) {
            dao.getAllSnapshot().map { entity ->
                DocumentStorageLocation(
                    documentId = entity.id,
                    pdfPath = artifactPaths.pdfPath(entity.fileUri),
                    thumbnailPath = artifactPaths.thumbnailPath(entity.thumbnailUri),
                    isRegistryOwned = entity.isRegistryOwned()
                )
            }
        }

    override suspend fun getDocument(id: Long): DocumentItem? =
        getDocumentSnapshot(id, resolveReadableThumbnail = true)

    override suspend fun getDocumentSnapshot(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): DocumentItem? =
        run {
            val startedAt = System.currentTimeMillis()
            dao.getById(id)
                ?.let { mapDocumentForDisplay(it, resolveReadableThumbnail) }
                .also { document ->
                privacyLogger.debug(
                    SafeErrorCode.of("document_detail_map_timing"),
                    PrivacyMetadata.of(
                        "documentRef" to DocumentRef.fromId(id).asMetadataValue(),
                        "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                        "status" to PrivacySafeString.safe(if (document == null) "missing" else "ready"),
                        "hasThumbnail" to PrivacySafeString.flag(
                            if (resolveReadableThumbnail) {
                                document?.thumbnailUri != null
                            } else {
                                document?.thumbnailRef != null
                            }
                        ),
                        "thumbnailResolved" to PrivacySafeString.flag(resolveReadableThumbnail)
                    )
                )
            }
        }

    override fun getDocumentFlow(id: Long): Flow<DocumentItem?> =
        getDocumentFlow(id, resolveReadableThumbnail = true)

    override fun getDocumentFlow(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): Flow<DocumentItem?> =
        dao.observeById(id).map { entity ->
            val startedAt = System.currentTimeMillis()
            entity
                ?.let { mapDocumentForDisplay(it, resolveReadableThumbnail) }
                .also { document ->
                privacyLogger.debug(
                    SafeErrorCode.of("document_detail_flow_map_timing"),
                    PrivacyMetadata.of(
                        "documentRef" to DocumentRef.fromId(id).asMetadataValue(),
                        "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                        "status" to PrivacySafeString.safe(if (document == null) "missing" else "ready"),
                        "hasThumbnail" to PrivacySafeString.flag(
                            if (resolveReadableThumbnail) {
                                document?.thumbnailUri != null
                            } else {
                                document?.thumbnailRef != null
                            }
                        ),
                        "thumbnailResolved" to PrivacySafeString.flag(resolveReadableThumbnail)
                    )
                )
            }
        }

    override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? {
        val ref = thumbnailRef?.takeIf { it.isNotBlank() } ?: return null
        return withContext(dispatchers.io) {
            try {
                readableThumbnailPathOf(ref)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun getReadyOcrLayoutJson(id: Long): String? = withContext(dispatchers.io) {
        artifactDao.getByDocumentId(id)
            ?.takeIf { it.status == DocumentOcrArtifactStatus.READY }
            ?.layoutJson
            ?.let { artifactPaths.ocrTextValue(it) }
            ?.let(documentStore::readTextArtifact)
            ?.takeIf { it.isNotBlank() }
    }

    override suspend fun repairThumbnails(): Int = withContext(dispatchers.io) {
        var repairCount = 0
        val repairedMissing = dao.getAllSnapshot().map { entity ->
            val repaired = repairMissingThumbnail(entity)
            if (repaired !== entity) repairCount += 1
            repaired
        }
        repairCount += repairDuplicateThumbnails(repairedMissing)
        repairCount
    }

    override suspend fun saveDocument(
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long?,
        requiresSignature: Boolean,
        sourceType: String,
        isPending: Boolean
    ): Long {
        val entity = DocumentEntity(
            fileName = fileName,
            nameSource = sourceType.toInitialNameSource(),
            fileUri = fileUri,
            thumbnailUri = thumbnailUri,
            createdAt = System.currentTimeMillis(),
            pageCount = pageCount,
            fileSizeBytes = fileSizeBytes,
            requiresSignature = requiresSignature,
            sourceType = sourceType,
            isPending = isPending
        )
        return dao.insert(entity)
    }

    override suspend fun createDocumentWithinLimit(
        request: DocumentCreationRequest,
        limit: DocumentCreationLimit
    ): DocumentCreationResult = dao.createCommittedDocumentWithinLimit(
        entity = DocumentEntity(
            fileName = request.fileName,
            nameSource = request.sourceType.toInitialNameSource(),
            fileUri = request.fileUri,
            thumbnailUri = request.thumbnailUri,
            createdAt = System.currentTimeMillis(),
            pageCount = request.pageCount,
            fileSizeBytes = request.fileSizeBytes,
            requiresSignature = request.requiresSignature,
            sourceType = request.sourceType,
            isPending = false
        ),
        limit = limit
    )

    override suspend fun savePendingDocumentForSession(
        pendingSessionId: String,
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long?,
        requiresSignature: Boolean,
        sourceType: String
    ): Long {
        val entity = DocumentEntity(
            fileName = fileName,
            nameSource = sourceType.toInitialNameSource(),
            fileUri = fileUri,
            thumbnailUri = thumbnailUri,
            createdAt = System.currentTimeMillis(),
            pageCount = pageCount,
            fileSizeBytes = fileSizeBytes,
            requiresSignature = requiresSignature,
            sourceType = sourceType,
            isPending = true,
            pendingSessionId = pendingSessionId
        )
        return dao.savePendingSessionDocument(entity)
    }

    override suspend fun deletePendingDocumentForSession(pendingSessionId: String): Long? {
        val entity = dao.getPendingBySessionId(pendingSessionId) ?: return null
        deleteDocument(entity.id)
        return entity.id
    }

    override suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? =
        dao.getPendingBySessionId(pendingSessionId)?.id

    override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> {
        if (documents.isEmpty()) return emptyList()
        val entities = documents.map { document ->
            DocumentEntity(
                fileName = document.fileName,
                nameSource = DocumentNameSource.USER,
                fileUri = document.fileUri,
                thumbnailUri = document.thumbnailUri,
                createdAt = document.createdAt,
                pageCount = document.pageCount,
                fileSizeBytes = document.fileSizeBytes,
                requiresSignature = false,
                sourceType = document.sourceType,
                folderId = document.folderId,
                isFavorite = document.isFavorite,
                isPending = document.isPending
            )
        }
        return dao.insertAllAtomically(entities)
    }

    override suspend fun saveSignedCopy(
        sourceDocumentId: Long,
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long?
    ): Long {
        val source = dao.getById(sourceDocumentId)
        val entity = DocumentEntity(
            fileName = fileName,
            nameSource = DocumentNameSource.USER,
            fileUri = fileUri,
            thumbnailUri = thumbnailUri,
            createdAt = System.currentTimeMillis(),
            pageCount = pageCount,
            fileSizeBytes = fileSizeBytes,
            extractedText = source?.extractedText,
            ocrStatus = source?.ocrStatus ?: OcrStatus.NONE,
            folderId = source?.folderId,
            category = source?.category,
            requiresSignature = false,
            signatureSourceDocumentId = sourceDocumentId,
            sourceType = source?.sourceType ?: SOURCE_TYPE_SCAN
        )
        val id = dao.insert(entity)
        autoBackupScheduler.enqueueNewPdf(id)
        return id
    }

    override suspend fun saveSignedCopyWithinLimit(
        sourceDocumentId: Long,
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int,
        fileSizeBytes: Long?,
        limit: DocumentCreationLimit
    ): DocumentCreationResult {
        val source = dao.getById(sourceDocumentId)
        val result = dao.createCommittedDocumentWithinLimit(
            entity = DocumentEntity(
                fileName = fileName,
                nameSource = DocumentNameSource.USER,
                fileUri = fileUri,
                thumbnailUri = thumbnailUri,
                createdAt = System.currentTimeMillis(),
                pageCount = pageCount,
                fileSizeBytes = fileSizeBytes,
                extractedText = source?.extractedText,
                ocrStatus = source?.ocrStatus ?: OcrStatus.NONE,
                folderId = source?.folderId,
                category = source?.category,
                requiresSignature = false,
                signatureSourceDocumentId = sourceDocumentId,
                sourceType = source?.sourceType ?: SOURCE_TYPE_SCAN
            ),
            limit = limit
        )
        if (result is DocumentCreationResult.Created) {
            autoBackupScheduler.enqueueNewPdf(result.documentId)
        }
        return result
    }

    override suspend fun renameDocumentWithNameSource(
        id: Long,
        newName: String,
        nameSource: DocumentNameSource
    ) = withContext(dispatchers.io) {
        val entity = dao.getById(id) ?: return@withContext
        val renamedFile = artifactPaths.pdfPath(entity.fileUri)
            ?.let { documentStore.renamePdf(it, newName) }
        val storedFileName = renamedFile?.let { File(it).name }
            ?: if (newName.endsWith(".pdf", ignoreCase = true)) newName else "$newName.pdf"
        dao.update(
            entity.copy(
                fileName = storedFileName,
                nameSource = nameSource,
                fileUri = renamedFile ?: entity.fileUri,
                thumbnailUri = entity.thumbnailUri
            )
        )
    }

    override suspend fun deleteDocument(id: Long) = withContext(dispatchers.io) {
        val entity = dao.getById(id) ?: return@withContext
        deleteStoredOcrArtifacts(id)
        deleteStoredArtifacts(entity)
        dao.deleteById(id)
    }

    override suspend fun cleanupPendingDocumentsOlderThan(cutoffMillis: Long): List<Long> =
        withContext(dispatchers.io) {
            documentStore.cleanupExpiredCaches()
            val pendingDrafts = dao.getPendingOlderThan(cutoffMillis)
            pendingDrafts.forEach { entity ->
                deleteStoredOcrArtifacts(entity.id)
                deleteStoredArtifacts(entity)
                dao.deleteById(entity.id)
            }
            pendingDrafts.map { it.id }
        }

    override suspend fun commitPendingDocument(id: Long) {
        dao.markCommitted(id)
        autoBackupScheduler.enqueueNewPdf(id)
    }

    override suspend fun commitPendingDocumentWithinLimit(
        id: Long,
        limit: DocumentCreationLimit
    ): DocumentCreationResult {
        val result = dao.commitPendingDocumentWithinLimit(id, limit)
        if (result is DocumentCreationResult.Committed) {
            autoBackupScheduler.enqueueNewPdf(result.documentId)
        }
        return result
    }

    override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) {
        val entity = dao.getById(id) ?: return
        val shouldClearAnalysis = status != OcrStatus.DONE
        dao.update(
            entity.copy(
                extractedText = text,
                ocrStatus = status,
                category = if (shouldClearAnalysis) null else entity.category,
                suggestedName = if (shouldClearAnalysis) null else entity.suggestedName,
                analysisType = if (shouldClearAnalysis) null else entity.analysisType,
                analysisIssuer = if (shouldClearAnalysis) null else entity.analysisIssuer,
                analysisDate = if (shouldClearAnalysis) null else entity.analysisDate,
                analysisConfidence = if (shouldClearAnalysis) null else entity.analysisConfidence,
                analysisSignalFingerprint = if (shouldClearAnalysis) null else entity.analysisSignalFingerprint,
                namingFinalPrivacyBand = if (shouldClearAnalysis) null else entity.namingFinalPrivacyBand,
                namingSuppressedFieldCount = if (shouldClearAnalysis) 0 else entity.namingSuppressedFieldCount
            )
        )
    }

    @Deprecated("Superseded by in-memory filtering in ViewModel using DocumentSearchMatcher")
    override fun searchDocuments(query: String, includeContent: Boolean): Flow<List<DocumentItem>> {
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        
        // Use all documents flow and filter in memory for robust multi-word support
        return dao.getAll().map { list ->
            list.filter { entity ->
                tokens.all { token ->
                    val inFileName = entity.fileName.contains(token, ignoreCase = true)
                    val inContent = includeContent && entity.extractedText?.contains(token, ignoreCase = true) == true
                    inFileName || inContent
                }
            }.map { it.toDomain() }
        }
    }

    override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) {
        dao.updateDocumentsFolder(ids, folderId)
    }

    override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) {
        dao.updateRequiresSignature(id, requiresSignature)
    }

    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) {
        dao.updateFavorite(id, isFavorite)
    }

    override suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource) {
        dao.updateNameSource(id, nameSource)
    }

    /**
     * Rewrites the storage columns of [id]. Refuses a document whose columns already hold refs:
     * writing a path back over a ref drops the artifact's identity, and a registered artifact is
     * moved by the materializer of slice 4E, not by the envelope migration. The caller sees the
     * failure and rolls its prepared copies back instead of deleting the source it never replaced.
     */
    override suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?) {
        withContext(dispatchers.io) {
            check(dao.getById(id)?.isRegistryOwned() != true) { "document_storage_update_rejected" }
            dao.updateDocumentStorage(id, fileUri, thumbnailUri)
        }
    }

    override fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>> {
        val flow = if (folderId == null) {
            dao.getUnfiled()
        } else {
            dao.getByFolderId(folderId)
        }
        return flow.map { list -> list.map { it.toDomainForList() } }
    }

    override suspend fun getDocumentCountByFolder(folderId: Long): Int =
        dao.getDocumentCountByFolder(folderId)

    override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) {
        dao.updateSmartMetadata(id, category, suggestedName)
    }

    override suspend fun updateOcrSuccessWithAnalysis(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: PrivacySafetyBand?,
        namingSuppressedFieldCount: Int
    ) {
        dao.updateOcrSuccessWithAnalysis(
            id = id,
            text = text,
            category = category,
            suggestedName = suggestedName,
            analysisType = analysisType,
            analysisIssuer = analysisIssuer,
            analysisDate = analysisDate,
            analysisConfidence = analysisConfidence,
            analysisSignalFingerprint = analysisSignalFingerprint,
            namingFinalPrivacyBand = namingFinalPrivacyBand?.name,
            namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0)
        )
    }

    override suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: PrivacySafetyBand?,
        namingSuppressedFieldCount: Int,
        artifact: OcrArtifactWrite,
        derivedCache: OcrDerivedCacheWrite?
    ) {
        val now = System.currentTimeMillis()
        val previousArtifact = artifactDao.getByDocumentId(id)
        val previousDerivedCache = dao.getOcrDerivedCacheByDocumentId(id)
        val newArtifactRefs = mutableListOf<String>()
        fun secureText(kind: SecureTextArtifactKind, text: String): String =
            documentStore.saveTextArtifact(id, kind, text)?.also { newArtifactRefs += it }
                ?: error("Failed to secure OCR text artifact")

        var artifactEntity: DocumentOcrArtifactEntity? = null
        var derivedCacheEntity: DocumentOcrDerivedCacheEntity? = null
        runCatching {
            artifactEntity = artifact.toEntity(documentId = id, now = now, secureText = ::secureText)
            derivedCacheEntity = derivedCache?.toEntity(documentId = id, now = now, secureText = ::secureText)
            dao.updateOcrSuccessWithArtifact(
                id = id,
                text = text,
                category = category,
                suggestedName = suggestedName,
                analysisType = analysisType,
                analysisIssuer = analysisIssuer,
                analysisDate = analysisDate,
                analysisConfidence = analysisConfidence,
                analysisSignalFingerprint = analysisSignalFingerprint,
                namingFinalPrivacyBand = namingFinalPrivacyBand?.name,
                namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0),
                artifact = requireNotNull(artifactEntity),
                derivedCache = derivedCacheEntity
            )
        }.onSuccess {
            deleteStoredOcrArtifactRefs(previousArtifact)
            deleteStoredOcrDerivedCacheRefs(previousDerivedCache)
        }.onFailure {
            deleteStoredOcrArtifactRefs(artifactEntity)
            deleteStoredOcrDerivedCacheRefs(derivedCacheEntity)
            newArtifactRefs.forEach(documentStore::deleteTextArtifact)
            throw it
        }
    }

    override suspend fun updateDocumentAnalysis(
        id: Long,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: PrivacySafetyBand?,
        namingSuppressedFieldCount: Int
    ) {
        dao.updateDocumentAnalysis(
            id = id,
            category = category,
            suggestedName = suggestedName,
            analysisType = analysisType,
            analysisIssuer = analysisIssuer,
            analysisDate = analysisDate,
            analysisConfidence = analysisConfidence,
            analysisSignalFingerprint = analysisSignalFingerprint,
            namingFinalPrivacyBand = namingFinalPrivacyBand?.name,
            namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0)
        )
    }

    private fun OcrArtifactWrite.toEntity(
        documentId: Long,
        now: Long,
        secureText: (SecureTextArtifactKind, String) -> String
    ): DocumentOcrArtifactEntity =
        DocumentOcrArtifactEntity(
            documentId = documentId,
            status = status,
            errorCode = errorCode,
            needsReprocess = needsReprocess,
            lastProcessedAt = lastProcessedAt,
            sourceKind = sourceKind,
            engine = engine,
            engineVersion = engineVersion,
            artifactVersion = artifactVersion,
            layoutVersion = layoutVersion,
            readingOrderVersion = readingOrderVersion,
            derivedTextVersion = derivedTextVersion,
            layoutHash = layoutHash,
            extractedTextHash = extractedTextHash,
            qualitySummaryJson = qualitySummaryJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_QUALITY_SUMMARY, it) },
            layoutJson = layoutJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_LAYOUT, it) },
            extractedTextSnapshot = extractedTextSnapshot?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, it) },
            createdAt = now,
            updatedAt = now
        )

    private fun OcrDerivedCacheWrite.toEntity(
        documentId: Long,
        now: Long,
        secureText: (SecureTextArtifactKind, String) -> String
    ): DocumentOcrDerivedCacheEntity =
        DocumentOcrDerivedCacheEntity(
            documentId = documentId,
            sourceLayoutHash = sourceLayoutHash,
            entityExtractorVersion = entityExtractorVersion,
            segmenterVersion = segmenterVersion,
            intelligenceVersion = intelligenceVersion,
            entitiesJson = entitiesJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_DERIVED_ENTITIES, it) },
            segmentsJson = segmentsJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_DERIVED_SEGMENTS, it) },
            smartSummaryJson = smartSummaryJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_DERIVED_SMART_SUMMARY, it) },
            createdAt = now,
            updatedAt = now
        )

    private suspend fun repairMissingThumbnail(entity: DocumentEntity): DocumentEntity {
        val thumbnailPath = artifactPaths.thumbnailPath(entity.thumbnailUri)
        if (!thumbnailPath.isNullOrBlank() && File(thumbnailPath).exists()) {
            return entity
        }
        val regeneratedThumbnail = regenerateThumbnail(entity) ?: return entity
        val updated = entity.copy(thumbnailUri = regeneratedThumbnail)
        dao.update(updated)
        return updated
    }

    private suspend fun repairDuplicateThumbnails(entities: List<DocumentEntity>): Int {
        val duplicateThumbnailUris = entities
            .mapNotNull { it.thumbnailUri?.takeIf { thumbnailUri -> thumbnailUri.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .filterValues { count -> count > 1 }
            .keys

        if (duplicateThumbnailUris.isEmpty()) return 0

        var repairCount = 0
        entities.forEach { entity ->
            if (entity.thumbnailUri in duplicateThumbnailUris) {
                val refreshedThumbnail = regenerateThumbnail(entity) ?: return@forEach
                dao.update(entity.copy(thumbnailUri = refreshedThumbnail))
                repairCount += 1
            }
        }
        return repairCount
    }

    /**
     * Regenerates the thumbnail of [entity] and returns the value its column should hold, or `null`
     * when nothing may be written. A column that already holds a ref is left alone: the artifact is
     * the materialiser's (slice 4E), and writing a path back would drop its identity.
     */
    private suspend fun regenerateThumbnail(entity: DocumentEntity): String? {
        if (artifactPaths.isThumbnailRegistered(entity.thumbnailUri)) return null
        val pdfPath = artifactPaths.pdfPath(entity.fileUri) ?: return null
        if (!documentStore.exists(pdfPath)) return null
        return documentStore.generateThumbnail(pdfPath)
    }

    /** Whether either storage column of this row has already been rewritten to an artifact ref. */
    private fun DocumentEntity.isRegistryOwned(): Boolean =
        artifactPaths.isPdfRegistered(fileUri) || artifactPaths.isThumbnailRegistered(thumbnailUri)

    private fun DocumentEntity.toDomainForList(): DocumentItem =
        toDomain().copy(
            thumbnailRef = thumbnailUri,
            thumbnailUri = null
        )

    private fun DocumentEntity.toDomainForDisplay(readableThumbnailPath: String?): DocumentItem =
        toDomain().copy(
            thumbnailRef = thumbnailUri,
            thumbnailUri = readableThumbnailPath
        )

    /** The readable copy of a stored thumbnail locator, whichever shape the column holds. */
    private suspend fun readableThumbnailPathOf(stored: String?): String? =
        artifactPaths.thumbnailPath(stored)?.let(documentStore::readableThumbnailPath)

    private suspend fun mapDocumentsForDisplay(entities: List<DocumentEntity>): List<DocumentItem> =
        withContext(dispatchers.io) {
            entities.map { it.toDomainForList() }
        }

    private suspend fun mapDocumentForDisplay(
        entity: DocumentEntity,
        resolveReadableThumbnail: Boolean
    ): DocumentItem =
        withContext(dispatchers.io) {
            val pdfPath = artifactPaths.pdfPath(entity.fileUri)
            val isFileAvailable = pdfPath != null && documentStore.exists(pdfPath)
            val document = if (resolveReadableThumbnail && isFileAvailable) {
                entity.toDomainForDisplay(readableThumbnailPathOf(entity.thumbnailUri))
            } else {
                entity.toDomainForList()
            }
            document.copy(
                isFileAvailable = isFileAvailable,
                pdfPath = pdfPath,
                pdfRef = artifactRefs.pdfRef(entity.id, entity.fileUri)
            )
        }

    private fun logDocumentsMapTiming(
        startedAt: Long,
        count: Int,
        thumbnailCount: Int,
        source: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("documents_map_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "count" to PrivacySafeString.count(count),
                "thumbnailCount" to PrivacySafeString.count(thumbnailCount),
                "source" to PrivacySafeString.safe(source)
            )
        )
    }

    private fun String.toInitialNameSource(): DocumentNameSource =
        when (this) {
            SOURCE_TYPE_SCAN, SOURCE_TYPE_IMPORT -> DocumentNameSource.GENERATED
            else -> DocumentNameSource.USER
        }

    /** Deletes the PDF and thumbnail of [entity], whichever shape their columns hold. */
    private suspend fun deleteStoredArtifacts(entity: DocumentEntity) {
        artifactPaths.pdfPath(entity.fileUri)?.let(documentStore::deleteArtifact)
        artifactPaths.thumbnailPath(entity.thumbnailUri)?.let(documentStore::deleteArtifact)
    }

    private suspend fun deleteStoredOcrArtifacts(documentId: Long) {
        deleteStoredOcrArtifactRefs(artifactDao.getByDocumentId(documentId))
        deleteStoredOcrDerivedCacheRefs(dao.getOcrDerivedCacheByDocumentId(documentId))
    }

    /**
     * Deletes the stored OCR text artifacts of [entity], whichever shape their columns hold. A
     * column that resolves to nothing — a materialised ref, whose file the registry owns — is left
     * alone rather than deleted through a value this repository can no longer locate.
     */
    private suspend fun deleteStoredOcrArtifactRefs(entity: DocumentOcrArtifactEntity?) {
        documentStore.deleteTextArtifact(artifactPaths.ocrTextValue(entity?.qualitySummaryJson))
        documentStore.deleteTextArtifact(artifactPaths.ocrTextValue(entity?.layoutJson))
        documentStore.deleteTextArtifact(artifactPaths.ocrTextValue(entity?.extractedTextSnapshot))
    }

    /** Derived caches carry no refs (slice 4B left them out), so their columns need no resolution. */
    private fun deleteStoredOcrDerivedCacheRefs(entity: DocumentOcrDerivedCacheEntity?) {
        documentStore.deleteTextArtifact(entity?.entitiesJson)
        documentStore.deleteTextArtifact(entity?.segmentsJson)
        documentStore.deleteTextArtifact(entity?.smartSummaryJson)
    }
}
