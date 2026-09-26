package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartNamingShadowStatsRecorderTest {

    @Test
    fun `records only aggregate event counts`() {
        val recorder = SmartNamingShadowStatsRecorder()

        recorder.recordEvent(SmartNamingShadowEvent.SHOWN)
        recorder.recordEvent(SmartNamingShadowEvent.APPLIED)
        recorder.recordEvent(SmartNamingShadowEvent.APPLIED)

        val snapshot = recorder.snapshot()

        assertEquals(1, snapshot.eventCounts[SmartNamingShadowEvent.SHOWN])
        assertEquals(2, snapshot.eventCounts[SmartNamingShadowEvent.APPLIED])
        assertEquals(0, snapshot.eventCounts[SmartNamingShadowEvent.EDITED])
        assertEquals(0, snapshot.eventCounts[SmartNamingShadowEvent.IGNORED])
        assertFalse(snapshot.toString().contains("suggestedName"))
    }

    @Test
    fun `counts safe coverage and suppression without raw values`() {
        val recorder = SmartNamingShadowStatsRecorder()
        val suppressedPerson = field(
            value = "Anna Kowalska",
            fieldKey = PrivacySafetyEvaluator.FIELD_ISSUER,
            band = PrivacySafetyBand.MEDIUM,
            categories = setOf(ForbiddenNameCategory.PERSON_NAME)
        )
        val suppressedAmount = field(
            value = "999.00 EUR",
            fieldKey = PrivacySafetyEvaluator.FIELD_AMOUNT,
            band = PrivacySafetyBand.LOW,
            categories = setOf(ForbiddenNameCategory.AMOUNT)
        )
        val decision = DocumentNameDecision(
            mode = DocumentNamingMode.PRIVATE,
            suggestedName = "Medical 2026-05-14",
            privacySafety = PrivacySafetyScore(1f, PrivacySafetyBand.HIGH),
            semanticConfidence = SemanticConfidenceScore(0.9f, SemanticConfidenceBand.HIGH),
            suppression = SuppressionPolicyResult(
                suppressedForPrivacy = listOf(suppressedPerson),
                suppressedForPolicy = listOf(suppressedAmount),
                finalPrivacyBand = PrivacySafetyBand.HIGH
            ),
            basis = SuggestedNameBasis.GENERIC_TYPE
        )

        recorder.recordDecision(decision)

        val snapshot = recorder.snapshot()
        assertEquals(1, snapshot.decisionCount)
        assertEquals(1f, snapshot.leakageMetrics.safeSuggestionCoverage)
        assertEquals(0f, snapshot.leakageMetrics.privacyLeakageRate)
        assertEquals(1f, snapshot.leakageMetrics.suppressionRate)
        assertFalse(snapshot.toString().contains("Anna Kowalska"))
        assertFalse(snapshot.toString().contains("999.00"))
    }

    @Test
    fun `counts forbidden value leakage when suppressed value renders`() {
        val recorder = SmartNamingShadowStatsRecorder()
        val amount = field(
            value = "999.00 EUR",
            fieldKey = PrivacySafetyEvaluator.FIELD_AMOUNT,
            band = PrivacySafetyBand.LOW,
            categories = setOf(ForbiddenNameCategory.AMOUNT)
        )

        recorder.recordDecision(
            DocumentNameDecision(
                mode = DocumentNamingMode.PRIVATE,
                suggestedName = "Shop Receipt 999.00 EUR",
                privacySafety = PrivacySafetyScore(0f, PrivacySafetyBand.LOW),
                semanticConfidence = SemanticConfidenceScore(0.9f, SemanticConfidenceBand.HIGH),
                suppression = SuppressionPolicyResult(
                    suppressedForPolicy = listOf(amount),
                    finalPrivacyBand = PrivacySafetyBand.LOW
                ),
                basis = SuggestedNameBasis.GENERIC_TYPE
            )
        )

        val metrics = recorder.snapshot().leakageMetrics
        assertEquals(1f, metrics.privacyLeakageRate)
        assertEquals(1, metrics.forbiddenAmountInNameCount)
        assertTrue(metrics.safeSuggestionCoverage == 0f)
    }

    @Test
    fun `restores aggregate counters without reintroducing raw candidate values`() {
        val original = SmartNamingShadowStatsRecorder()
        original.recordEvent(SmartNamingShadowEvent.SHOWN)
        original.recordDecision(
            DocumentNameDecision(
                mode = DocumentNamingMode.PRIVATE,
                suggestedName = "Receipt 2026-05-14",
                privacySafety = PrivacySafetyScore(1f, PrivacySafetyBand.HIGH),
                semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
                suppression = SuppressionPolicyResult(finalPrivacyBand = PrivacySafetyBand.HIGH),
                basis = SuggestedNameBasis.GENERIC_TYPE
            )
        )

        val restored = SmartNamingShadowStatsRecorder()
        restored.restore(original.snapshot())

        assertEquals(original.snapshot(), restored.snapshot())
        assertFalse(restored.snapshot().toString().contains("Receipt 2026-05-14"))
    }

    @Test
    fun `merging persisted baseline preserves events captured before initialization completes`() {
        val recorder = SmartNamingShadowStatsRecorder()
        recorder.recordEvent(SmartNamingShadowEvent.APPLIED)

        val persisted = SmartNamingShadowStatsRecorder().apply {
            recordEvent(SmartNamingShadowEvent.SHOWN)
            recordEvent(SmartNamingShadowEvent.SHOWN)
        }.snapshot()

        val merged = recorder.mergePersistedBaseline(persisted)

        assertEquals(1, merged.eventCounts[SmartNamingShadowEvent.APPLIED])
        assertEquals(2, merged.eventCounts[SmartNamingShadowEvent.SHOWN])
    }

    private fun field(
        value: String,
        fieldKey: String,
        band: PrivacySafetyBand,
        categories: Set<ForbiddenNameCategory>
    ): FieldCandidate<String> =
        FieldCandidate(
            value = value,
            fieldKey = fieldKey,
            privacySafety = PrivacySafetyScore(
                value = if (band == PrivacySafetyBand.HIGH) 1f else 0f,
                band = band,
                reasonCodes = categories.mapTo(mutableSetOf()) { it.name }
            ),
            semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
            forbiddenCategories = categories
        )
}
