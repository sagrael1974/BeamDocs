package com.rafaelpaula.beamdocs.documents.domain.intelligence

interface DocumentIntelligenceAnalyzer {
    fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult
}
