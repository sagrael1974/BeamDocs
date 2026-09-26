package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult
import org.junit.Assert.assertEquals
import org.junit.Test

class PreSaveHeaderNamePolicyTest {

    @Test
    fun `uses the domain proposal without a date when it is safe and names the same type`() {
        val analysis = analysis(name = "Vodafone · Rechnung", type = DocumentType.INVOICE)

        val name = PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE, "de")

        assertEquals("Vodafone · Rechnung", name)
    }

    @Test
    fun `falls back to the type label when the proposal names another type`() {
        val analysis = analysis(name = "Scan", type = DocumentType.OTHER)

        val name = PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE, "de")

        assertEquals("Rechnung", name)
    }

    @Test
    fun `falls back to the type label when the proposal is not privacy safe`() {
        listOf(
            analysis(name = "Anna Kowalska · Invoice", type = DocumentType.INVOICE, band = PrivacySafetyBand.LOW),
            analysis(
                name = "Anna Kowalska · Invoice",
                type = DocumentType.INVOICE,
                suppressionBand = PrivacySafetyBand.LOW
            )
        ).forEach { analysis ->
            val name = PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE, "en")

            assertEquals("Invoice", name)
        }
    }

    private fun analysis(
        name: String,
        type: DocumentType,
        band: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        suppressionBand: PrivacySafetyBand = PrivacySafetyBand.HIGH
    ) = DocumentAnalysisResult(
        suggestedName = name,
        nameDecision = DocumentNameDecision(
            mode = DocumentNamingMode.PRIVATE,
            suggestedName = name,
            privacySafety = PrivacySafetyScore(1f, band),
            semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
            suppression = SuppressionPolicyResult(finalPrivacyBand = suppressionBand),
            basis = SuggestedNameBasis.ISSUER
        ),
        documentType = type,
        entities = DocumentEntities(),
        confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)
    )
}
