package com.rafaelpaula.beamdocs.documents.startup

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import java.time.Clock
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * The startup cleanup of abandoned drafts, one step of [DocumentsStartupMaintenance]. Only drafts
 * that were never saved are removed, and only after they have been abandoned for
 * [PENDING_DRAFT_CLEANUP_AGE_MS]; a saved document is never touched. An ordinary failure is logged
 * and swallowed; a cancellation propagates.
 */
class StalePendingDraftCleanup @Inject constructor(
    private val repository: DocumentMaintenance,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
    private val clock: Clock
) {
    suspend fun cleanupStalePendingDrafts() {
        val startedAt = TimeSource.Monotonic.markNow()
        try {
            val cutoffMillis = clock.millis() - PENDING_DRAFT_CLEANUP_AGE_MS
            repository.cleanupExpiredCaches()
            val deletedCount = deleteExpiredDrafts(cutoffMillis)
            // Read after the draft cleanup, as before B3b: a session that expires meanwhile goes now.
            val sessionCleanupResult = pendingScanSessionRepository.cleanupExpiredSessions(clock.millis())
            if (deletedCount > 0) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_drafts_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(deletedCount))
                )
            }
            if (sessionCleanupResult.deletedSessionCount > 0) {
                privacyLogger.debug(
                    SafeErrorCode.of("stale_pending_sessions_cleaned"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(sessionCleanupResult.deletedSessionCount))
                )
            }
            logCleanupPendingDraftsTiming(startedAt, status = "ready", deletedCount = deletedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "cleanup_pending_drafts_failed")
            logCleanupPendingDraftsTiming(startedAt, status = "failed", deletedCount = 0)
        }
    }

    /**
     * One draft per call (DQ4), each through [DeleteDocumentUseCase], which cancels its OCR first
     * and deletes it only if it is still an expired draft inside the deletion transaction. An
     * ordinary failure leaves only that draft and the others still go; a cancellation stops them all.
     */
    private suspend fun deleteExpiredDrafts(cutoffMillis: Long): Int =
        repository.getExpiredPendingDraftIds(cutoffMillis).count { documentId ->
            try {
                deleteDocument.deleteExpiredDraft(documentId, cutoffMillis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorTracker.logNonFatal(e, "cleanup_pending_draft_failed")
                false
            }
        }

    private fun logCleanupPendingDraftsTiming(
        startedAt: TimeMark,
        status: String,
        deletedCount: Int
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("pending_drafts_cleanup_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "deletedCount" to PrivacySafeString.count(deletedCount)
            )
        )
    }
}

private const val PENDING_DRAFT_CLEANUP_AGE_MS = 24 * 60 * 60 * 1000L
