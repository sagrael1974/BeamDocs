package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.data.local.toEntity
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingScanSessionRepositoryImpl @Inject constructor(
    private val dao: PendingScanSessionDao,
    private val documentsRepository: DocumentsRepository,
    private val artifacts: PendingScanArtifactAccess
) : PendingScanSessionRepository {

    override suspend fun upsertSession(session: PendingScanSession) {
        dao.upsert(session.toEntity())
    }

    override suspend fun getSession(sessionId: String): PendingScanSession? =
        dao.getById(sessionId)?.toDomain(artifacts)

    override fun observeSession(sessionId: String): Flow<PendingScanSession?> =
        dao.observeById(sessionId).map { it?.toDomain(artifacts) }

    override suspend fun updateStatus(
        sessionId: String,
        status: PendingScanSessionStatus,
        errorCode: String?,
        updatedAt: Long
    ) {
        dao.updateStatus(
            sessionId = sessionId,
            status = status,
            errorCode = errorCode,
            updatedAt = updatedAt
        )
    }

    override suspend fun markSessionActive(
        sessionId: String,
        lastOpenedAt: Long,
        activeLeaseUntil: Long
    ) {
        dao.markActive(
            sessionId = sessionId,
            lastOpenedAt = lastOpenedAt,
            activeLeaseUntil = activeLeaseUntil
        )
    }

    override suspend fun attachFinalizedArtifacts(
        sessionId: String,
        documentId: Long,
        thumbnail: DocumentThumbnailRef?,
        updatedAt: Long
    ) {
        dao.attachFinalizedArtifacts(
            sessionId = sessionId,
            status = PendingScanSessionStatus.FINALIZED,
            documentId = documentId,
            thumbnailRef = thumbnail?.let(ArtifactRefCodec::encode),
            updatedAt = updatedAt
        )
    }

    override suspend fun markFinalized(sessionId: String, documentId: Long, updatedAt: Long) {
        dao.markFinalized(
            sessionId = sessionId,
            status = PendingScanSessionStatus.FINALIZED,
            documentId = documentId,
            updatedAt = updatedAt
        )
    }

    /**
     * The staged PDF always goes with the row. The pending thumbnail only goes when no document
     * claimed it: a finalized session hands its thumbnail to `documents.thumbnailUri`, and deleting
     * it here would strip the saved document of its preview.
     */
    override suspend fun deleteSession(sessionId: String) {
        dao.getById(sessionId)?.let { releaseArtifacts(it) }
        dao.deleteById(sessionId)
    }

    private suspend fun releaseArtifacts(session: PendingScanSessionEntity) {
        artifacts.removeStagedPdf(session.sessionId, session.stagedPdfRef)
        if (session.documentId == null) {
            artifacts.remove(session.thumbnailRef, ArtifactKind.DOCUMENT_THUMBNAIL)
        }
    }

    override suspend fun cleanupExpiredSessions(nowMillis: Long): PendingScanSessionCleanupResult {
        var deletedCount = 0
        dao.getByStatuses(CleanupStatuses)
            .filter { it.isExpiredForCleanup(nowMillis) }
            .forEach { session ->
                if (session.status == PendingScanSessionStatus.FINALIZED) {
                    val documentId = session.documentId ?: return@forEach
                    if (documentsRepository.getDocument(documentId) == null) return@forEach
                }

                releaseArtifacts(session)
                dao.deleteById(session.sessionId)
                deletedCount += 1
            }
        return PendingScanSessionCleanupResult(deletedSessionCount = deletedCount)
    }

    private fun PendingScanSessionEntity.isExpiredForCleanup(nowMillis: Long): Boolean {
        val activeLeaseUntil = activeLeaseUntil
        if (activeLeaseUntil != null && activeLeaseUntil > nowMillis) return false

        return when (status) {
            PendingScanSessionStatus.DISCARDED -> true
            PendingScanSessionStatus.FINALIZED ->
                documentId != null && updatedAt <= nowMillis - FINALIZED_RETENTION_MILLIS
            PendingScanSessionStatus.FINALIZE_FAILED ->
                updatedAt <= nowMillis - FINALIZE_FAILED_RETENTION_MILLIS
            PendingScanSessionStatus.READY_FOR_REVIEW ->
                updatedAt <= nowMillis - READY_FOR_REVIEW_RETENTION_MILLIS
            PendingScanSessionStatus.CREATING,
            PendingScanSessionStatus.FINALIZING -> false
        }
    }

    private companion object {
        val CleanupStatuses = listOf(
            PendingScanSessionStatus.DISCARDED,
            PendingScanSessionStatus.FINALIZED,
            PendingScanSessionStatus.FINALIZE_FAILED,
            PendingScanSessionStatus.READY_FOR_REVIEW
        )
        const val HOUR_MILLIS = 60L * 60L * 1000L
        const val DAY_MILLIS = 24L * HOUR_MILLIS
        const val FINALIZED_RETENTION_MILLIS = DAY_MILLIS
        const val FINALIZE_FAILED_RETENTION_MILLIS = 7L * DAY_MILLIS
        const val READY_FOR_REVIEW_RETENTION_MILLIS = 14L * DAY_MILLIS
    }
}
