package com.rafaelpaula.beamdocs.documents.domain.intelligence

class FinalDocumentTypeResolver {

    fun resolve(
        candidateSet: DocumentCandidateSet,
        confidence: ConfidenceBreakdown
    ): FinalDocumentTypeResolution {
        val selected = candidateSet.selected
        val second = candidateSet.candidates
            .filterNot { it.isSelected }
            .maxWithOrNull(
                compareBy<DocumentCandidate> { it.score }
                    .thenBy { it.confidence }
            )
        val score = (confidence.overall * SCORE_SCALE).coerceIn(0f, SCORE_SCALE)
        val margin = ((selected.confidence - (second?.confidence ?: 0f)) * SCORE_SCALE)
            .coerceAtLeast(0f)
        val hasEvidencePack = selected.hasBaseEvidencePack()
        val hasStrongConflict = selected.penalties.any {
            kotlin.math.abs(it.weight) >= SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT
        }
        val finalStrength = when {
            selected.type == DocumentType.OTHER -> SuggestionStrength.LOW
            !hasEvidencePack || hasStrongConflict -> SuggestionStrength.LOW
            score >= SmartRecognitionThresholds.HIGH_SCORE &&
                margin >= SmartRecognitionThresholds.HIGH_MARGIN -> SuggestionStrength.HIGH
            score >= SmartRecognitionThresholds.MEDIUM_SCORE -> SuggestionStrength.MEDIUM
            else -> SuggestionStrength.LOW
        }
        val suggestedType = selected.type.takeIf {
            it != DocumentType.OTHER &&
                finalStrength != SuggestionStrength.LOW &&
                !hasStrongConflict &&
                hasEvidencePack
        }

        return FinalDocumentTypeResolution(
            suggestedType = suggestedType,
            strength = finalStrength,
            score = score,
            margin = margin,
            hasEvidencePack = hasEvidencePack,
            hasStrongConflict = hasStrongConflict
        )
    }

    private fun DocumentCandidate.hasBaseEvidencePack(): Boolean =
        evidence.any { item ->
            item.documentType == type &&
                item.weight > 0f &&
                item.evidenceType in BASE_EVIDENCE_TYPES
        }

    private companion object {
        private const val SCORE_SCALE = 100f

        private val BASE_EVIDENCE_TYPES = setOf(
            EvidenceType.KEYWORD,
            EvidenceType.PHRASE,
            EvidenceType.REGEX,
            EvidenceType.ISSUER_MATCH,
            EvidenceType.STRUCTURE
        )
    }
}

data class FinalDocumentTypeResolution(
    val suggestedType: DocumentType?,
    val strength: SuggestionStrength,
    val score: Float,
    val margin: Float,
    val hasEvidencePack: Boolean,
    val hasStrongConflict: Boolean
)
