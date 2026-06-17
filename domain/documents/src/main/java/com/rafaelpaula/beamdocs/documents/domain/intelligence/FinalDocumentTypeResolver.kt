package com.rafaelpaula.beamdocs.documents.domain.intelligence

class FinalDocumentTypeResolver {

    fun resolve(
        candidateSet: DocumentCandidateSet,
        confidence: ConfidenceBreakdown,
        correctionMemoryBoost: CorrectionMemoryTypeBoost? = null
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
        val hasEvidencePack = DocumentTypeEvidencePolicy.hasMinimumEvidencePack(selected)
        val hasStrongConflict = selected.penalties.any {
            kotlin.math.abs(it.weight) >= SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT
        }
        val baseStrength = when {
            selected.type == DocumentType.OTHER -> SuggestionStrength.LOW
            !hasEvidencePack || hasStrongConflict -> SuggestionStrength.LOW
            score >= SmartRecognitionThresholds.HIGH_SCORE &&
                margin >= SmartRecognitionThresholds.HIGH_MARGIN -> SuggestionStrength.HIGH
            score >= SmartRecognitionThresholds.MEDIUM_SCORE -> SuggestionStrength.MEDIUM
            else -> SuggestionStrength.LOW
        }
        val boostCanApply = baseStrength == SuggestionStrength.MEDIUM &&
            hasEvidencePack &&
            !hasStrongConflict &&
            correctionMemoryBoost?.canBoost(selected.type) == true
        val boostedScore = if (boostCanApply) {
            score + requireNotNull(correctionMemoryBoost).scoreBoost
        } else {
            score
        }
        val boostedMargin = if (boostCanApply) {
            margin + requireNotNull(correctionMemoryBoost).marginBoost
        } else {
            margin
        }
        val finalStrength = if (
            boostCanApply &&
            boostedScore >= SmartRecognitionThresholds.HIGH_SCORE &&
            boostedMargin >= SmartRecognitionThresholds.HIGH_MARGIN
        ) {
            SuggestionStrength.HIGH
        } else {
            baseStrength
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
            hasStrongConflict = hasStrongConflict,
            correctionMemoryBoostApplied = finalStrength == SuggestionStrength.HIGH &&
                baseStrength == SuggestionStrength.MEDIUM,
            correctionMemoryRuleId = correctionMemoryBoost
                ?.sourceRuleId
                ?.takeIf { finalStrength == SuggestionStrength.HIGH && baseStrength == SuggestionStrength.MEDIUM },
            signalFingerprint = correctionMemoryBoost
                ?.signalFingerprint
                ?.value
                ?.takeIf { finalStrength == SuggestionStrength.HIGH && baseStrength == SuggestionStrength.MEDIUM }
        )
    }
    private companion object {
        private const val SCORE_SCALE = 100f
    }
}

data class FinalDocumentTypeResolution(
    val suggestedType: DocumentType?,
    val strength: SuggestionStrength,
    val score: Float,
    val margin: Float,
    val hasEvidencePack: Boolean,
    val hasStrongConflict: Boolean,
    val correctionMemoryBoostApplied: Boolean = false,
    val correctionMemoryRuleId: String? = null,
    val signalFingerprint: String? = null
)
