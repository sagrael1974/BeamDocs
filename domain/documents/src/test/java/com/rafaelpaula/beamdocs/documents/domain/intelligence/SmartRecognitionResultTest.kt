package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartRecognitionResultTest {

    @Test
    fun `other document type remains distinct from no strong suggestion status`() {
        val result = SmartRecognitionResult.from(
            candidateSet = candidateSet(
                selectedType = DocumentType.OTHER,
                score = 0f,
                confidence = 0.1f
            ),
            confidence = confidence(overall = 0.1f)
        )

        assertNotEquals(DocumentType.OTHER, RecognitionSuggestionStatus.NO_STRONG_SUGGESTION)
        assertEquals(DocumentType.OTHER, result.topCandidate.type)
        assertEquals(RecognitionSuggestionStatus.NO_STRONG_SUGGESTION, result.status)
    }

    @Test
    fun `no strong suggestion exposes no suggested type`() {
        val result = SmartRecognitionResult.from(
            candidateSet = candidateSet(
                selectedType = DocumentType.OTHER,
                score = 0f,
                confidence = 0.1f
            ),
            confidence = confidence(overall = 0.25f)
        )

        assertEquals(RecognitionSuggestionStatus.NO_STRONG_SUGGESTION, result.status)
        assertNull(result.suggestedType)
        assertNull(result.suggestedFolderCategoryKey)
        assertFalse(result.hasUserFacingSuggestion)
    }

    @Test
    fun `low strength candidate stays diagnostic and creates no folder suggestion`() {
        val result = SmartRecognitionResult.from(
            candidateSet = candidateSet(
                selectedType = DocumentType.INVOICE,
                score = 3.5f,
                confidence = 0.35f
            ),
            confidence = confidence(overall = 0.35f)
        )

        assertEquals(SuggestionStrength.LOW, result.strength)
        assertEquals(DocumentType.INVOICE, result.topCandidate.type)
        assertEquals(RecognitionSuggestionStatus.NO_STRONG_SUGGESTION, result.status)
        assertNull(result.suggestedType)
        assertNull(result.suggestedFolderCategoryKey)
        assertFalse(result.hasUserFacingSuggestion)
    }

    @Test
    fun `medium strength candidate can expose a user-facing type and folder category`() {
        val result = SmartRecognitionResult.from(
            candidateSet = candidateSet(
                selectedType = DocumentType.INVOICE,
                score = 6f,
                confidence = 0.6f,
                alternateConfidence = 0.2f
            ),
            confidence = confidence(overall = 0.6f)
        )

        assertEquals(SuggestionStrength.MEDIUM, result.strength)
        assertEquals(RecognitionSuggestionStatus.SUGGESTION, result.status)
        assertEquals(DocumentType.INVOICE, result.suggestedType)
        assertEquals(DocumentType.INVOICE.categoryKey, result.suggestedFolderCategoryKey)
        assertEquals(true, result.hasUserFacingSuggestion)
    }

    private fun candidateSet(
        selectedType: DocumentType,
        score: Float,
        confidence: Float,
        alternateConfidence: Float = (confidence - 0.1f).coerceAtLeast(0.1f)
    ): DocumentCandidateSet {
        val selected = DocumentCandidate(
            type = selectedType,
            score = score,
            confidence = confidence,
            entities = DocumentEntities(),
            evidence = if (selectedType == DocumentType.INVOICE) listOf(
                EvidenceItem(
                    documentType = DocumentType.INVOICE,
                    evidenceType = EvidenceType.PHRASE,
                    text = "faktura vat",
                    weight = (score - 1f).coerceAtLeast(0.1f),
                    reason = "Test invoice anchor"
                ),
                EvidenceItem(
                    documentType = DocumentType.INVOICE,
                    evidenceType = EvidenceType.KEYWORD,
                    text = "nip",
                    weight = 1f,
                    reason = "Test tax identifier"
                )
            ) else listOf(
                EvidenceItem(
                    documentType = selectedType.takeUnless { it == DocumentType.OTHER },
                    evidenceType = EvidenceType.KEYWORD,
                    text = "test_signal",
                    weight = score,
                    reason = "Test signal"
                )
            ),
            isSelected = true
        )
        val alternate = DocumentCandidate(
            type = DocumentType.RECEIPT,
            score = (score - 1f).coerceAtLeast(0f),
            confidence = alternateConfidence,
            entities = DocumentEntities(),
            evidence = emptyList(),
            isSelected = false
        )

        return DocumentCandidateSet(
            selected = selected,
            candidates = listOf(selected, alternate),
            classification = DocumentTypeClassifier.ClassificationResult(
                type = selectedType,
                confidence = confidence,
                score = score,
                secondBestType = alternate.type,
                secondBestScore = alternate.score,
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
}
