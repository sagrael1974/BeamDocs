package com.rafaelpaula.beamdocs.documents.domain.intelligence

/** The one scoring rule every correction-memory kind (folder, title, type) ranks its rules by. */
object CorrectionMemoryRuleScore {

    /** Minimum lead of a winning rule over the next different target. */
    const val MIN_SCORE_GAP = 15

    fun of(positiveCount: Int, negativeCount: Int): Int = (positiveCount * 25) - (negativeCount * 30)

    /** A rule is demoted once its rejections catch up with its confirmations. */
    fun isUsable(positiveCount: Int, negativeCount: Int): Boolean = positiveCount > negativeCount
}
