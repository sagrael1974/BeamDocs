package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidate
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidateSet
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceItem
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegment
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfidenceScorerTest {

    private val scorer = ConfidenceScorer()

    @Test
    fun `does not let issuer and date rescue unknown document type`() {
        val result = scorer.score(
            typeResult = DocumentTypeClassifier.ClassificationResult(
                type = DocumentType.OTHER,
                confidence = 0.1f,
                score = 1.5f
            ),
            entities = DocumentEntities(
                issuer = "Example Company",
                date = "2026-05-24",
                amount = "120.00 PLN"
            )
        )

        assertTrue("Unknown type should stay low confidence, was ${result.overall}", result.overall < 0.4f)
        assertEquals(0.25f, result.overall)
    }

    @Test
    fun `caps overall confidence when document type evidence is weak`() {
        val typeResult = DocumentTypeClassifier.ClassificationResult(
            type = DocumentType.INVOICE,
            confidence = 0.35f,
            score = 3.5f
        )
        val result = scorer.score(
            typeResult = typeResult,
            entities = DocumentEntities(
                issuer = "Example Company",
                date = "2026-05-24",
                documentNumber = "FV/1/2026",
                amount = "120.00 PLN"
            ),
            candidateSet = candidateSet(typeResult, structuralSegments = listOf(segment(OcrTextStructuralSegmentType.PAYMENT)))
        )

        assertTrue("Weak type should not become detected, was ${result.overall}", result.overall <= 0.55f)
    }

    @Test
    fun `allows high confidence when document type and entities are strong`() {
        val typeResult = DocumentTypeClassifier.ClassificationResult(
            type = DocumentType.INVOICE,
            confidence = 0.9f,
            score = 10f
        )
        val result = scorer.score(
            typeResult = typeResult,
            entities = DocumentEntities(
                issuer = "Example Company",
                date = "2026-05-24",
                documentNumber = "FV/1/2026",
                amount = "120.00 PLN"
            ),
            candidateSet = candidateSet(typeResult, structuralSegments = listOf(segment(OcrTextStructuralSegmentType.PAYMENT)))
        )

        assertTrue("Strong type and entities should stay high confidence, was ${result.overall}", result.overall >= 0.7f)
    }

    @Test
    fun `structure boost only applies when base type is already detected`() {
        val strongType = DocumentTypeClassifier.ClassificationResult(
            type = DocumentType.INVOICE,
            confidence = 0.9f,
            score = 10f
        )
        val entities = DocumentEntities(
            issuer = "Example Company",
            date = "2026-05-24"
        )

        val withoutStructure = scorer.score(
            typeResult = strongType,
            entities = entities,
            candidateSet = candidateSet(strongType)
        )
        val withStructure = scorer.score(
            typeResult = strongType,
            entities = entities,
            candidateSet = candidateSet(strongType, structuralSegments = listOf(segment(OcrTextStructuralSegmentType.TABLE_LIKE)))
        )

        assertTrue(withStructure.overall > withoutStructure.overall)
        assertNotEquals(withoutStructure.overall, withStructure.overall)
    }

    @Test
    fun `explicit fiscal receipt context reaches detected confidence without clean issuer`() {
        val typeResult = DocumentTypeClassifier.ClassificationResult(
            type = DocumentType.RECEIPT,
            confidence = 0.75f,
            score = 9f,
            evidence = listOf(
                EvidenceItem(
                    documentType = DocumentType.RECEIPT,
                    evidenceType = EvidenceType.PHRASE,
                    text = ReceiptQualityGuards.FISCAL_RECEIPT_CONTEXT_EVIDENCE,
                    weight = 3f,
                    reason = "test fiscal context"
                )
            )
        )

        val result = scorer.score(
            typeResult = typeResult,
            entities = DocumentEntities(
                date = "2026-05-29",
                amount = "333.46"
            ),
            candidateSet = candidateSet(typeResult)
        )

        assertTrue(
            "Fiscal receipt context should be enough for detected Smart/folder behavior, was ${result.overall}",
            result.overall >= RecognitionThresholds.MIN_DETECTED_CONFIDENCE
        )
    }

    private fun candidateSet(
        typeResult: DocumentTypeClassifier.ClassificationResult,
        structuralSegments: List<OcrTextStructuralSegment> = emptyList()
    ): DocumentCandidateSet {
        val candidate = DocumentCandidate(
            type = typeResult.type,
            score = typeResult.score,
            confidence = typeResult.confidence,
            entities = DocumentEntities(),
            evidence = emptyList(),
            isSelected = true
        )
        return DocumentCandidateSet(
            selected = candidate,
            candidates = listOf(candidate),
            classification = typeResult,
            structuralSegments = structuralSegments
        )
    }

    private fun segment(type: OcrTextStructuralSegmentType): OcrTextStructuralSegment =
        OcrTextStructuralSegment(
            type = type,
            pageIndex = 0,
            startBlockIndex = 0,
            endBlockIndex = 0,
            startOffset = 0,
            endOffset = 10,
            confidence = 80,
            reason = "TEST"
        )
}
