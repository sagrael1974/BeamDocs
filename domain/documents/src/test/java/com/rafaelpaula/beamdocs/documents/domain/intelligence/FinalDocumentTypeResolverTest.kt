package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalDocumentTypeResolverTest {

    private val resolver = FinalDocumentTypeResolver()

    @Test
    fun `margin blocks false high confidence suggestion`() {
        val result = resolver.resolve(
            candidateSet = candidateSet(
                selectedScore = 9f,
                selectedConfidence = 0.9f,
                secondScore = 8.5f,
                secondConfidence = 0.8f
            ),
            confidence = confidence(overall = 0.82f)
        )

        assertEquals(SuggestionStrength.MEDIUM, result.strength)
        assertEquals(DocumentType.INVOICE, result.suggestedType)
        assertTrue(result.score >= SmartRecognitionThresholds.HIGH_SCORE)
        assertTrue(result.margin < SmartRecognitionThresholds.HIGH_MARGIN)
    }

    @Test
    fun `score without evidence pack creates no user facing suggestion`() {
        val result = resolver.resolve(
            candidateSet = candidateSet(
                selectedScore = 9f,
                selectedConfidence = 0.9f,
                secondScore = 2f,
                secondConfidence = 0.2f,
                selectedEvidenceType = EvidenceType.ENTITY
            ),
            confidence = confidence(overall = 0.9f)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertNull(result.suggestedType)
        assertFalse(result.hasEvidencePack)
    }

    @Test
    fun `strong conflict blocks suggestion`() {
        val result = resolver.resolve(
            candidateSet = candidateSet(
                selectedScore = 9f,
                selectedConfidence = 0.9f,
                secondScore = 2f,
                secondConfidence = 0.2f,
                penalties = listOf(
                    EvidencePenalty(
                        type = DocumentType.INVOICE,
                        reason = "Test conflict",
                        weight = -SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT,
                        text = "test_conflict"
                    )
                )
            ),
            confidence = confidence(overall = 0.9f)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertNull(result.suggestedType)
        assertTrue(result.hasStrongConflict)
    }

    @Test
    fun `strong score margin and evidence pack produce high suggestion`() {
        val result = resolver.resolve(
            candidateSet = candidateSet(
                selectedScore = 9f,
                selectedConfidence = 0.9f,
                secondScore = 2f,
                secondConfidence = 0.2f
            ),
            confidence = confidence(overall = 0.9f)
        )

        assertEquals(SuggestionStrength.HIGH, result.strength)
        assertEquals(DocumentType.INVOICE, result.suggestedType)
        assertTrue(result.hasEvidencePack)
        assertFalse(result.hasStrongConflict)
    }

    @Test
    fun `correction memory boost can promote medium to high only after base eligibility passes`() {
        val set = candidateSet(
            selectedScore = 6f,
            selectedConfidence = 0.6f,
            secondScore = 5f,
            secondConfidence = 0.52f
        )
        val fingerprint = CorrectionMemorySignalFingerprintPolicy.from(set)!!

        val result = resolver.resolve(
            candidateSet = set,
            confidence = confidence(overall = 0.62f),
            correctionMemoryBoost = CorrectionMemoryTypeBoost(
                targetType = DocumentType.INVOICE,
                signalFingerprint = fingerprint,
                positiveCount = 3,
                negativeCount = 0,
                score = 75,
                scoreGap = 75,
                sourceRuleId = "rule-1"
            )
        )

        assertEquals(SuggestionStrength.HIGH, result.strength)
        assertEquals(DocumentType.INVOICE, result.suggestedType)
        assertTrue(result.correctionMemoryBoostApplied)
        assertEquals("rule-1", result.correctionMemoryRuleId)
    }

    @Test
    fun `correction memory boost does not create high from low base signal`() {
        val set = candidateSet(
            selectedScore = 3f,
            selectedConfidence = 0.3f,
            secondScore = 1f,
            secondConfidence = 0.1f
        )

        val result = resolver.resolve(
            candidateSet = set,
            confidence = confidence(overall = 0.35f),
            correctionMemoryBoost = strongBoost(set)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertNull(result.suggestedType)
        assertFalse(result.correctionMemoryBoostApplied)
    }

    @Test
    fun `correction memory boost cannot replace missing evidence pack`() {
        val set = candidateSet(
            selectedScore = 9f,
            selectedConfidence = 0.9f,
            secondScore = 1f,
            secondConfidence = 0.1f,
            selectedEvidenceType = EvidenceType.ENTITY
        )

        val result = resolver.resolve(
            candidateSet = set,
            confidence = confidence(overall = 0.9f),
            correctionMemoryBoost = strongBoost(set)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertNull(result.suggestedType)
        assertFalse(result.hasEvidencePack)
        assertFalse(result.correctionMemoryBoostApplied)
    }

    @Test
    fun `strong conflict always beats correction memory boost`() {
        val set = candidateSet(
            selectedScore = 7f,
            selectedConfidence = 0.7f,
            secondScore = 2f,
            secondConfidence = 0.2f,
            penalties = listOf(
                EvidencePenalty(
                    type = DocumentType.INVOICE,
                    reason = "Test conflict",
                    weight = -SmartRecognitionThresholds.STRONG_CONFLICT_WEIGHT,
                    text = "test_conflict"
                )
            )
        )

        val result = resolver.resolve(
            candidateSet = set,
            confidence = confidence(overall = 0.7f),
            correctionMemoryBoost = strongBoost(set)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertNull(result.suggestedType)
        assertTrue(result.hasStrongConflict)
        assertFalse(result.correctionMemoryBoostApplied)
    }

    @Test
    fun `signal fingerprint uses safe buckets instead of raw OCR or vendor values`() {
        val set = candidateSet(
            selectedScore = 7f,
            selectedConfidence = 0.7f,
            secondScore = 2f,
            secondConfidence = 0.2f,
            selectedEvidenceText = "ACME Vendor 123"
        )

        val fingerprint = CorrectionMemorySignalFingerprintPolicy.from(set)!!.value

        assertTrue(fingerprint.contains("TYPE=INVOICE"))
        assertTrue(fingerprint.contains("EVIDENCE="))
        assertFalse(fingerprint.contains("ACME"))
        assertFalse(fingerprint.contains("Vendor"))
        assertFalse(fingerprint.contains("123"))
    }

    private fun candidateSet(
        selectedScore: Float,
        selectedConfidence: Float,
        secondScore: Float,
        secondConfidence: Float,
        selectedEvidenceType: EvidenceType = EvidenceType.KEYWORD,
        selectedEvidenceText: String = "faktura vat",
        penalties: List<EvidencePenalty> = emptyList()
    ): DocumentCandidateSet {
        val selectedEvidence = if (selectedEvidenceType == EvidenceType.KEYWORD) {
            listOf(
                EvidenceItem(
                    documentType = DocumentType.INVOICE,
                    evidenceType = EvidenceType.PHRASE,
                    text = selectedEvidenceText,
                    weight = selectedScore - 1f,
                    reason = "Test invoice anchor"
                ),
                EvidenceItem(
                    documentType = DocumentType.INVOICE,
                    evidenceType = EvidenceType.KEYWORD,
                    text = "nip",
                    weight = 1f,
                    reason = "Test tax identifier"
                )
            )
        } else {
            listOf(
                EvidenceItem(
                    documentType = DocumentType.INVOICE,
                    evidenceType = selectedEvidenceType,
                    text = selectedEvidenceText,
                    weight = selectedScore,
                    reason = "Test signal"
                )
            )
        }
        val selected = DocumentCandidate(
            type = DocumentType.INVOICE,
            score = selectedScore,
            confidence = selectedConfidence,
            entities = DocumentEntities(),
            evidence = selectedEvidence,
            penalties = penalties,
            isSelected = true
        )
        val alternate = DocumentCandidate(
            type = DocumentType.RECEIPT,
            score = secondScore,
            confidence = secondConfidence,
            entities = DocumentEntities(),
            evidence = emptyList(),
            isSelected = false
        )

        return DocumentCandidateSet(
            selected = selected,
            candidates = listOf(selected, alternate),
            classification = DocumentTypeClassifier.ClassificationResult(
                type = selected.type,
                confidence = selectedConfidence,
                score = selectedScore,
                secondBestType = alternate.type,
                secondBestScore = secondScore,
                evidence = selected.evidence
            )
        )
    }

    private fun confidence(overall: Float): ConfidenceBreakdown =
        ConfidenceBreakdown(
            overall = overall,
            type = overall,
            issuer = 0f,
            date = 0f,
            number = 0f,
            amount = 0f
        )

    private fun strongBoost(set: DocumentCandidateSet): CorrectionMemoryTypeBoost =
        CorrectionMemoryTypeBoost(
            targetType = set.selected.type,
            signalFingerprint = CorrectionMemorySignalFingerprintPolicy.from(set)!!,
            positiveCount = 3,
            negativeCount = 0,
            score = 75,
            scoreGap = 75,
            sourceRuleId = "rule-1"
        )
}
