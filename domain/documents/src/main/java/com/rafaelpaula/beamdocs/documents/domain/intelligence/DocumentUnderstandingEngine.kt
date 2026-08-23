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
        namingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null
    ): DocumentUnderstandingResult {
        val context = buildUnderstandingContext(
            candidateSet = candidateSet,
            createdAtMillis = createdAtMillis,
            namingMode = namingMode,
            nameLanguage = nameLanguage
        )
        return context.toResult(
            candidateSet = candidateSet,
            modelSignal = modelSignal,
            correctionMemoryBoost = correctionMemoryBoost
        )
    }

    suspend fun understandWithCorrectionMemory(
        candidateSet: DocumentCandidateSet,
        createdAtMillis: Long,
        modelSignal: ModelUnderstandingSignal? = null,
        namingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        nameLanguage: String? = null,
        correctionMemoryBoostProvider: suspend (
            candidateSet: DocumentCandidateSet,
            confidence: ConfidenceBreakdown,
            signalFingerprint: CorrectionMemorySignalFingerprint?
        ) -> CorrectionMemoryTypeBoost?
    ): DocumentUnderstandingResult {
        val context = buildUnderstandingContext(
            candidateSet = candidateSet,
            createdAtMillis = createdAtMillis,
            namingMode = namingMode,
            nameLanguage = nameLanguage
        )
        val correctionMemoryBoost = correctionMemoryBoostProvider(
            candidateSet,
            context.confidence,
            context.analysisSignalFingerprint
        )
        return context.toResult(
            candidateSet = candidateSet,
            modelSignal = modelSignal,
            correctionMemoryBoost = correctionMemoryBoost
        )
    }

    private fun buildUnderstandingContext(
        candidateSet: DocumentCandidateSet,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode,
        nameLanguage: String?
    ): UnderstandingContext {
        val selected = candidateSet.selected
        val typeResult = candidateSet.classification
        val entities = selected.entities
        val confidence = confidenceScorer.score(typeResult, entities, candidateSet)
        val nameDecision = nameGenerator.decide(
            type = selected.type,
            entities = entities,
            confidence = confidence,
            createdAtMillis = createdAtMillis,
            mode = namingMode,
            nameLanguage = nameLanguage
        )
        val analysisSignalFingerprint = CorrectionMemorySignalFingerprintPolicy
            .from(candidateSet)
        return UnderstandingContext(
            selected = selected,
            entities = entities,
            confidence = confidence,
            nameDecision = nameDecision,
            analysisSignalFingerprint = analysisSignalFingerprint
        )
    }

    private fun UnderstandingContext.toResult(
        candidateSet: DocumentCandidateSet,
        modelSignal: ModelUnderstandingSignal?,
        correctionMemoryBoost: CorrectionMemoryTypeBoost?
    ): DocumentUnderstandingResult {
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
                recognitionStrength = recognition.strength,
                analysisSignalFingerprint = analysisSignalFingerprint?.value
            ),
            recognition = recognition,
            selectedCandidate = selected,
            candidates = candidateSet.candidates,
            detectedEntities = candidateSet.detectedEntities,
            structuralSegments = candidateSet.structuralSegments,
            modelSignal = modelSignal
        )
    }

    private data class UnderstandingContext(
        val selected: DocumentCandidate,
        val entities: DocumentEntities,
        val confidence: ConfidenceBreakdown,
        val nameDecision: com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision,
        val analysisSignalFingerprint: CorrectionMemorySignalFingerprint?
    )
}
