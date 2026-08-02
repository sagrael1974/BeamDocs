package com.rafaelpaula.beamdocs.signatures.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome

interface PdfSigningRepository {
    suspend fun renderPage(
        pdfPath: String,
        pageIndex: Int,
        targetWidth: Int = DEFAULT_SIGNING_PREVIEW_MAX_WIDTH
    ): SignaturePagePreview?

    suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion?

    suspend fun createSignedCopy(
        document: DocumentItem,
        signaturePath: String,
        placement: SignaturePlacement
    ): SignedPdfOutcome

    companion object {
        const val DEFAULT_SIGNING_PREVIEW_MAX_WIDTH = 1_200
    }
}
