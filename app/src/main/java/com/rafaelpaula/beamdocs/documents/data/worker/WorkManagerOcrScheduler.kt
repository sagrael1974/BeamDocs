package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkManagerOcrScheduler @Inject constructor(
    private val workManager: WorkManager
) : OcrScheduler {

    override fun enqueue(documentId: Long) {
        val ocrWork = OneTimeWorkRequestBuilder<OcrWorker>()
            .setInputData(workDataOf(OcrWorker.KEY_DOCUMENT_ID to documentId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, OCR_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            OcrWorker.getWorkName(documentId),
            ExistingWorkPolicy.REPLACE,
            ocrWork
        )
    }

    override fun cancel(documentId: Long) {
        workManager.cancelUniqueWork(OcrWorker.getWorkName(documentId))
    }

    private companion object {
        const val OCR_BACKOFF_SECONDS = 30L
    }
}
