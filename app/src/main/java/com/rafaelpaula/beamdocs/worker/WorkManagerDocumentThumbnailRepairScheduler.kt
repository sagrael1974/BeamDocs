package com.rafaelpaula.beamdocs.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.worker.DocumentThumbnailRepairWorker
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import javax.inject.Inject
import kotlin.time.TimeSource

class WorkManagerDocumentThumbnailRepairScheduler @Inject constructor(
    private val workManager: WorkManager,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) : DocumentThumbnailRepairScheduler {

    override fun enqueue() {
        val startedAt = TimeSource.Monotonic.markNow()
        workManager.enqueueUniqueWork(
            DocumentThumbnailRepairWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            DocumentThumbnailRepairWorker.createRequest()
        )
        privacyLogger.debug(
            SafeErrorCode.of("thumbnail_repair_scheduler_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "policy" to PrivacySafeString.safe("keep"),
                "status" to PrivacySafeString.safe("enqueued")
            )
        )
    }
}
