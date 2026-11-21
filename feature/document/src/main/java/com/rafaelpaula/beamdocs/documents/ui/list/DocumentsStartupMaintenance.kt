package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import java.time.Clock
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The background work the app starts once per process, after its first screen is revealed.
 *
 * Both steps are deferred by [STARTUP_MAINTENANCE_DELAY_MS] so neither competes with the first
 * frame. Only drafts that were never saved are removed, and only after they have been abandoned
 * for [PENDING_DRAFT_CLEANUP_AGE_MS]; a saved document is never touched here.
 *
 * **Once per process.** [startOnce] reserves the single attempt before it launches, and the
 * reservation is never released: a completed, failed or cancelled attempt is not repeated, and
 * a rotation or a new activity in the same process starts nothing more.
 *
 * **Scope.** The work runs in this singleton's own process-lifetime scope, so finishing the
 * activity does not cancel it. The repositories own their IO; the scope only needs to live.
 */
@Singleton
class DocumentsStartupMaintenance @Inject constructor(
    private val repository: DocumentMaintenance,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val thumbnailRepairScheduler: DocumentThumbnailRepairScheduler,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
    private val clock: Clock,
    dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val reserved = AtomicBoolean(false)

    /** Starts the maintenance on the first call in this process; every later call does nothing. */
    fun startOnce() {
        if (!reserved.compareAndSet(false, true)) return
        scope.launch {
            delay(STARTUP_MAINTENANCE_DELAY_MS)
            privacyLogger.debug(SafeErrorCode.of("startup_maintenance_started"))
            cleanupStalePendingDrafts()
            enqueueThumbnailRepair()
        }
    }

    private suspend fun cleanupStalePendingDrafts() {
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

    private fun enqueueThumbnailRepair() {
        val startedAt = TimeSource.Monotonic.markNow()
        try {
            thumbnailRepairScheduler.enqueue()
            privacyLogger.debug(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe("enqueued")
                )
            )
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "enqueue_thumbnail_repair_failed")
            privacyLogger.warn(
                SafeErrorCode.of("thumbnail_repair_enqueue_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe("failed")
                )
            )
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
private const val STARTUP_MAINTENANCE_DELAY_MS = 2_500L
