package com.rafaelpaula.beamdocs.documents.domain.intelligence

interface DocumentIntelligenceAnalyzer {
    fun analyze(request: DocumentAnalysisRequest): DocumentAnalysisResult

    suspend fun analyzeWithCorrectionMemory(request: DocumentAnalysisRequest): DocumentAnalysisResult =
        analyze(request)
}
