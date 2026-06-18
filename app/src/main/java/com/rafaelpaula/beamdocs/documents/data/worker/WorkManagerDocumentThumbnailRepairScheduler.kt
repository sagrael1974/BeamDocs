package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import javax.inject.Inject

class WorkManagerDocumentThumbnailRepairScheduler @Inject constructor(
    private val workManager: WorkManager
) : DocumentThumbnailRepairScheduler {

    override fun enqueue() {
        workManager.enqueueUniqueWork(
            DocumentThumbnailRepairWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            DocumentThumbnailRepairWorker.createRequest()
        )
    }
}
