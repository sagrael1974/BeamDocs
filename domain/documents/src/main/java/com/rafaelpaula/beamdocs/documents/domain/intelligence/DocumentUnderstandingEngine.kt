package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import javax.inject.Inject

/**
 * Fusion layer for document understanding decisions.
 *
 * V1 intentionally keeps the deterministic candidate selected by the rules.
 * Future TFLite/LiteRT work should enter here as a shadow signal first, then be
 * compared by the benchmark before any production behavior changes.
 */
class DocumentUnderstandingEngine @Inject constructor(
    private val confidenceScorer: ConfidenceScorer,
    private val nameGenerator: DocumentNameGenerator
) {

    fun understand(
        candidateSet: DocumentCandidateSet,
        createdAtMillis: Long,
        modelSignal: ModelUnderstandingSignal? = null,
        correctionMemoryBoost: CorrectionMemoryTypeBoost? = null,
        namingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE
    ): DocumentUnderstandingResult {
        val selected = candidateSet.selected
        val typeResult = candidateSet.classification
        val entities = selected.entities
        val confidence = confidenceScorer.score(typeResult, entities, candidateSet)
        val nameDecision = nameGenerator.decide(
            type = selected.type,
            entities = entities,
            confidence = confidence,
            createdAtMillis = createdAtMillis,
            mode = namingMode
        )

        val recognition = SmartRecognitionResult.from(candidateSet, confidence, correctionMemoryBoost)

        return DocumentUnderstandingResult(
            analysis = DocumentAnalysisResult(
                suggestedName = nameDecision.suggestedName,
                nameDecision = nameDecision,
                documentType = selected.type,
                entities = entities,
                confidence = confidence,
                recognitionStatus = recognition.status,
                recognitionSuggestedType = recognition.suggestedType,
                recognitionStrength = recognition.strength
            ),
            recognition = recognition,
            selectedCandidate = selected,
            candidates = candidateSet.candidates,
            detectedEntities = candidateSet.detectedEntities,
            structuralSegments = candidateSet.structuralSegments,
            modelSignal = modelSignal
        )
    }
}
