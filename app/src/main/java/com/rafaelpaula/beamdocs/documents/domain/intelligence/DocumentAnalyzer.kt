package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import javax.inject.Inject
import timber.log.Timber

/**
 * Orchestrates the Document Intelligence pipeline.
 */
class DocumentAnalyzer @Inject constructor(
    private val textCleaner: TextCleaner,
    private val candidateExtractor: DocumentCandidateExtractor,
    private val understandingEngine: DocumentUnderstandingEngine,
    private val modelClassifier: DocumentTypeModelClassifier
) : DocumentIntelligenceAnalyzer {

    override fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
        val text = textCleaner.cleanToDocumentText(ocrText)
        val candidateSet = candidateExtractor.extract(text)
        val modelSignal = modelClassifier.classify(text, candidateSet)
        val understanding = understandingEngine.understand(candidateSet, createdAtMillis, modelSignal)
        val typeResult = candidateSet.classification

        Timber.d(
            "Document Intelligence: type=%s score=%.2f second=%s/%.2f confidence=%.2f candidates=%d model=%s evidence=%s",
            understanding.analysis.documentType,
            typeResult.score,
            typeResult.secondBestType?.name ?: "none",
            typeResult.secondBestScore,
            understanding.analysis.confidence.overall,
            understanding.candidates.size,
            modelSignal?.let { "${it.suggestedType}/${"%.2f".format(it.confidence)}" } ?: "none",
            typeResult.evidenceSummary()
        )

        return understanding.analysis
    }
}
