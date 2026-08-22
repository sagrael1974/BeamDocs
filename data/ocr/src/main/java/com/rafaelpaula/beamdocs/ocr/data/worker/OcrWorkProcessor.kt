package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject

class OcrWorkProcessor @Inject constructor(
    private val repository: DocumentsRepository,
    private val extraction: OcrDocumentExtraction,
    private val analysis: OcrDocumentAnalysis,
    private val artifactPersistence: OcrArtifactPersistence,
    private val flowObserver: OcrFlowObserver,
    private val privacyLogger: PrivacyLogger
) {

    suspend fun process(documentId: Long, runAttemptCount: Int): OcrWorkOutcome {
        privacyLogger.debug(
            SafeErrorCode.of("ocr_work_started"),
            ocrMetadata(documentId, "attempt" to PrivacySafeString.count(runAttemptCount))
        )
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
            // No resolved path means the data layer could not locate the PDF; there is nothing to
            // extract, which is the same outcome as an extraction that produced nothing.
            val extractionResult = extraction.extract(documentId, document.pdfPath, flowObserver)
            val text = extractionResult?.text

            if (extractionResult == null) {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_FAILED)
                privacyLogger.debug(SafeErrorCode.of("ocr_extraction_failed"), ocrMetadata(documentId))
                return OcrWorkOutcome.SUCCESS
            }

            if (text != null && extractionResult.hasText) {
                val normalizedText = text.replace(Regex("[\\s\\n\\r]+"), " ").trim()
                if (normalizedText.isBlank()) {
                    repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                    flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                    privacyLogger.debug(SafeErrorCode.of("ocr_no_readable_text"), ocrMetadata(documentId))
                    return OcrWorkOutcome.SUCCESS
                }

                if (extractionResult.failedPages > 0) {
                    // Some pages failed to OCR, but the pages that succeeded produced
                    // usable text. Persist that text as a normal success instead of
                    // discarding the whole document as FAILED; record the partial
                    // failure for observability and fall through to the success path.
                    flowObserver.record(
                        documentId = documentId,
                        event = OcrFlowEvent.PARTIAL_FAILURE,
                        metadata = mapOf(
                            "pageCount" to extractionResult.pageCount.toString(),
                            "successfulPages" to extractionResult.successfulPages.toString(),
                            "failedPages" to extractionResult.failedPages.toString()
                        )
                    )
                    privacyLogger.warn(
                        SafeErrorCode.of("ocr_partial_page_failure"),
                        ocrMetadata(
                            documentId,
                            "pageCount" to PrivacySafeString.count(extractionResult.pageCount),
                            "successfulPages" to PrivacySafeString.count(extractionResult.successfulPages),
                            "failedPages" to PrivacySafeString.count(extractionResult.failedPages)
                        )
                    )
                }

                val analysisPayload = try {
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_STARTED)
                    analysis.analyze(extractionResult, document.createdAt) {
                        privacyLogger.debug(SafeErrorCode.of("language_id_detection_failed"), ocrMetadata(documentId))
                    }
                } catch (e: Exception) {
                    privacyLogger.error(SafeErrorCode.of("document_analysis_failed"), ocrMetadata(documentId))
                    repository.updateOcrStatus(documentId, normalizedText, OcrStatus.FAILED)
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_FAILED)
                    return OcrWorkOutcome.SUCCESS
                }
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.ANALYSIS_DONE,
                    metadata = mapOf(
                        "documentType" to analysisPayload.analysis.documentType.name,
                        "confidenceBand" to confidenceBand(analysisPayload.analysis.confidence.overall)
                    )
                )

                artifactPersistence.persistSuccess(
                    documentId = documentId,
                    normalizedText = normalizedText,
                    extraction = extractionResult,
                    payload = analysisPayload
                )
                flowObserver.record(documentId, OcrFlowEvent.SUCCESS_WRITTEN)

                privacyLogger.debug(
                    SafeErrorCode.of("document_analysis_done"),
                    ocrMetadata(
                        documentId,
                        "documentType" to PrivacySafeString.safe(analysisPayload.analysis.documentType.categoryKey)
                    )
                )
                OcrWorkOutcome.SUCCESS
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                privacyLogger.debug(SafeErrorCode.of("ocr_no_readable_text"), ocrMetadata(documentId))
                OcrWorkOutcome.SUCCESS
            }
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("ocr_processor_failed"), ocrMetadata(documentId))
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

    private fun ocrMetadata(
        documentId: Long,
        vararg values: Pair<String, PrivacySafeString>
    ): PrivacyMetadata =
        PrivacyMetadata.of(
            "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
            *values
        )

    private companion object {
        private const val MAX_RETRY_ATTEMPTS = 2
    }
}

enum class OcrWorkOutcome {
    SUCCESS,
    RETRY,
    FAILURE
}
