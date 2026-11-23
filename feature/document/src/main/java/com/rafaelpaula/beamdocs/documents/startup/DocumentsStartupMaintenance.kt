package com.rafaelpaula.beamdocs.documents.startup

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ProcessStartBoundary
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import java.util.concurrent.atomic.AtomicBoolean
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
 * under the splash never qualifies. The draft cleanup itself is [StalePendingDraftCleanup].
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
    private val staleDraftCleanup: StalePendingDraftCleanup,
    private val thumbnailRepairScheduler: DocumentThumbnailRepairScheduler,
    private val leftoverSweep: ProcessLeftoverSweep,
    private val processStartBoundary: ProcessStartBoundary,
    private val privacyLogger: PrivacyLogger,
    private val errorTracker: ErrorTracker,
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
            staleDraftCleanup.cleanupStalePendingDrafts()
            enqueueThumbnailRepair()
        }
    }

    /**
     * Counts only, under one fixed code (a skipped time boundary has its own): no name or path is
     * ever logged. Without a boundary the time-based families are skipped, but the sweep still runs
     * for the families swept by liveness (restore staging, SEC2e2), which need no clock.
     */
    private suspend fun sweepProcessLeftovers() {
        val processStartMillis = processStartBoundary.millisOrNull()
        if (processStartMillis == null) {
            privacyLogger.debug(SafeErrorCode.of("process_leftover_sweep_skipped"))
        }
        try {
            val result = leftoverSweep.sweep(processStartMillis)
            privacyLogger.debug(
                SafeErrorCode.of("process_leftover_sweep"),
                PrivacyMetadata.of(
                    "removed" to PrivacySafeString.count(result.removed),
                    "kept" to PrivacySafeString.count(result.kept),
                    "failed" to PrivacySafeString.count(result.failed),
                    "timeFamilies" to PrivacySafeString.safe(if (processStartMillis == null) "skipped" else "swept")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorTracker.logNonFatal(e, "process_leftover_sweep_failed")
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
}

private const val STARTUP_MAINTENANCE_DWELL_MS = 2_500L
