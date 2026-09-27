package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemoryRuleScore

/** One learned folder rule of a type + issuer bucket (V2), keyed by its stable source rule ID. */
data class MemoryFolderRule(
    val ruleId: String,
    val folderId: Long,
    val positiveCount: Int,
    val negativeCount: Int,
    val lastUsedAt: Long
)

/** One legacy folder counter of a type + issuer bucket (V4). It is never demoted. */
data class MemoryFolderPreference(
    val folderId: Long,
    val count: Int,
    val lastUsedAt: Long
)

/** What correction memory knows about the folder of one type + issuer bucket. */
sealed interface MemoryFolderOutcome {
    /** No V2 rule points at an existing folder, and no V4 counter qualifies. */
    data object NoRules : MemoryFolderOutcome

    /** One folder won; [sourceRuleId] is null when only the legacy V4 counter carries it. */
    data class Qualified(val folderId: Long, val sourceRuleId: String?) : MemoryFolderOutcome

    /** Two or more folders are too close to call; memory names no winner. */
    data object Conflict : MemoryFolderOutcome

    /** Rules exist but were demoted or are too weak, and no V4 counter backs the leader. */
    data object Rejected : MemoryFolderOutcome
}

/**
 * Ranks correction memory for one folder decision. Folders that no longer exist are dropped before
 * ranking, so their stale rules can neither win nor narrow the gap of a live folder. The legacy V4
 * counter answers only when no V2 rule exists; a V2 conflict or demotion is never masked by it. A
 * clear but still immature V2 leader may be confirmed by its own V4 counter, which keeps today's
 * two-correction learning threshold.
 */
object CorrectionMemoryFolderRanking {

    const val MIN_V2_FOLDER_SCORE = 70
    const val MIN_V4_SUGGESTION_COUNT = 2

    fun rank(
        rules: List<MemoryFolderRule>,
        preferences: List<MemoryFolderPreference>,
        existingFolderIds: Set<Long>
    ): MemoryFolderOutcome {
        val liveRules = rules.filter { it.folderId in existingFolderIds }
        val livePreferences = preferences.filter { it.folderId in existingFolderIds }
        if (liveRules.isEmpty()) {
            return bestPreference(livePreferences)
                ?.let { MemoryFolderOutcome.Qualified(it.folderId, sourceRuleId = null) }
                ?: MemoryFolderOutcome.NoRules
        }

        val ranked = liveRules.filter { CorrectionMemoryRuleScore.isUsable(it.positiveCount, it.negativeCount) }
            .sortedWith(
                compareByDescending<MemoryFolderRule> { it.score() }
                    .thenByDescending { it.lastUsedAt }
                    .thenBy { it.folderId }
            )
        val best = ranked.firstOrNull() ?: return MemoryFolderOutcome.Rejected
        val secondScore = ranked.getOrNull(1)?.score() ?: 0
        if (best.score() - secondScore < CorrectionMemoryRuleScore.MIN_SCORE_GAP) return MemoryFolderOutcome.Conflict
        if (best.score() >= MIN_V2_FOLDER_SCORE) {
            return MemoryFolderOutcome.Qualified(best.folderId, best.ruleId)
        }
        return bestPreference(livePreferences.filter { it.folderId == best.folderId })
            ?.let { MemoryFolderOutcome.Qualified(it.folderId, sourceRuleId = null) }
            ?: MemoryFolderOutcome.Rejected
    }

    private fun bestPreference(preferences: List<MemoryFolderPreference>): MemoryFolderPreference? =
        preferences.filter { it.count >= MIN_V4_SUGGESTION_COUNT }
            .sortedWith(
                compareByDescending<MemoryFolderPreference> { it.count }
                    .thenByDescending { it.lastUsedAt }
                    .thenBy { it.folderId }
            )
            .firstOrNull()

    private fun MemoryFolderRule.score(): Int = CorrectionMemoryRuleScore.of(positiveCount, negativeCount)
}
