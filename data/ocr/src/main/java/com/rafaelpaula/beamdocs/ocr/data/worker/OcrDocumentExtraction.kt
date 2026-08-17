package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import javax.inject.Inject

/** Opens the resolved document artifact only for local OCR extraction. */
class OcrDocumentExtraction @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val textExtractor: OcrTextExtractor
) {
    suspend fun extract(
        documentId: Long,
        pdfPath: String?,
        flowObserver: OcrFlowObserver
    ): OcrExtractionResult? =
        pdfPath?.let { resolvedPdfPath ->
            documentStore.withReadablePdfSuspending(resolvedPdfPath, ReadablePdfPurpose.OCR) { readablePdf ->
                textExtractor.extract(
                    pdfPath = readablePdf.absolutePath,
                    observer = OcrFlowExtractionObserver(documentId, flowObserver)
                )
            }
        }
}
