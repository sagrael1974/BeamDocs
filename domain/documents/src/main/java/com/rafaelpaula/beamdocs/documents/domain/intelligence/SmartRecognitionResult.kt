package com.rafaelpaula.beamdocs.documents.domain.intelligence

enum class SuggestionStrength {
    HIGH,
    MEDIUM,
    LOW
}

enum class RecognitionSuggestionStatus {
    SUGGESTION,
    NO_STRONG_SUGGESTION
}

data class SmartRecognitionResult(
    val status: RecognitionSuggestionStatus,
    val suggestedType: DocumentType?,
    val suggestedFolderCategoryKey: String?,
    val strength: SuggestionStrength,
    val score: Float,
    val topCandidate: SmartRecognitionCandidate,
    val secondCandidate: SmartRecognitionCandidate?,
    val evidence: List<SmartRecognitionEvidence>,
    val conflicts: List<SmartRecognitionConflict>
) {
    val hasUserFacingSuggestion: Boolean
        get() = status == RecognitionSuggestionStatus.SUGGESTION &&
            suggestedType != null &&
            strength != SuggestionStrength.LOW

    companion object {
        fun from(
            candidateSet: DocumentCandidateSet,
            confidence: ConfidenceBreakdown
        ): SmartRecognitionResult {
            val selected = candidateSet.selected
            val strength = strengthFor(confidence.overall)
            val userFacingType = selected.type.takeIf {
                it != DocumentType.OTHER && strength != SuggestionStrength.LOW
            }
            val status = if (userFacingType == null) {
                RecognitionSuggestionStatus.NO_STRONG_SUGGESTION
            } else {
                RecognitionSuggestionStatus.SUGGESTION
            }

            return SmartRecognitionResult(
                status = status,
                suggestedType = userFacingType,
                suggestedFolderCategoryKey = userFacingType?.categoryKey,
                strength = strength,
                score = selected.score,
                topCandidate = selected.toSmartRecognitionCandidate(),
                secondCandidate = candidateSet.candidates
                    .filterNot { it.isSelected }
                    .maxWithOrNull(
                        compareBy<DocumentCandidate> { it.score }
                            .thenBy { it.confidence }
                    )
                    ?.toSmartRecognitionCandidate(),
                evidence = selected.evidence.map { it.toSmartRecognitionEvidence() },
                conflicts = selected.penalties.map { it.toSmartRecognitionConflict() }
            )
        }

        private fun strengthFor(confidence: Float): SuggestionStrength = when {
            RecognitionThresholds.isDetected(confidence) -> SuggestionStrength.HIGH
            RecognitionThresholds.isVisible(confidence) -> SuggestionStrength.MEDIUM
            else -> SuggestionStrength.LOW
        }
    }
}

data class SmartRecognitionCandidate(
    val type: DocumentType,
    val score: Float,
    val confidence: Float
)

data class SmartRecognitionEvidence(
    val documentType: DocumentType?,
    val evidenceType: EvidenceType,
    val key: String,
    val weight: Float
)

data class SmartRecognitionConflict(
    val type: DocumentType,
    val reason: String,
    val weight: Float,
    val key: String
)

private fun DocumentCandidate.toSmartRecognitionCandidate(): SmartRecognitionCandidate =
    SmartRecognitionCandidate(
        type = type,
        score = score,
        confidence = confidence
    )

private fun EvidenceItem.toSmartRecognitionEvidence(): SmartRecognitionEvidence =
    SmartRecognitionEvidence(
        documentType = documentType,
        evidenceType = evidenceType,
        key = text,
        weight = weight
    )

private fun EvidencePenalty.toSmartRecognitionConflict(): SmartRecognitionConflict =
    SmartRecognitionConflict(
        type = type,
        reason = reason,
        weight = weight,
        key = text
    )
