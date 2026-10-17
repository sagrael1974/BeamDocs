package com.rafaelpaula.beamdocs.signatures.domain.repository

import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome

interface PdfSigningRepository {
    suspend fun renderPage(
        documentId: Long,
        pageIndex: Int,
        targetWidth: Int = DEFAULT_SIGNING_PREVIEW_MAX_WIDTH
    ): SignaturePagePreview?

    suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion?

    /** Writes one new copy with [stamps] drawn in list order; the original stays unchanged. */
    suspend fun createSignedCopy(
        documentId: Long,
        stamps: List<PlacedStamp>
    ): SignedPdfOutcome

    companion object {
        const val DEFAULT_SIGNING_PREVIEW_MAX_WIDTH = 1_200
    }
}
