package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import javax.inject.Inject
import timber.log.Timber

/**
 * Orchestrates the Document Intelligence pipeline.
 */
class DocumentAnalyzer @Inject constructor(
    private val textCleaner: TextCleaner,
    private val typeClassifier: DocumentTypeClassifier,
    private val entityExtractor: DocumentEntityExtractor,
    private val confidenceScorer: ConfidenceScorer,
    private val nameGenerator: DocumentNameGenerator
) {

    fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
        // 1. Clean and normalize text
        val text = textCleaner.clean(ocrText)
        
        // 2. Classify document type
        val typeResult = typeClassifier.classify(text)
        
        Timber.d(
            "Document Intelligence: type=%s score=%.2f second=%s/%.2f confidence=%.2f evidence=%s",
            typeResult.type,
            typeResult.score,
            typeResult.secondBestType?.name ?: "none",
            typeResult.secondBestScore,
            typeResult.confidence,
            typeResult.evidenceSummary()
        )
        
        // 3. Extract entities
        val entities = entityExtractor.extract(text, typeResult.type)
        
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
