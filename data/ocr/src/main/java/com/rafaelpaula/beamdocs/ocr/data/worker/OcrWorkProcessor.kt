package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrStoredTextNormalizer
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class OcrWorkProcessor @Inject constructor(
    private val repository: DocumentsRepository,
    private val extraction: OcrDocumentExtraction,
    private val analysis: OcrDocumentAnalysis,
    private val artifactPersistence: OcrArtifactPersistence,
    private val flowObserver: OcrFlowObserver,
    private val privacyLogger: PrivacyLogger
) {

    /**
     * Runs OCR for one document. Cancellation propagates unchanged: a stopped worker writes no
     * success, no failure and asks for no retry, because WorkManager decides what happens next.
     */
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

            if (extractionResult == null) {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_FAILED)
                privacyLogger.debug(SafeErrorCode.of("ocr_extraction_failed"), ocrMetadata(documentId))
                return OcrWorkOutcome.SUCCESS
            }

            val normalizedText = OcrStoredTextNormalizer.normalize(extractionResult.text)
            if (!extractionResult.hasText || normalizedText.isBlank()) {
                return writeResultWithoutText(documentId, extractionResult.coverage)
            }

            if (!extractionResult.coverage.isComplete) {
                // Failed or skipped pages leave the text incomplete. The pages that produced text
                // are still persisted as a normal success, and the coverage travels with them.
                recordIncompleteCoverage(documentId, extractionResult.coverage)
            }

            val analysisPayload = try {
                flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_STARTED)
                analysis.analyze(extractionResult, document.createdAt) {
                    privacyLogger.debug(SafeErrorCode.of("language_id_detection_failed"), ocrMetadata(documentId))
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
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
        } catch (cancellation: CancellationException) {
            throw cancellation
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

    /**
     * An extraction without text means "no text" only when no page failed. A failed page may hold
     * text, so its absence is not evidence that the document has none.
     */
    private suspend fun writeResultWithoutText(
        documentId: Long,
        coverage: OcrExtractionCoverage
    ): OcrWorkOutcome {
        if (coverage.failedPageIndices.isEmpty()) {
            repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
            flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
            privacyLogger.debug(SafeErrorCode.of("ocr_no_readable_text"), ocrMetadata(documentId))
        } else {
            repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_FAILED, coverageMetadata(coverage))
            privacyLogger.debug(SafeErrorCode.of("ocr_extraction_failed"), ocrMetadata(documentId))
        }
        return OcrWorkOutcome.SUCCESS
    }

    private fun recordIncompleteCoverage(documentId: Long, coverage: OcrExtractionCoverage) {
        flowObserver.record(
            documentId = documentId,
            event = OcrFlowEvent.INCOMPLETE_COVERAGE,
            metadata = coverageMetadata(coverage)
        )
        privacyLogger.warn(
            SafeErrorCode.of("ocr_incomplete_page_coverage"),
            ocrMetadata(
                documentId,
                "pageCount" to PrivacySafeString.count(coverage.totalPages),
                "failedPages" to PrivacySafeString.count(coverage.failedPageIndices.size),
                "skippedPages" to PrivacySafeString.count(coverage.skippedPageIndices.size)
            )
        )
    }

    private fun coverageMetadata(coverage: OcrExtractionCoverage): Map<String, String> =
        mapOf(
            "pageCount" to coverage.totalPages.toString(),
            "failedPages" to coverage.failedPageIndices.size.toString(),
            "skippedPages" to coverage.skippedPageIndices.size.toString()
        )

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
