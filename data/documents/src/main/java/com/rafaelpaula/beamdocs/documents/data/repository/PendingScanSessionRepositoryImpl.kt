package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.data.local.toEntity
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingScanSessionRepositoryImpl @Inject constructor(
    private val dao: PendingScanSessionDao,
    private val documentsDao: DocumentsDao,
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

    /**
     * The staged PDF always goes with the row. The pending thumbnail only goes when no document
     * claimed it: a finalized session hands its thumbnail to `documents.thumbnailUri`, which is its
     * only owner from then on (SEC2a), and deleting it here would strip the saved document of its
     * preview. A session from an earlier build may still name that ref; it is ignored the same way.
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

    /**
     * Releases every session whose retention window has passed, one at a time.
     *
     * Each session is claimed before anything is released ([PendingScanSessionDao.claimForRelease]),
     * so a session opened after it was read is left alone, and a claimed session cannot be opened
     * again. Its row goes last, and only once its files are confirmed gone: a pass that fails or is cancelled in between leaves a DISCARDED
     * row the next pass releases, never a file no row names. One failing session does not stop
     * the others; the first failure is rethrown once all of them were tried.
     */
    override suspend fun cleanupExpiredSessions(nowMillis: Long): PendingScanSessionCleanupResult {
        val sessions = dao.getByStatuses(CleanupStatuses)
        val livingDocumentIds = livingDocumentIds(sessions)
        var deletedCount = 0
        var firstFailure: Exception? = null
        sessions
            .filter { it.isExpiredForCleanup(nowMillis, livingDocumentIds) }
            .forEach { session ->
                try {
                    if (releaseExpired(session, nowMillis)) deletedCount += 1
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: Exception) {
                    firstFailure?.addSuppressed(failure) ?: run { firstFailure = failure }
                }
            }
        firstFailure?.let { throw it }
        return PendingScanSessionCleanupResult(deletedSessionCount = deletedCount)
    }

    /** Asked of the documents table directly: a failed read throws instead of reading as absent. */
    private suspend fun livingDocumentIds(sessions: List<PendingScanSessionEntity>): Set<Long> =
        sessions.mapNotNull { it.documentId }
            .distinct()
            .chunked(EXISTENCE_QUERY_CHUNK)
            .flatMapTo(mutableSetOf()) { ids -> documentsDao.existingIds(ids) }

    private suspend fun releaseExpired(session: PendingScanSessionEntity, nowMillis: Long): Boolean {
        val claimed = dao.claimForRelease(
            sessionId = session.sessionId,
            seenStatus = session.status,
            seenUpdatedAt = session.updatedAt,
            seenLeaseUntil = session.activeLeaseUntil,
            claimedAt = nowMillis
        )
        if (claimed == 0) return false
        val stagedGone = artifacts.releaseStagedPdf(session.sessionId, session.stagedPdfRef)
        // Same rule as [releaseArtifacts]: a document took the thumbnail over and owns it.
        val thumbnailGone = session.documentId != null || artifacts.releaseThumbnail(session.thumbnailRef)
        if (!stagedGone || !thumbnailGone) return false
        return dao.deleteDiscarded(session.sessionId) == 1
    }

    /**
     * A session whose document is gone is an orphan: finalization cannot run again for it, because
     * the session still names that document, so nothing will ever use its staged PDF. Whoever
     * removed the document already released the thumbnail it took over.
     */
    private fun PendingScanSessionEntity.isExpiredForCleanup(
        nowMillis: Long,
        livingDocumentIds: Set<Long>
    ): Boolean {
        val activeLeaseUntil = activeLeaseUntil
        if (activeLeaseUntil != null && activeLeaseUntil > nowMillis) return false

        val documentId = documentId
        if (documentId != null && documentId !in livingDocumentIds && status in OrphanableStatuses) {
            return updatedAt <= nowMillis - ORPHANED_RETENTION_MILLIS
        }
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
            PendingScanSessionStatus.FINALIZING,
            PendingScanSessionStatus.FINALIZE_FAILED,
            PendingScanSessionStatus.READY_FOR_REVIEW
        )
        val OrphanableStatuses = setOf(
            PendingScanSessionStatus.FINALIZED,
            PendingScanSessionStatus.FINALIZING,
            PendingScanSessionStatus.FINALIZE_FAILED
        )
        const val HOUR_MILLIS = 60L * 60L * 1000L
        const val DAY_MILLIS = 24L * HOUR_MILLIS
        const val FINALIZED_RETENTION_MILLIS = DAY_MILLIS
        const val FINALIZE_FAILED_RETENTION_MILLIS = 7L * DAY_MILLIS
        const val READY_FOR_REVIEW_RETENTION_MILLIS = 14L * DAY_MILLIS
        const val ORPHANED_RETENTION_MILLIS = DAY_MILLIS
        const val EXISTENCE_QUERY_CHUNK = 500
    }
}
