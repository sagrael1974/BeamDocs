package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage

interface OcrFlowObserver {
    fun record(documentId: Long, event: OcrFlowEvent, metadata: Map<String, String> = emptyMap())
}

enum class OcrFlowEvent {
    WORK_STARTED,
    DOCUMENT_LOAD_FAILED,
    STATUS_PROCESSING_WRITTEN,
    EXTRACTION_STARTED,
    PDF_OPEN_STARTED,
    PDF_OPEN_FAILED,
    PDF_REJECTED_FILE_SIZE,
    PDF_REJECTED_PAGE_COUNT,
    SOURCE_TRIAGE_DONE,
    PAGE_RENDER_STARTED,
    PAGE_RENDER_DONE,
    PAGE_PREPROCESS_STARTED,
    PAGE_PREPROCESS_DONE,
    PAGE_RECOGNITION_STARTED,
    PAGE_RECOGNITION_DONE,
    PAGE_FAILED,
    EXTRACTION_DONE,
    EXTRACTION_FAILED,
    NO_TEXT,
    INCOMPLETE_COVERAGE,
    ANALYSIS_STARTED,
    ANALYSIS_DONE,
    ANALYSIS_FAILED,
    SUCCESS_WRITTEN,
    RETRY_SCHEDULED,
    FINAL_FAILURE_WRITTEN
}

internal class OcrFlowExtractionObserver(
    private val documentId: Long,
    private val flowObserver: OcrFlowObserver
) : OcrExtractionObserver {

    override fun record(event: OcrExtractionEvent) {
        flowObserver.record(
            documentId = documentId,
            event = event.stage.toFlowEvent(),
            metadata = event.toMetadata()
        )
    }
}

private fun OcrExtractionStage.toFlowEvent(): OcrFlowEvent = when (this) {
    OcrExtractionStage.PDF_OPEN_STARTED -> OcrFlowEvent.PDF_OPEN_STARTED
    OcrExtractionStage.PDF_OPEN_FAILED -> OcrFlowEvent.PDF_OPEN_FAILED
    OcrExtractionStage.PDF_REJECTED_FILE_SIZE -> OcrFlowEvent.PDF_REJECTED_FILE_SIZE
    OcrExtractionStage.PDF_REJECTED_PAGE_COUNT -> OcrFlowEvent.PDF_REJECTED_PAGE_COUNT
    OcrExtractionStage.SOURCE_TRIAGE_DONE -> OcrFlowEvent.SOURCE_TRIAGE_DONE
    OcrExtractionStage.PAGE_RENDER_STARTED -> OcrFlowEvent.PAGE_RENDER_STARTED
    OcrExtractionStage.PAGE_RENDER_DONE -> OcrFlowEvent.PAGE_RENDER_DONE
    OcrExtractionStage.PAGE_PREPROCESS_STARTED -> OcrFlowEvent.PAGE_PREPROCESS_STARTED
    OcrExtractionStage.PAGE_PREPROCESS_DONE -> OcrFlowEvent.PAGE_PREPROCESS_DONE
    OcrExtractionStage.PAGE_RECOGNITION_STARTED -> OcrFlowEvent.PAGE_RECOGNITION_STARTED
    OcrExtractionStage.PAGE_RECOGNITION_DONE -> OcrFlowEvent.PAGE_RECOGNITION_DONE
    OcrExtractionStage.PAGE_FAILED -> OcrFlowEvent.PAGE_FAILED
    OcrExtractionStage.EXTRACTION_DONE -> OcrFlowEvent.EXTRACTION_DONE
}

private fun OcrExtractionEvent.toMetadata(): Map<String, String> = buildMap {
    pageIndex?.let { put("pageIndex", it.toString()) }
    pageCount?.let { put("pageCount", it.toString()) }
    width?.let { put("width", it.toString()) }
    height?.let { put("height", it.toString()) }
    successfulPages?.let { put("successfulPages", it.toString()) }
    failedPages?.let { put("failedPages", it.toString()) }
    skippedPages?.let { put("skippedPages", it.toString()) }
    selectedSource?.let { put("selectedSource", it) }
    fallbackReason?.let { put("fallbackReason", it) }
    nativeTextAttempted?.let { put("nativeTextAttempted", it.toString()) }
    nativeTextPages?.let { put("nativeTextPages", it.toString()) }
    ocrPages?.let { put("ocrPages", it.toString()) }
    encodingSuspectPages?.let { put("encodingSuspectPages", it.toString()) }
}
