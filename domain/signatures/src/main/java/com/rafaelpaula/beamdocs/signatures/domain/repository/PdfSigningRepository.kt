package com.rafaelpaula.beamdocs.signatures.domain.repository

import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview

interface PdfSigningRepository {
    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidth: Int = DEFAULT_SIGNING_PREVIEW_MAX_WIDTH
    ): SignaturePagePreview?

    suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion?

    companion object {
        const val DEFAULT_SIGNING_PREVIEW_MAX_WIDTH = 1_200
    }
}
