package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import javax.inject.Inject
import timber.log.Timber

/**
 * Orchestrates the Document Intelligence pipeline.
 */
class DocumentAnalyzer @Inject constructor(
    private val textCleaner: TextCleaner,
    private val candidateExtractor: DocumentCandidateExtractor,
    private val confidenceScorer: ConfidenceScorer,
    private val nameGenerator: DocumentNameGenerator
) : DocumentIntelligenceAnalyzer {

    override fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
        // 1. Clean and normalize text
        val text = textCleaner.cleanToDocumentText(ocrText)
        
        // 2. Build ranked interpretations and keep the deterministic selection for V1
        val candidateSet = candidateExtractor.extract(text)
        val typeResult = candidateSet.classification
        
        Timber.d(
            "Document Intelligence: type=%s score=%.2f second=%s/%.2f confidence=%.2f candidates=%d evidence=%s",
            typeResult.type,
            typeResult.score,
            typeResult.secondBestType?.name ?: "none",
            typeResult.secondBestScore,
            typeResult.confidence,
            candidateSet.candidates.size,
            typeResult.evidenceSummary()
        )
        
        // 3. Extract entities
        val entities = candidateSet.selected.entities
        
        // 4. Calculate confidence
        val confidence = confidenceScorer.score(typeResult, entities)
        
        // 5. Generate suggested name
        val name = nameGenerator.generate(
            type = typeResult.type,
            entities = entities,
            confidence = confidence,
            createdAtMillis = createdAtMillis
        )
        
        return DocumentAnalysisResult(
            suggestedName = name,
            documentType = typeResult.type,
            entities = entities,
            confidence = confidence
        )
    }
}
