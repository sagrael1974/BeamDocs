package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.ocr.data.DocumentNameLanguageResolver
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisRequest
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrStructuralSegmenter
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class OcrDocumentAnalysis @Inject constructor(
    private val analyzer: DocumentIntelligenceAnalyzer,
    private val settingsRepository: SettingsRepository,
    private val textCleaner: TextCleaner,
    private val languageDetector: DocumentLanguageDetector
) {
    private val structuralSegmenter = OcrStructuralSegmenter()

    suspend fun analyze(
        extraction: OcrExtractionResult,
        createdAtMillis: Long,
        onLanguageDetectionFailure: () -> Unit
    ): OcrAnalysisPayload {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(extraction)
        val documentText = textCleaner.cleanToDocumentText(extraction).copy(
            structuralSegments = structuralSegmenter.analyze(layout).segments
        )
        val namingMode = settingsRepository.documentNamingModeFlow.first()
        val nameLanguage = DocumentNameLanguageResolver.resolve(settingsRepository.languageFlow.first())
        val detectedLanguage = runCatching { languageDetector.detect(documentText) }
            .getOrElse { error ->
                if (error is CancellationException) throw error
                onLanguageDetectionFailure()
                null
            }
        return OcrAnalysisPayload(
            layout = layout,
            analysis = analyzer.analyzeWithCorrectionMemory(
                DocumentAnalysisRequest(
                    ocrText = documentText,
                    createdAtMillis = createdAtMillis,
                    namingMode = namingMode,
                    detectedLanguage = detectedLanguage,
                    nameLanguage = nameLanguage
                )
            )
        )
    }
}

data class OcrAnalysisPayload(
    val layout: CanonicalOcrLayout,
    val analysis: DocumentAnalysisResult
)
