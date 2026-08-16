package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Learned-title proposal for a document, derived from correction memory.
 *
 * [canAutoPrefill] is the stronger tier: the proposal may pre-fill the rename
 * field instead of only being offered as a suggestion.
 */
data class LearnedTitleProposal(
    val name: String,
    val canAutoPrefill: Boolean
)

/**
 * Smart Organization recognition thresholds for learned title proposals.
 *
 * Kept next to [RecognitionThresholds] and [SmartRecognitionThresholds] so all
 * tuned recognition constants live in one layer. The input values come from a
 * correction-memory title signal; this policy owns only the decision.
 */
object LearnedTitleProposalPolicy {
    const val MIN_SUPPORT = 3
    const val MIN_SCORE = 75
    const val MIN_SCORE_GAP = 20
    const val MIN_AUTOFILL_SUPPORT = 5
    const val MIN_AUTOFILL_SCORE = 90
    const val MIN_AUTOFILL_SCORE_GAP = 25

    /**
     * Resolves the learned title proposal for [normalizedTitleKey], or `null`
     * when the signal is too weak, contradicted, or already equal to
     * [currentName].
     */
    fun resolve(
        normalizedTitleKey: String,
        positiveCount: Int,
        negativeCount: Int,
        score: Int,
        scoreGap: Int,
        currentName: String
    ): LearnedTitleProposal? {
        val learnedName = CorrectionMemoryTitlePatternPolicy
            .userVisibleTitleForTargetKey(normalizedTitleKey)
            .takeIf { it.isNotBlank() }
            ?: return null

        val canShowProposal = positiveCount >= MIN_SUPPORT &&
            score >= MIN_SCORE &&
            scoreGap >= MIN_SCORE_GAP &&
            negativeCount == 0 &&
            !learnedName.equals(currentName, ignoreCase = true)
        if (!canShowProposal) return null

        return LearnedTitleProposal(
            name = learnedName,
            canAutoPrefill = positiveCount >= MIN_AUTOFILL_SUPPORT &&
                score >= MIN_AUTOFILL_SCORE &&
                scoreGap >= MIN_AUTOFILL_SCORE_GAP
        )
    }
}
