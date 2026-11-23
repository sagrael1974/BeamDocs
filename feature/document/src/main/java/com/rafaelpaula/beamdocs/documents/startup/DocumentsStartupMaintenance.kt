package com.rafaelpaula.beamdocs.documents.startup

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ProcessStartBoundary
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The background work the app starts once per process, after the library has been visible and
 * active for [STARTUP_MAINTENANCE_DWELL_MS] without a break.
 *
 * The dwell keeps the work off the first frame, and it keeps it away from a draft that is still
 * on screen: a process restored straight into PostScan, a scan, App Lock or a Start that only sat
 * under the splash never qualifies. Only drafts that were never saved are removed, and only after
 * they have been abandoned for [PENDING_DRAFT_CLEANUP_AGE_MS]; a saved document is never touched.
 * First, the plaintext temps a killed earlier process left in the cache are swept, against the
 * boundary [ProcessStartBoundary] fixed at process start; its ordinary failure does not stop the
 * rest.
 *
 * **Once per process.** [tryStart] reserves the single attempt and launches it at once; the
 * reservation is never released, so a completed, failed or cancelled attempt is not repeated.
 * [startAfterDwell] reserves nothing while it waits: a dwell cut short leaves the attempt for the
 * next one.
 *
 * **Scope.** The attempt runs in this singleton's own process-lifetime scope, so finishing the
 * activity does not cancel it. The repositories own their IO; the scope only needs to live.
 */
@Singleton
class DocumentsStartupMaintenance @Inject constructor(
    private val repository: DocumentMaintenance,
    private val pendingScanSessionRepository: PendingScanSessionRepository,
    private val deleteDocument: DeleteDocumentUseCase,
    private val thumbnailRepairScheduler: DocumentThumbnailRepairScheduler,
    private val leftoverSweep: ProcessLeftoverSweep,
    private val processStartBoundary: ProcessStartBoundary,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
    private val clock: Clock,
    dispatchers: CoroutineDispatchers
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val reserved = AtomicBoolean(false)

    /**
     * Waits, in the caller's scope, for [eligible] to stay true for [STARTUP_MAINTENANCE_DWELL_MS],
     * then calls [tryStart]. A false value cancels the wait and the next true starts it again;
     * cancelling the caller cancels it too. Only the started attempt outlives the caller. The
     * value is read once more when the dwell ends, so a change not yet collected still counts.
     */
    suspend fun startAfterDwell(eligible: StateFlow<Boolean>) {
        eligible.collectLatest { isEligible ->
            if (isEligible && !reserved.get()) {
                delay(STARTUP_MAINTENANCE_DWELL_MS)
                if (eligible.value) tryStart()
            }
        }
    }

    /** Starts the maintenance now on the first call in this process; every later call does nothing. */
    fun tryStart() {
        if (!reserved.compareAndSet(false, true)) return
        scope.launch {
            privacyLogger.debug(SafeErrorCode.of("startup_maintenance_started"))
            sweepProcessLeftovers()
            cleanupStalePendingDrafts()
            enqueueThumbnailRepair()
        }
    }

    /** Counts only, under one fixed code: no name or path of a swept file is ever logged. */
    private suspend fun sweepProcessLeftovers() {
        val processStartMillis = processStartBoundary.millisOrNull() ?: return
        try {
            val result = leftoverSweep.sweep(processStartMillis)
            privacyLogger.debug(
                SafeErrorCode.of("process_leftover_sweep"),
                PrivacyMetadata.of(
                    "removed" to PrivacySafeString.count(result.removed),
                    "kept" to PrivacySafeString.count(result.kept),
                    "failed" to PrivacySafeString.count(result.failed)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "process_leftover_sweep_failed")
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
private const val STARTUP_MAINTENANCE_DWELL_MS = 2_500L
