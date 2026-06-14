package com.rafaelpaula.beamdocs.documents.domain.intelligence

interface DocumentIntelligenceAnalyzer {
    fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult
    fun analyze(ocrText: OcrDocumentText, createdAtMillis: Long): DocumentAnalysisResult =
        analyze(ocrText.rawText, createdAtMillis)
}
