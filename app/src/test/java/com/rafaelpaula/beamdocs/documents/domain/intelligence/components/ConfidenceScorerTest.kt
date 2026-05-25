package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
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
        val result = scorer.score(
            typeResult = DocumentTypeClassifier.ClassificationResult(
                type = DocumentType.INVOICE,
                confidence = 0.35f,
                score = 3.5f
            ),
            entities = DocumentEntities(
                issuer = "Example Company",
                date = "2026-05-24",
                documentNumber = "FV/1/2026",
                amount = "120.00 PLN"
            )
        )

        assertTrue("Weak type should not become detected, was ${result.overall}", result.overall <= 0.55f)
    }

    @Test
    fun `allows high confidence when document type and entities are strong`() {
        val result = scorer.score(
            typeResult = DocumentTypeClassifier.ClassificationResult(
                type = DocumentType.INVOICE,
                confidence = 0.9f,
                score = 10f
            ),
            entities = DocumentEntities(
                issuer = "Example Company",
                date = "2026-05-24",
                documentNumber = "FV/1/2026",
                amount = "120.00 PLN"
            )
        )

        assertTrue("Strong type and entities should stay high confidence, was ${result.overall}", result.overall >= 0.7f)
    }
}
