package com.rafaelpaula.beamdocs.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkMonitor
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeWorkState
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.worker.PendingScanSessionFinalizeWorker
import javax.inject.Inject
import kotlin.time.TimeSource
import kotlinx.coroutines.withContext

class WorkManagerPendingScanSessionFinalizeScheduler @Inject constructor(
    private val workManager: WorkManager,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : PendingScanSessionFinalizeScheduler, PendingScanSessionFinalizeWorkMonitor {

    override fun enqueue(sessionId: String) {
        val startedAt = TimeSource.Monotonic.markNow()
        workManager.enqueueUniqueWork(
            PendingScanSessionFinalizeScheduler.uniqueWorkName(sessionId),
            ExistingWorkPolicy.KEEP,
            PendingScanSessionFinalizeWorker.createRequest(sessionId)
        )
        privacyLogger.debug(
            SafeErrorCode.of("pending_session_finalize_scheduler_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "policy" to PrivacySafeString.safe("keep"),
                "status" to PrivacySafeString.safe("enqueued")
            )
        )
    }

    override fun cancel(sessionId: String) {
        workManager.cancelUniqueWork(PendingScanSessionFinalizeScheduler.uniqueWorkName(sessionId))
    }

    override suspend fun getState(sessionId: String): PendingScanSessionFinalizeWorkState =
        withContext(dispatchers.io) {
            // Blocks in Future.get, never suspends. A CancellationException from it belongs to the
            // future, so it is a failed read; this coroutine's own cancellation lands at withContext.
            val workInfos = runCatchingNonSuspending {
                workManager
                    .getWorkInfosForUniqueWork(PendingScanSessionFinalizeScheduler.uniqueWorkName(sessionId))
                    .get()
            }.getOrDefault(emptyList())
            workInfos
                .toRecoveryState()
                ?: PendingScanSessionFinalizeWorkState.Missing
        }

    private fun List<WorkInfo>.toRecoveryState(): PendingScanSessionFinalizeWorkState? {
        val states = map { it.state }
        return when {
            WorkInfo.State.RUNNING in states -> PendingScanSessionFinalizeWorkState.Running
            WorkInfo.State.ENQUEUED in states -> PendingScanSessionFinalizeWorkState.Enqueued
            WorkInfo.State.BLOCKED in states -> PendingScanSessionFinalizeWorkState.Blocked
            WorkInfo.State.SUCCEEDED in states -> PendingScanSessionFinalizeWorkState.Succeeded
            WorkInfo.State.FAILED in states -> PendingScanSessionFinalizeWorkState.Failed
            WorkInfo.State.CANCELLED in states -> PendingScanSessionFinalizeWorkState.Cancelled
            else -> null
        }
    }

}
