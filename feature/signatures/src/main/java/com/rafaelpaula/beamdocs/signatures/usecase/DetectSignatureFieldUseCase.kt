package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import com.rafaelpaula.beamdocs.signatures.policy.SignatureFieldScanPolicy
import javax.inject.Inject

/**
 * Scans the pages [SignatureFieldScanPolicy] selects (last-first, budgeted) for a
 * signature field, returning the first hit tagged with the page it was found on.
 * Runs off the load path so the preview is never blocked by OCR.
 */
class DetectSignatureFieldUseCase @Inject constructor(
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(documentId: Long, pageCount: Int): SignatureFieldSuggestion? {
        for (pageIndex in SignatureFieldScanPolicy.pagesToScan(pageCount)) {
            val preview = pdfSigningRepository.renderPage(documentId, pageIndex) ?: continue
            val suggestion = pdfSigningRepository.findSignatureField(preview) ?: continue
            return suggestion.copy(pageIndex = pageIndex)
        }
        return null
    }
}
