package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnedTitleProposalPolicyTest {

    @Test
    fun `thresholds stay pinned`() {
        assertEquals(3, LearnedTitleProposalPolicy.MIN_SUPPORT)
        assertEquals(75, LearnedTitleProposalPolicy.MIN_SCORE)
        assertEquals(20, LearnedTitleProposalPolicy.MIN_SCORE_GAP)
        assertEquals(5, LearnedTitleProposalPolicy.MIN_AUTOFILL_SUPPORT)
        assertEquals(90, LearnedTitleProposalPolicy.MIN_AUTOFILL_SCORE)
        assertEquals(25, LearnedTitleProposalPolicy.MIN_AUTOFILL_SCORE_GAP)
    }

    @Test
    fun `proposal is offered at the exact support score and gap boundary`() {
        val proposal = resolve(positiveCount = 3, score = 75, scoreGap = 20)

        assertNotNull(proposal)
        assertEquals(LEARNED_TITLE, proposal!!.name)
        assertFalse(proposal.canAutoPrefill)
    }

    @Test
    fun `proposal is suppressed one step below each show threshold`() {
        assertNull(resolve(positiveCount = 2, score = 75, scoreGap = 20))
        assertNull(resolve(positiveCount = 3, score = 74, scoreGap = 20))
        assertNull(resolve(positiveCount = 3, score = 75, scoreGap = 19))
    }

    @Test
    fun `a single negative correction suppresses the proposal`() {
        assertNull(resolve(positiveCount = 9, score = 99, scoreGap = 99, negativeCount = 1))
    }

    @Test
    fun `learned title equal to the current name is not proposed`() {
        assertNull(
            resolve(
                positiveCount = 9,
                score = 99,
                scoreGap = 99,
                currentName = LEARNED_TITLE.lowercase()
            )
        )
    }

    @Test
    fun `blank target key yields no proposal`() {
        assertNull(
            resolve(
                normalizedTitleKey = "",
                positiveCount = 9,
                score = 99,
                scoreGap = 99
            )
        )
    }

    @Test
    fun `autofill unlocks at the exact autofill boundary`() {
        val proposal = resolve(positiveCount = 5, score = 90, scoreGap = 25)

        assertNotNull(proposal)
        assertTrue(proposal!!.canAutoPrefill)
    }

    @Test
    fun `autofill stays off one step below each autofill threshold`() {
        assertFalse(resolve(positiveCount = 4, score = 90, scoreGap = 25)!!.canAutoPrefill)
        assertFalse(resolve(positiveCount = 5, score = 89, scoreGap = 25)!!.canAutoPrefill)
        assertFalse(resolve(positiveCount = 5, score = 90, scoreGap = 24)!!.canAutoPrefill)
    }

    private fun resolve(
        normalizedTitleKey: String = TARGET_KEY,
        positiveCount: Int,
        negativeCount: Int = 0,
        score: Int,
        scoreGap: Int,
        currentName: String = "Skan 2026-01-01"
    ): LearnedTitleProposal? = LearnedTitleProposalPolicy.resolve(
        normalizedTitleKey = normalizedTitleKey,
        positiveCount = positiveCount,
        negativeCount = negativeCount,
        score = score,
        scoreGap = scoreGap,
        currentName = currentName
    )

    private companion object {
        const val TARGET_KEY = "faktura orange"
        val LEARNED_TITLE = CorrectionMemoryTitlePatternPolicy
            .userVisibleTitleForTargetKey(TARGET_KEY)
    }
}
