package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.data.local.toSummary
import com.rafaelpaula.beamdocs.documents.data.local.toInitialNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import java.time.Clock
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentsRepositoryImpl @Inject constructor(
    private val dao: DocumentsDao,
    private val documentStore: SecureDocumentStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val pdfSelector: DocumentPdfSelector,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock
) : DocumentQueries,
    DocumentCommands,
    DocumentCreation,
    PendingDocuments,
    DocumentMaintenance {
    private val privacyLogger: PrivacyLogger = PrivacyLogger()

    override fun getDocuments(): Flow<List<DocumentItem>> =
        dao.getAll().map { list ->
            val startedAt = TimeSource.Monotonic.markNow()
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
            val startedAt = TimeSource.Monotonic.markNow()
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

    override fun observeUnfiledCount(): Flow<Int> = dao.observeUnfiledCount()

    override fun observeLatestScan(): Flow<LatestScanSummary?> =
        dao.observeLatestScan().map { row -> row?.toSummary() }

    override suspend fun getDocument(id: Long): DocumentItem? =
        getDocumentSnapshot(id, resolveReadableThumbnail = true)

    override suspend fun getDocumentSnapshot(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): DocumentItem? =
        run {
            val startedAt = TimeSource.Monotonic.markNow()
            dao.getById(id)
                ?.let { mapDocumentForDisplay(it, resolveReadableThumbnail) }
                .also { document ->
                privacyLogger.debug(
                    SafeErrorCode.of("document_detail_map_timing"),
                    PrivacyMetadata.of(
                        "documentRef" to DocumentRef.fromId(id).asMetadataValue(),
                        "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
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

    override fun getDocumentFlow(
        id: Long,
        resolveReadableThumbnail: Boolean
    ): Flow<DocumentItem?> =
        dao.observeById(id).map { entity ->
            val startedAt = TimeSource.Monotonic.markNow()
            entity
                ?.let { mapDocumentForDisplay(it, resolveReadableThumbnail) }
                .also { document ->
                privacyLogger.debug(
                    SafeErrorCode.of("document_detail_flow_map_timing"),
                    PrivacyMetadata.of(
                        "documentRef" to DocumentRef.fromId(id).asMetadataValue(),
                        "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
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
            createdAt = clock.millis(),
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
            createdAt = clock.millis(),
            pageCount = request.pageCount,
            fileSizeBytes = request.fileSizeBytes,
            requiresSignature = request.requiresSignature,
            sourceType = request.sourceType,
            isPending = false
        ),
        limit = limit
    )

    override suspend fun getPendingDocumentIdForSession(pendingSessionId: String): Long? =
        dao.getPendingBySessionId(pendingSessionId)?.id

    /**
     * Writes the archive-decided values as given (BK2a); the reader owns the v1-v3 defaults. A manual
     * type is written with its marker, so the OCR queued after the restore keeps it.
     */
    override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> {
        if (documents.isEmpty()) return emptyList()
        val entities = documents.map { document ->
            DocumentEntity(
                fileName = document.fileName,
                nameSource = document.nameSource,
                fileUri = document.fileRef,
                thumbnailUri = document.thumbnailRef,
                createdAt = document.createdAt,
                pageCount = document.pageCount,
                fileSizeBytes = document.fileSizeBytes,
                requiresSignature = document.requiresSignature,
                sourceType = document.sourceType,
                category = document.manualType?.category,
                analysisType = document.manualType?.analysisType,
                typeSource = if (document.manualType != null) DocumentTypeSource.USER else DocumentTypeSource.AUTO,
                folderId = document.folderId,
                isFavorite = document.isFavorite,
                isPending = document.isPending,
                revisionNumber = document.revision?.revision ?: 0L,
                currentPdfRef = document.revision?.currentRef,
                editingPayloadRef = document.revision?.elementsRef,
                signatureSnapshotRef = document.revision?.signatureRef
            )
        }
        return dao.insertAllAtomically(entities)
    }

    override suspend fun renameDocument(id: Long, newName: String) =
        renameDocumentWithNameSource(id, newName, DocumentNameSource.USER)

    override suspend fun renameDocumentWithNameSource(
        id: Long,
        newName: String,
        nameSource: DocumentNameSource
    ) = withContext(dispatchers.io) {
        if (dao.getById(id) == null) return@withContext
        // A PDF lives under its storage key, which a name never touches, so a rename only changes
        // the name columns. Since D3 group 1 a legacy path in `fileUri` is not moved either: it is
        // no longer read, and the D2 drain proved none is left.
        dao.updateFileName(id, pdfFileName(newName), nameSource)
    }

    override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> =
        dao.getPendingIdsOlderThan(cutoffMillis)

    override suspend fun cleanupExpiredCaches() = withContext(dispatchers.io) {
        documentStore.cleanupExpiredCaches()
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

    override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?) {
        dao.updateDocumentsFolder(ids, folderId)
    }

    override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean) {
        dao.updateRequiresSignature(id, requiresSignature)
    }

    override suspend fun updateFavorite(id: Long, isFavorite: Boolean) {
        dao.updateFavorite(id, isFavorite)
    }

    override suspend fun getDocumentCountByFolder(folderId: Long): Int =
        dao.getDocumentCountByFolder(folderId)

    override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?) {
        dao.updateSmartMetadata(id, category, suggestedName)
    }

    override suspend fun updateManualDocumentType(id: Long, documentType: DocumentType) {
        dao.updateManualDocumentType(id, analysisType = documentType.name, category = documentType.categoryKey)
    }

    private fun pdfFileName(name: String): String =
        if (name.endsWith(".pdf", ignoreCase = true)) name else "$name.pdf"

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
            val pdfPath = artifactPaths.pdfPath(pdfSelector.storedPdf(entity, DocumentPdfPurpose.VIEW))
            val isFileAvailable = pdfPath != null && documentStore.exists(pdfPath)
            val document = if (resolveReadableThumbnail && isFileAvailable) {
                entity.toDomainForDisplay(readableThumbnailPathOf(entity.thumbnailUri))
            } else {
                entity.toDomainForList()
            }
            document.copy(
                isFileAvailable = isFileAvailable,
                pdfPath = pdfPath,
                pdfRef = pdfSelector.select(entity, DocumentPdfPurpose.VIEW)?.ref
            )
        }

    private fun logDocumentsMapTiming(
        startedAt: TimeMark,
        count: Int,
        thumbnailCount: Int,
        source: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("documents_map_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "count" to PrivacySafeString.count(count),
                "thumbnailCount" to PrivacySafeString.count(thumbnailCount),
                "source" to PrivacySafeString.safe(source)
            )
        )
    }
}
