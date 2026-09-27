package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivityEvidence
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The candidate privacy table (OCR naming quality plan, slice 3): which name sources each
 * context admits, decided in the one place that renders names.
 */
class NamingPrivacyTableTest {

    private val generator = DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    private val trusted = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

    @Test
    fun `medical document never renders its issuer`() {
        val decision = generator.decide(
            DocumentType.MEDICAL,
            DocumentEntities(issuer = "Solvi Clinic", issuerConfidence = CONFIDENT_ISSUER, language = "en"),
            trusted
        )

        assertEquals("Medical", decision.suggestedName)
        assertEquals(SuggestedNameBasis.GENERIC_TYPE, decision.basis)
        assertTrue(decision.suppression.suppressedForPolicy.any { it.value == "Solvi Clinic" })
    }

    @Test
    fun `medical document renders only a neutral title from the closed list`() {
        val neutral = generator.generate(
            DocumentType.MEDICAL,
            DocumentEntities(issuer = "Solvi Clinic", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Skierowanie", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"),
            trusted
        )
        val revealing = generator.decide(
            DocumentType.MEDICAL,
            DocumentEntities(
                issuer = "Solvi Clinic", issuerConfidence = CONFIDENT_ISSUER,
                documentTitle = "Hospital discharge summary oncology ward", documentTitleConfidence = CONFIDENT_TITLE,
                language = "en"
            ),
            trusted
        )

        assertEquals("Skierowanie", neutral)
        assertEquals("Medical", revealing.suggestedName)
        assertEquals(PrivacySafetyBand.HIGH, revealing.privacySafety.band)
    }

    @Test
    fun `a neutral label with a revealing extension is not neutral`() {
        val name = generator.generate(
            DocumentType.MEDICAL,
            DocumentEntities(documentTitle = "Referral to oncology", documentTitleConfidence = CONFIDENT_TITLE, language = "en"),
            trusted
        )

        assertEquals("Medical", name)
    }

    @Test
    fun `medical content evidence overrides a wrong category`() {
        val decision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(
                issuer = "Solvi Clinic", issuerConfidence = CONFIDENT_ISSUER,
                documentTitle = "Hospital discharge summary", documentTitleConfidence = CONFIDENT_TITLE,
                language = "en",
                contentSensitivity = NamingSensitivity.MEDICAL
            ),
            trusted
        )

        assertEquals("Invoice", decision.suggestedName)
        assertFalse(decision.suggestedName.orEmpty().contains("Solvi"))
    }

    @Test
    fun `identity document renders neither its raw title nor its issuer`() {
        val decision = generator.decide(
            DocumentType.OFFICIAL_LETTER,
            DocumentEntities(
                issuer = "Passport Office", issuerConfidence = CONFIDENT_ISSUER,
                documentTitle = "Passport renewal confirmation", documentTitleConfidence = CONFIDENT_TITLE,
                language = "en",
                contentSensitivity = NamingSensitivity.IDENTITY
            ),
            trusted
        )

        assertEquals(SuggestedNameBasis.GENERIC_TYPE, decision.basis)
        assertFalse(decision.suggestedName.orEmpty().contains("Passport"))
    }

    @Test
    fun `identity document of unknown type gets no suggestion`() {
        val decision = generator.decide(
            DocumentType.OTHER,
            DocumentEntities(
                issuer = "Passport Office", issuerConfidence = CONFIDENT_ISSUER,
                documentTitle = "Passport renewal confirmation", documentTitleConfidence = CONFIDENT_TITLE,
                contentSensitivity = NamingSensitivity.IDENTITY
            ),
            trusted
        )

        assertEquals(null, decision.suggestedName)
        assertEquals(SuggestedNameBasis.NONE, decision.basis)
    }

    @Test
    fun `a title shaped like a person name is refused and the issuer takes over`() {
        val name = generator.generate(
            DocumentType.CONTRACT,
            DocumentEntities(issuer = "SOLVANE MEDIA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Anna Testowska", documentTitleConfidence = CONFIDENT_TITLE, language = "en"),
            trusted
        )

        assertEquals("SOLVANE MEDIA", name)
    }

    @Test
    fun `a capitalized title with a family word is not a person`() {
        val name = generator.generate(
            DocumentType.CONTRACT,
            DocumentEntities(documentTitle = "Allgemeine Geschäftsbedingungen", documentTitleConfidence = CONFIDENT_TITLE, language = "de"),
            trusted
        )

        assertEquals("Allgemeine Geschäftsbedingungen", name)
    }

    @Test
    fun `a title keeps its accents and apostrophes`() {
        val name = generator.generate(
            DocumentType.CONTRACT,
            DocumentEntities(documentTitle = "  Contrat d'assurance   habitation ", documentTitleConfidence = CONFIDENT_TITLE, language = "fr"),
            trusted
        )

        assertEquals("Contrat d'assurance habitation", name)
    }

    @Test
    fun `ordinary document still renders a safe issuer`() {
        val name = generator.generate(
            DocumentType.INVOICE,
            DocumentEntities(issuer = "KESTREL MEDIA", issuerConfidence = CONFIDENT_ISSUER, language = "en"),
            trusted
        )

        assertEquals("KESTREL MEDIA", name)
    }

    @Test
    fun `content evidence detects health and identity markers`() {
        assertEquals(NamingSensitivity.MEDICAL, NamingSensitivityEvidence.detect("rozpoznanie: podejrzenie astmy"))
        assertEquals(NamingSensitivity.MEDICAL, NamingSensitivityEvidence.detect("solvi clinic referral"))
        assertEquals(NamingSensitivity.IDENTITY, NamingSensitivityEvidence.detect("dowod osobisty seria abc"))
        assertEquals(NamingSensitivity.IDENTITY, NamingSensitivityEvidence.detect("carte nationale d'identite"))
        assertEquals(NamingSensitivity.NONE, NamingSensitivityEvidence.detect("faktura vat za energie"))
    }
}
