package com.rafaelpaula.beamdocs.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.documents.data.worker.DocumentThumbnailRepairWorker
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class WorkManagerDocumentThumbnailRepairSchedulerTest {

    private val workManager: WorkManager = mock()
    private val scheduler = WorkManagerDocumentThumbnailRepairScheduler(workManager)

    @Test
    fun enqueue_usesSingleKeepUniqueWorkForThumbnailRepair() {
        whenever(
            workManager.enqueueUniqueWork(
                any<String>(),
                any<ExistingWorkPolicy>(),
                any<OneTimeWorkRequest>()
            )
        ).thenReturn(mock<Operation>())

        scheduler.enqueue()

        verify(workManager).enqueueUniqueWork(
            eq(DocumentThumbnailRepairWorker.UNIQUE_WORK_NAME),
            eq(ExistingWorkPolicy.KEEP),
            any<OneTimeWorkRequest>()
        )
    }
}
