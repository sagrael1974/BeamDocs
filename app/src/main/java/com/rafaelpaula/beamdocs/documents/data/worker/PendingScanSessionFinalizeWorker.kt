package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.worker.FinalizePendingScanSessionResult
import com.rafaelpaula.beamdocs.worker.FinalizePendingScanSessionUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@HiltWorker
class PendingScanSessionFinalizeWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val finalizePendingScanSession: FinalizePendingScanSessionUseCase,
    private val privacyLogger: PrivacyLogger
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getString(PendingScanSessionFinalizeScheduler.INPUT_SESSION_ID)
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        val startedAt = TimeSource.Monotonic.markNow()
        return try {
            val result = finalizePendingScanSession(sessionId)
            privacyLogger.debug(
                SafeErrorCode.of("pending_session_finalize_worker_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe(result.statusName())
                )
            )
            Result.success()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            privacyLogger.warn(
                SafeErrorCode.of("pending_session_finalize_worker_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe("retry")
                )
            )
            Result.retry()
        }
    }

    private fun FinalizePendingScanSessionResult.statusName(): String =
        when (this) {
            is FinalizePendingScanSessionResult.AlreadyFinalized -> "already_finalized"
            FinalizePendingScanSessionResult.DocumentGone -> "document_gone"
            FinalizePendingScanSessionResult.Failed -> "failed"
            is FinalizePendingScanSessionResult.Finalized -> "finalized"
            FinalizePendingScanSessionResult.NotFinalizable -> "not_finalizable"
            FinalizePendingScanSessionResult.NotFound -> "not_found"
        }

    companion object {
        private const val FINALIZE_BACKOFF_SECONDS = 30L

        fun createRequest(sessionId: String): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<PendingScanSessionFinalizeWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(PendingScanSessionFinalizeScheduler.INPUT_SESSION_ID, sessionId)
                        .build()
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    FINALIZE_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()
    }
}
