package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject
import timber.log.Timber

class OcrWorkProcessor @Inject constructor(
    private val repository: DocumentsRepository,
    private val ocrTextExtractor: OcrTextExtractor,
    private val analyzer: DocumentIntelligenceAnalyzer,
    private val textCleaner: TextCleaner,
    private val flowObserver: OcrFlowObserver
) {

    suspend fun process(documentId: Long, runAttemptCount: Int): OcrWorkOutcome {
        Timber.d("Starting OCR work for document: $documentId")
        flowObserver.record(
            documentId = documentId,
            event = OcrFlowEvent.WORK_STARTED,
            metadata = mapOf("attempt" to runAttemptCount.toString())
        )

        return try {
            val document = repository.getDocument(documentId)
            if (document == null) {
                flowObserver.record(documentId, OcrFlowEvent.DOCUMENT_LOAD_FAILED)
                return OcrWorkOutcome.FAILURE
            }

            repository.updateOcrStatus(documentId, null, OcrStatus.PROCESSING)
            flowObserver.record(documentId, OcrFlowEvent.STATUS_PROCESSING_WRITTEN)

            flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_STARTED)
            val extraction = ocrTextExtractor.extract(
                pdfPath = document.fileUri,
                observer = OcrFlowExtractionObserver(documentId, flowObserver)
            )
            val text = extraction?.text

            if (extraction == null) {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_FAILED)
                Timber.d("OCR failed before text extraction completed for document: $documentId")
                return OcrWorkOutcome.SUCCESS
            }

            if (text != null && extraction.hasText) {
                val normalizedText = text.replace(Regex("[\\s\\n\\r]+"), " ").trim()
                if (normalizedText.isBlank()) {
                    repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                    flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                    Timber.d("OCR completed without readable text for document: $documentId")
                    return OcrWorkOutcome.SUCCESS
                }

                if (extraction.failedPages > 0) {
                    repository.updateOcrStatus(documentId, normalizedText, OcrStatus.FAILED)
                    flowObserver.record(
                        documentId = documentId,
                        event = OcrFlowEvent.PARTIAL_FAILURE,
                        metadata = mapOf(
                            "pageCount" to extraction.pageCount.toString(),
                            "successfulPages" to extraction.successfulPages.toString(),
                            "failedPages" to extraction.failedPages.toString()
                        )
                    )
                    Timber.w(
                        "OCR completed with partial page failures for document: $documentId (${extraction.successfulPages}/${extraction.pageCount} pages)"
                    )
                    return OcrWorkOutcome.SUCCESS
                }

                val analysis = try {
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_STARTED)
                    analyzer.analyze(textCleaner.cleanToDocumentText(extraction), document.createdAt)
                } catch (e: Exception) {
                    Timber.e(e, "Document Intelligence analysis failed for document: $documentId")
                    repository.updateOcrStatus(documentId, normalizedText, OcrStatus.FAILED)
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_FAILED)
                    return OcrWorkOutcome.SUCCESS
                }
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.ANALYSIS_DONE,
                    metadata = mapOf(
                        "documentType" to analysis.documentType.name,
                        "confidenceBand" to confidenceBand(analysis.confidence.overall)
                    )
                )

                repository.updateOcrSuccessWithAnalysis(
                    id = documentId,
                    text = normalizedText,
                    category = analysis.documentType.categoryKey,
                    suggestedName = analysis.suggestedName,
                    analysisType = analysis.documentType.name,
                    analysisIssuer = analysis.entities.issuer,
                    analysisDate = analysis.entities.date,
                    analysisConfidence = analysis.confidence.overall
                )
                flowObserver.record(documentId, OcrFlowEvent.SUCCESS_WRITTEN)

                Timber.d("OcrWorkProcessor: Intelligence analysis completed for ID $documentId. Category: ${analysis.documentType.categoryKey}")
                OcrWorkOutcome.SUCCESS
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                Timber.d("OCR completed without readable text for document: $documentId")
                OcrWorkOutcome.SUCCESS
            }
        } catch (e: Exception) {
            Timber.e(e, "OCR Worker crashed for document: $documentId")
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.RETRY_SCHEDULED,
                    metadata = mapOf("attempt" to runAttemptCount.toString())
                )
                OcrWorkOutcome.RETRY
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.FINAL_FAILURE_WRITTEN,
                    metadata = mapOf("attempt" to runAttemptCount.toString())
                )
                OcrWorkOutcome.SUCCESS
            }
        }
    }

    private fun confidenceBand(confidence: Float): String = when {
        confidence >= 0.7f -> "HIGH"
        confidence >= 0.4f -> "MEDIUM"
        else -> "LOW"
    }

    private companion object {
        private const val MAX_RETRY_ATTEMPTS = 2
    }
}

enum class OcrWorkOutcome {
    SUCCESS,
    RETRY,
    FAILURE
}
