package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode

interface DocumentIntelligenceAnalyzer {
    fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult

    fun analyze(
        ocrText: String,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode
    ): DocumentAnalysisResult = analyze(ocrText, createdAtMillis)

    fun analyze(ocrText: OcrDocumentText, createdAtMillis: Long): DocumentAnalysisResult =
        analyze(ocrText.rawText, createdAtMillis)

    fun analyze(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode
    ): DocumentAnalysisResult = analyze(ocrText, createdAtMillis)

    fun analyze(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode,
        detectedLanguage: DetectedLanguage?
    ): DocumentAnalysisResult = analyze(ocrText, createdAtMillis, namingMode)

    suspend fun analyzeWithCorrectionMemory(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode,
        detectedLanguage: DetectedLanguage?
    ): DocumentAnalysisResult = analyze(ocrText, createdAtMillis, namingMode, detectedLanguage)
}
