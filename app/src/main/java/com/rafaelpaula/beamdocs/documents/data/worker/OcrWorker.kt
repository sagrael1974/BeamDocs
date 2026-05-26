package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class OcrWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val processor: OcrWorkProcessor
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        if (documentId == -1L) return Result.failure()

        return when (processor.process(documentId, runAttemptCount)) {
            OcrWorkOutcome.SUCCESS -> Result.success()
            OcrWorkOutcome.RETRY -> Result.retry()
            OcrWorkOutcome.FAILURE -> Result.failure()
        }
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        const val WORK_NAME_PREFIX = "ocr_work_"
        
        fun getWorkName(documentId: Long) = "$WORK_NAME_PREFIX$documentId"
    }
}
