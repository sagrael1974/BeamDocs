package com.rafaelpaula.beamdocs.documents.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.core.ocr.OcrManager
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalyzer
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber

@HiltWorker
class OcrWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: DocumentsRepository,
    private val ocrManager: OcrManager,
    private val analyzer: DocumentAnalyzer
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
                
                // Run Intelligent Classification (V2)
                val analysis = analyzer.analyze(text, document.createdAt)
                
                repository.updateOcrStatus(documentId, normalizedText, OcrStatus.DONE)
                repository.updateDocumentAnalysis(
                    id = documentId,
                    category = analysis.documentType.categoryKey,
                    suggestedName = analysis.suggestedName,
                    analysisType = analysis.documentType.name,
                    analysisIssuer = analysis.entities.issuer,
                    analysisDate = analysis.entities.date,
                    analysisConfidence = analysis.confidence.overall
                )
                
                Timber.d("OcrWorker: Intelligence analysis completed for ID $documentId. Category: ${analysis.documentType.categoryKey}, Name: ${analysis.suggestedName}")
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
