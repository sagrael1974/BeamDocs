package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import javax.inject.Inject
import timber.log.Timber

/**
 * Orchestrates the Document Intelligence pipeline.
 */
class DocumentAnalyzer @Inject constructor(
    private val textCleaner: TextCleaner,
    private val entityReader: OcrTextEntityReader,
    private val candidateExtractor: DocumentCandidateExtractor,
    private val understandingEngine: DocumentUnderstandingEngine,
    private val modelClassifier: DocumentTypeModelClassifier
) : DocumentIntelligenceAnalyzer {

    override fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
        val text = textCleaner.cleanToDocumentText(ocrText)
        return analyze(text, createdAtMillis)
    }

    override fun analyze(ocrText: OcrDocumentText, createdAtMillis: Long): DocumentAnalysisResult {
        val text = ocrText
        val detectedEntities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(text, detectedEntities)
        val modelSignal = modelClassifier.classify(text, candidateSet)
        val understanding = understandingEngine.understand(candidateSet, createdAtMillis, modelSignal)
        val typeResult = candidateSet.classification

        Timber.d(
            "Document Intelligence: type=%s score=%.2f second=%s/%.2f confidence=%.2f candidates=%d entities=%s model=%s evidence=%s",
            understanding.analysis.documentType,
            typeResult.score,
            typeResult.secondBestType?.name ?: "none",
            typeResult.secondBestScore,
            understanding.analysis.confidence.overall,
            understanding.candidates.size,
            detectedEntities.groupingBy { it.type }.eachCount(),
            modelSignal?.let { "${it.suggestedType}/${"%.2f".format(it.confidence)}" } ?: "none",
            typeResult.evidenceSummary()
        )

        return understanding.analysis
    }
}
