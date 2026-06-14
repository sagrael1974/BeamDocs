package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationScheduler
import javax.inject.Inject

class WorkManagerDocumentStorageMigrationScheduler @Inject constructor(
    private val workManager: WorkManager
) : DocumentStorageMigrationScheduler {

    override fun enqueue() {
        workManager.enqueueUniqueWork(
            DocumentStorageMigrationWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            DocumentStorageMigrationWorker.createRequest()
        )
    }
}
