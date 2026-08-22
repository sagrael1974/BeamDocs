package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.WorkManager
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class WorkManagerDocumentStorageMigrationSchedulerTest {

    private val workManager: WorkManager = mock()
    private val scheduler = WorkManagerDocumentStorageMigrationScheduler(workManager)

    @Test
    fun enqueue_usesSingleKeepUniqueWorkForStorageMigration() {
        whenever(
            workManager.enqueueUniqueWork(
                any<String>(),
                any<ExistingWorkPolicy>(),
                any<OneTimeWorkRequest>()
            )
        ).thenReturn(mock<Operation>())

        scheduler.enqueue()

        verify(workManager).enqueueUniqueWork(
            eq(DocumentStorageMigrationWorker.UNIQUE_WORK_NAME),
            eq(ExistingWorkPolicy.KEEP),
            any<OneTimeWorkRequest>()
        )
    }
}
