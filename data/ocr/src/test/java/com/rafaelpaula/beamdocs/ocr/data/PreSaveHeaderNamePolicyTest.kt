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
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreSaveHeaderNamePolicyTest {

    @Test
    fun `uses the domain proposal without a date when it is safe and names the same type`() {
        val analysis = analysis(name = "Vodafone · Rechnung", type = DocumentType.INVOICE)

        val name = PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE)

        assertEquals("Vodafone · Rechnung", name)
    }

    @Test
    fun `shows a generic type label only when the domain chose it`() {
        val analysis = analysis(name = "Rechnung", type = DocumentType.INVOICE, basis = SuggestedNameBasis.GENERIC_TYPE)

        assertEquals("Rechnung", PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE))
    }

    @Test
    fun `names nothing when the proposal names another type`() {
        val analysis = analysis(name = "Scan", type = DocumentType.OTHER)

        assertNull(PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE))
    }

    @Test
    fun `names nothing when the proposal is not privacy safe`() {
        listOf(
            analysis(name = "Anna Kowalska · Invoice", type = DocumentType.INVOICE, band = PrivacySafetyBand.LOW),
            analysis(
                name = "Anna Kowalska · Invoice",
                type = DocumentType.INVOICE,
                suppressionBand = PrivacySafetyBand.LOW
            )
        ).forEach { analysis ->
            assertNull(PreSaveHeaderNamePolicy.candidate(analysis, DocumentType.INVOICE))
        }
    }

    @Test
    fun `a header without a type shows only a name the stand-alone contract qualifies`() {
        val title = analysis(name = "Świadectwo pracy", type = DocumentType.OTHER, basis = SuggestedNameBasis.CONCRETE_TITLE)
        val issuer = analysis(name = "Brightmoor GmbH", type = DocumentType.OTHER, source = anchored(0.9f))

        assertEquals("Świadectwo pracy", PreSaveHeaderNamePolicy.standalone(title))
        assertEquals("Brightmoor GmbH", PreSaveHeaderNamePolicy.standalone(issuer))
    }

    @Test
    fun `a header without a type shows no unconfirmed issuer, type label or unsafe name`() {
        listOf(
            analysis(name = "Brightmoor", type = DocumentType.OTHER),
            analysis(name = "Brightmoor", type = DocumentType.OTHER, source = anchored(0.45f)),
            analysis(name = "Rechnung", type = DocumentType.OTHER, basis = SuggestedNameBasis.GENERIC_TYPE),
            analysis(
                name = "Brightmoor GmbH",
                type = DocumentType.OTHER,
                source = anchored(0.9f),
                suppressionBand = PrivacySafetyBand.LOW
            )
        ).forEach { analysis ->
            assertNull(analysis.nameDecision.toString(), PreSaveHeaderNamePolicy.standalone(analysis))
        }
    }

    private fun anchored(value: Float) = SemanticConfidenceScore(
        value = 0.75f,
        band = SemanticConfidenceBand.MEDIUM,
        components = mapOf(SemanticConfidenceComponent.ANCHOR_STRENGTH to value)
    )

    private fun analysis(
        name: String,
        type: DocumentType,
        band: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        suppressionBand: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        basis: SuggestedNameBasis = SuggestedNameBasis.ISSUER,
        source: SemanticConfidenceScore? = null
    ) = DocumentAnalysisResult(
        suggestedName = name,
        nameDecision = DocumentNameDecision(
            mode = DocumentNamingMode.PRIVATE,
            suggestedName = name,
            privacySafety = PrivacySafetyScore(1f, band),
            semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
            suppression = SuppressionPolicyResult(finalPrivacyBand = suppressionBand),
            basis = basis,
            sourceConfidence = source
        ),
        documentType = type,
        entities = DocumentEntities(),
        confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)
    )
}
