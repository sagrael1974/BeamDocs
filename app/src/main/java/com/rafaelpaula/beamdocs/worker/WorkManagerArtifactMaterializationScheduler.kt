package com.rafaelpaula.beamdocs.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import javax.inject.Inject

class WorkManagerArtifactMaterializationScheduler @Inject constructor(
    private val workManager: WorkManager
) : ArtifactMaterializationScheduler {
    override fun enqueue() {
        workManager.enqueueUniqueWork(
            ArtifactMaterializationWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            ArtifactMaterializationWorker.createRequest()
        )
    }
}
