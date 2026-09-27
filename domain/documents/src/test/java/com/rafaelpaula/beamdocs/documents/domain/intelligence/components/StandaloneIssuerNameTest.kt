package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.issuerConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pre-save slice S2: an issuer may name a document without type evidence when its anchor confirms the role. */
class StandaloneIssuerNameTest {

    private val generator = DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    private val textCleaner = TextCleaner()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val entityReader = OcrTextEntityReader.default()
    private val untrusted = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)

    @Test
    fun `an anchored issuer names an OTHER document for review`() {
        val decision = generator.decide(DocumentType.OTHER, standalone(anchored = true), untrusted)

        assertEquals("Brightmoor GmbH", decision.suggestedName)
        assertEquals(SuggestedNameBasis.ISSUER, decision.basis)
        assertTrue(StandaloneTitleSuggestion.qualifies(decision))
    }

    @Test
    fun `an unanchored header line does not confirm the issuer role`() {
        val decision = generator.decide(DocumentType.OTHER, standalone(anchored = false), untrusted)

        assertNull(decision.suggestedName)
        assertEquals(SuggestedNameBasis.NONE, decision.basis)
    }

    @Test
    fun `a concrete title still outranks the issuer`() {
        val entities = standalone(anchored = true).copy(
            documentTitle = "Świadectwo pracy",
            documentTitleConfidence = CONFIDENT_TITLE
        )

        assertEquals(SuggestedNameBasis.CONCRETE_TITLE, generator.decide(DocumentType.OTHER, entities, untrusted).basis)
    }

    @Test
    fun `the privacy context still refuses the issuer of a medical document`() {
        val entities = standalone(anchored = true).copy(contentSensitivity = NamingSensitivity.MEDICAL)

        assertNull(generator.decide(DocumentType.OTHER, entities, untrusted).suggestedName)
    }

    @Test
    fun `an untrusted recognized type gains no issuer`() {
        val entities = DocumentEntities(issuer = "Brightmoor GmbH", issuerConfidence = anchoredScore(true))

        assertNull(generator.decide(DocumentType.INVOICE, entities, untrusted).suggestedName)
    }

    @Test
    fun `a trusted but unanchored issuer is not a stand-alone name`() {
        val trusted = ConfidenceBreakdown(0.5f, 0.5f, 0.8f, 0f, 0f, 0f)
        val entities = DocumentEntities(issuer = "Brightmoor", issuerConfidence = anchoredScore(false))
        val decision = generator.decide(DocumentType.OTHER, entities, trusted)

        assertEquals(SuggestedNameBasis.ISSUER, decision.basis)
        assertFalse(StandaloneTitleSuggestion.qualifies(decision))
    }

    @Test
    fun `the issuer of a document without type evidence never feeds the stored issuer or the type confidence`() {
        val result = extract("Brightmoor GmbH", "Świadectwo pracy", "Anna Testowska")
        val entities = result.selected.entities

        assertEquals(DocumentType.OTHER, result.selected.type)
        assertEquals("Brightmoor GmbH", entities.standaloneIssuer)
        assertTrue(StandaloneTitleSuggestion.confirmsIssuerRole(entities.standaloneIssuerConfidence))
        assertNull(entities.issuer)
        assertNull(entities.issuerConfidence)
        assertNull(entities.date)
    }

    @Test
    fun `an unanchored first line of a document without type evidence is no issuer`() {
        val entities = extract("Brightmoor", "Świadectwo pracy", "Anna Testowska").selected.entities

        assertNull(entities.standaloneIssuer)
        assertNull(entities.standaloneIssuerConfidence)
    }

    private fun extract(vararg lines: String) =
        textCleaner.cleanToDocumentText(lines.joinToString("\n")).let { text ->
            candidateExtractor.extract(text, entityReader.read(text).entities)
        }

    private fun standalone(anchored: Boolean) = DocumentEntities(
        standaloneIssuer = if (anchored) "Brightmoor GmbH" else "Brightmoor",
        standaloneIssuerConfidence = anchoredScore(anchored)
    )

    private fun anchoredScore(anchored: Boolean) = issuerConfidence(
        anchored = anchored,
        value = "Brightmoor GmbH",
        line = OcrTextLine(raw = "Brightmoor GmbH", normalized = "brightmoor gmbh", lineIndex = 0)
    )
}
