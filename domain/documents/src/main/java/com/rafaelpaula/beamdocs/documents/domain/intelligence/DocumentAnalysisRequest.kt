package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode

/**
 * Complete input to the Smart Recognition pipeline.
 *
 * Keeping the analysis inputs together makes every caller state the text and
 * naming context explicitly, without losing OCR structure on the way in.
 */
data class DocumentAnalysisRequest(
    val ocrText: OcrDocumentText,
    val createdAtMillis: Long,
    val namingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
    val detectedLanguage: DetectedLanguage? = null,
    /** UI language for the generated type label; never changes OCR-derived document language. */
    val nameLanguage: String? = null
)
