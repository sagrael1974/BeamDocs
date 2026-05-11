package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.core.ocr.OcrManager
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentClassifier
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber

@HiltWorker
class OcrWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: DocumentsRepository,
    private val ocrManager: OcrManager,
    private val classifier: DocumentClassifier
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        if (documentId == -1L) return Result.failure()

        Timber.d("Starting OCR work for document: $documentId")

        try {
            val document = repository.getDocument(documentId) ?: return Result.failure()
            
            repository.updateOcrStatus(documentId, null, OcrStatus.PROCESSING)
            
            val text = ocrManager.extractText(document.fileUri)
            
            if (text != null) {
                // Radical normalization: all whitespace/newlines -> single space, then trim
                val normalizedText = text.replace(Regex("[\\s\\n\\r]+"), " ").trim()
                if (normalizedText.isBlank()) {
                    repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                    Timber.d("OCR completed without readable text for document: $documentId")
                    return Result.success()
                }
                
                // Run Intelligent Classification
                val category = classifier.classify(normalizedText)
                val suggestedName = classifier.suggestName(category, text)
                
                repository.updateOcrStatus(documentId, normalizedText, OcrStatus.DONE)
                repository.updateSmartMetadata(documentId, category, suggestedName)
                
                Timber.d("OcrWorker: OCR & Classification completed for ID $documentId. Category: $category")
                return Result.success()
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                Timber.d("OCR completed without readable text for document: $documentId")
                return Result.success()
            }
        } catch (e: Exception) {
            Timber.e(e, "OCR Worker crashed for document: $documentId")
            repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            return Result.retry()
        }
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        const val WORK_NAME_PREFIX = "ocr_work_"
        
        fun getWorkName(documentId: Long) = "$WORK_NAME_PREFIX$documentId"
    }
}
