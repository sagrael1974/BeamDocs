package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import javax.inject.Inject

/** Opens the resolved document artifact only for local OCR extraction. */
class OcrDocumentExtraction @Inject constructor(
    private val pdfAccess: DocumentPdfAccess,
    private val textExtractor: OcrTextExtractor
) {
    suspend fun extract(
        documentId: Long,
        flowObserver: OcrFlowObserver
    ): OcrExtractionResult? {
        return when (val read = pdfAccess.withPdf(documentId, DocumentPdfPurpose.OCR) { readablePdf ->
                textExtractor.extract(
                    pdfPath = readablePdf.absolutePath,
                    observer = OcrFlowExtractionObserver(documentId, flowObserver)
                )
            }) {
            is DocumentPdfReadResult.Read -> read.value
            DocumentPdfReadResult.Unavailable -> null
        }
    }
}
