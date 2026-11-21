package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis

/** A document's OCR status, its result and the stored layout. */
interface DocumentOcrState {
    suspend fun getReadyOcrLayoutJson(id: Long): String?
    suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus)
    suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String? = null,
        namingFinalPrivacyBand: PrivacySafetyBand? = null,
        namingSuppressedFieldCount: Int = 0,
        suggestedNameBasis: SuggestedNameBasis? = null,
        artifact: OcrArtifactWrite
    )
}
