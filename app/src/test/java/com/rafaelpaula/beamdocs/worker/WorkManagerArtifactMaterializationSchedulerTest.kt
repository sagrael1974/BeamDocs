package com.rafaelpaula.beamdocs.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class WorkManagerArtifactMaterializationSchedulerTest {

    @Test
    fun `enqueue uses single keep unique work for materialization`() {
        val workManager: WorkManager = mock()
        whenever(
            workManager.enqueueUniqueWork(
                any<String>(),
                any<ExistingWorkPolicy>(),
                any<OneTimeWorkRequest>()
            )
        ).thenReturn(mock())

        WorkManagerArtifactMaterializationScheduler(workManager).enqueue()

        verify(workManager).enqueueUniqueWork(
            eq(ArtifactMaterializationWorker.UNIQUE_WORK_NAME),
            eq(ExistingWorkPolicy.KEEP),
            any<OneTimeWorkRequest>()
        )
    }
}
