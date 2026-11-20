package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.usecase.RepairDocumentThumbnailsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit
import kotlin.time.TimeSource

@HiltWorker
class DocumentThumbnailRepairWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repairDocumentThumbnails: RepairDocumentThumbnailsUseCase,
    private val privacyLogger: PrivacyLogger
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val startedAt = TimeSource.Monotonic.markNow()
        return suspendRunCatching {
            val repairedCount = repairDocumentThumbnails()
            if (repairedCount > 0) {
                privacyLogger.debug(
                    SafeErrorCode.of("document_thumbnails_repaired"),
                    PrivacyMetadata.of("count" to PrivacySafeString.count(repairedCount))
                )
            }
            privacyLogger.debug(
                SafeErrorCode.of("thumbnail_repair_worker_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe("success"),
                    "repairedCount" to PrivacySafeString.count(repairedCount)
                )
            )
            Result.success()
        }.getOrElse {
            privacyLogger.warn(
                SafeErrorCode.of("thumbnail_repair_worker_timing"),
                PrivacyMetadata.of(
                    "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                    "status" to PrivacySafeString.safe("retry"),
                    "repairedCount" to PrivacySafeString.count(0)
                )
            )
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "document_thumbnail_repair"
        private const val THUMBNAIL_REPAIR_BACKOFF_SECONDS = 30L

        fun createRequest(): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<DocumentThumbnailRepairWorker>()
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    THUMBNAIL_REPAIR_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .build()
    }
}
