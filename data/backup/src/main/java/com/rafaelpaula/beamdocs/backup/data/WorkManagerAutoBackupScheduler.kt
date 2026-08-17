package com.rafaelpaula.beamdocs.backup.data

import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.platform.backup.BackupWorkContracts
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkManagerAutoBackupScheduler @Inject constructor(
    private val workManager: WorkManager
) : AutoBackupScheduler {
    override fun enqueueNewPdf(documentId: Long) {
        val work = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setInputData(workDataOf(AutoBackupWorker.KEY_DOCUMENT_ID to documentId))
            .addTag(BackupWorkContracts.WRITE_TAG)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, AUTO_BACKUP_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            AutoBackupWorker.getWorkName(documentId),
            ExistingWorkPolicy.KEEP,
            work
        )
    }

    private companion object {
        const val AUTO_BACKUP_BACKOFF_SECONDS = 30L
    }
}
