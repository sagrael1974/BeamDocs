package com.rafaelpaula.beamdocs.documents.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Test

class CorrectionMemoryFolderRankingTest {

    @Test
    fun `clear V2 winner qualifies with its source rule`() {
        val outcome = rank(
            rules = listOf(rule(12, positive = 4), rule(13, positive = 2)),
            preferences = listOf(preference(13, count = 9))
        )

        assertEquals(MemoryFolderOutcome.Qualified(12, "rule-12"), outcome)
    }

    @Test
    fun `V2 conflict names no winner and does not fall back to V4`() {
        val outcome = rank(
            rules = listOf(rule(12, positive = 3), rule(13, positive = 3)),
            preferences = listOf(preference(14, count = 5))
        )

        assertEquals(MemoryFolderOutcome.Conflict, outcome)
    }

    @Test
    fun `demoted V2 rule is rejected even when its V4 counter is high`() {
        val outcome = rank(
            rules = listOf(rule(12, positive = 3, negative = 3)),
            preferences = listOf(preference(12, count = 3))
        )

        assertEquals(MemoryFolderOutcome.Rejected, outcome)
    }

    @Test
    fun `demoted rule does not hand the decision to another folder counter`() {
        val outcome = rank(
            rules = listOf(rule(12, positive = 2, negative = 2)),
            preferences = listOf(preference(12, count = 2), preference(13, count = 4))
        )

        assertEquals(MemoryFolderOutcome.Rejected, outcome)
    }

    @Test
    fun `V4 answers only when no V2 rule exists`() {
        val outcome = rank(
            rules = emptyList(),
            preferences = listOf(preference(12, count = 2), preference(13, count = 3))
        )

        assertEquals(MemoryFolderOutcome.Qualified(13, sourceRuleId = null), outcome)
    }

    @Test
    fun `V4 needs two corrections`() {
        val outcome = rank(rules = emptyList(), preferences = listOf(preference(12, count = 1)))

        assertEquals(MemoryFolderOutcome.NoRules, outcome)
    }

    @Test
    fun `immature V2 leader is confirmed only by its own V4 counter`() {
        assertEquals(
            MemoryFolderOutcome.Qualified(12, sourceRuleId = null),
            rank(
                rules = listOf(rule(12, positive = 2), rule(13, positive = 1)),
                preferences = listOf(preference(12, count = 2), preference(13, count = 1))
            )
        )
        assertEquals(
            MemoryFolderOutcome.Rejected,
            rank(
                rules = listOf(rule(12, positive = 2)),
                preferences = listOf(preference(12, count = 1), preference(13, count = 5))
            )
        )
    }

    @Test
    fun `deleted folder is dropped before ranking so a live winner keeps its lead`() {
        val outcome = rank(
            rules = listOf(rule(99, positive = 4), rule(12, positive = 3)),
            preferences = listOf(preference(99, count = 4)),
            existing = setOf(12)
        )

        assertEquals(MemoryFolderOutcome.Qualified(12, "rule-12"), outcome)
    }

    @Test
    fun `stale rules of a deleted folder cannot revive it through V4`() {
        val outcome = rank(
            rules = listOf(rule(99, positive = 5)),
            preferences = listOf(preference(99, count = 5)),
            existing = setOf(12)
        )

        assertEquals(MemoryFolderOutcome.NoRules, outcome)
    }

    @Test
    fun `deleted V4 leader leaves the live counter`() {
        val outcome = rank(
            rules = emptyList(),
            preferences = listOf(preference(99, count = 6), preference(12, count = 2)),
            existing = setOf(12)
        )

        assertEquals(MemoryFolderOutcome.Qualified(12, sourceRuleId = null), outcome)
    }

    @Test
    fun `outcome does not depend on rule or counter order`() {
        val rules = listOf(rule(12, positive = 3), rule(13, positive = 3), rule(14, positive = 1))
        val preferences = listOf(preference(12, count = 2), preference(13, count = 2))
        val expected = rank(rules, preferences, existing = setOf(12, 13, 14))

        assertEquals(expected, rank(rules.reversed(), preferences.reversed(), existing = setOf(12, 13, 14)))
        assertEquals(
            MemoryFolderOutcome.Qualified(12, sourceRuleId = null),
            rank(emptyList(), listOf(preference(13, 2, lastUsedAt = 1), preference(12, 2, lastUsedAt = 1)))
        )
    }

    private fun rank(
        rules: List<MemoryFolderRule>,
        preferences: List<MemoryFolderPreference>,
        existing: Set<Long> = setOf(12, 13, 14)
    ): MemoryFolderOutcome = CorrectionMemoryFolderRanking.rank(rules, preferences, existing)

    private fun rule(folderId: Long, positive: Int, negative: Int = 0, lastUsedAt: Long = 100L) =
        MemoryFolderRule("rule-$folderId", folderId, positive, negative, lastUsedAt)

    private fun preference(folderId: Long, count: Int, lastUsedAt: Long = 100L) =
        MemoryFolderPreference(folderId, count, lastUsedAt)
}
