package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 2026-09-26 naming order: concrete title, then issuer, then generic type, then nothing. */
class DocumentNameGeneratorPolicyTest {

    private val generator = DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    private val high = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.9f, 0f)

    @Test
    fun `a confident type does not carry an unscored or weak issuer`() {
        val unscored = DocumentEntities(issuer = "Kestrel Media", language = "pl")
        val weak = unscored.copy(
            issuerConfidence = SemanticConfidenceScore(value = 0.57f, band = SemanticConfidenceBand.MEDIUM)
        )

        listOf(unscored, weak).forEach { entities ->
            val decision = generator.decide(DocumentType.INVOICE, entities, high)

            assertEquals("Faktura", decision.suggestedName)
            assertEquals(SuggestedNameBasis.GENERIC_TYPE, decision.basis)
            assertEquals(listOf("Kestrel Media"), decision.suppression.suppressedForLowValidity.map { it.value })
        }
    }

    @Test
    fun `an unscored or unconfident title is not rendered and the issuer takes over`() {
        val unscored = DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Rozliczenie energii", language = "pl")
        val weak = unscored.copy(
            documentTitleConfidence = SemanticConfidenceScore(value = 0.6f, band = SemanticConfidenceBand.MEDIUM)
        )

        listOf(unscored, weak).forEach { entities ->
            val decision = generator.decide(DocumentType.INVOICE, entities, high)

            assertEquals("ENERGIA NOVA", decision.suggestedName)
            assertEquals(SuggestedNameBasis.ISSUER, decision.basis)
            assertEquals(listOf("Rozliczenie energii"), decision.suppression.suppressedForLowValidity.map { it.value })
        }
    }

    @Test
    fun `plan examples follow title then issuer then type`() {
        assertEquals(
            "Rozliczenie energii",
            name(DocumentType.INVOICE, DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Rozliczenie energii", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"))
        )
        assertEquals(
            "ENERGIA NOVA",
            name(DocumentType.INVOICE, DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Faktura VAT nr FV/12/2026", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"))
        )
        assertEquals("Faktura", name(DocumentType.INVOICE, DocumentEntities(language = "pl")))
        assertEquals(
            "Rachunek za energię",
            name(DocumentType.INVOICE, DocumentEntities(documentTitle = "Rachunek za energię", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"))
        )
    }

    @Test
    fun `generic header without an issuer falls to the type label in the app language`() {
        val decision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(documentTitle = "Rechnung Nr. 2026-17", documentTitleConfidence = CONFIDENT_TITLE, language = "de"),
            high,
            nameLanguage = "pl"
        )

        assertEquals("Faktura", decision.suggestedName)
        assertEquals(SuggestedNameBasis.GENERIC_TYPE, decision.basis)
        assertTrue(decision.suppression.keptFields.isEmpty())
    }

    @Test
    fun `a header number never renders as a concrete title`() {
        val decision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Faktura VAT nr FV/12/2026", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"),
            high,
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("ENERGIA NOVA", decision.suggestedName)
        assertFalse(decision.suggestedName.orEmpty().contains("12"))
        assertEquals(SuggestedNameBasis.ISSUER, decision.basis)
    }

    @Test
    fun `header with a broken number is blocked as low validity`() {
        val decision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Faktura nr ###", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"),
            high
        )

        assertEquals("ENERGIA NOVA", decision.suggestedName)
        assertEquals(1, decision.suppression.suppressedForLowValidity.size)
        assertEquals(PrivacySafetyBand.HIGH, decision.suppression.finalPrivacyBand)
    }

    @Test
    fun `a generic header equal to the type label does not mark the name as a leak`() {
        val decision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(documentTitle = "Faktura", documentTitleConfidence = CONFIDENT_TITLE, language = "pl"),
            high
        )

        assertEquals("Faktura", decision.suggestedName)
        assertEquals(PrivacySafetyBand.HIGH, decision.suppression.finalPrivacyBand)
        assertEquals(PrivacySafetyBand.HIGH, decision.privacySafety.band)
    }

    @Test
    fun `no qualifying candidate means no suggestion instead of Scan`() {
        val low = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        val decisions = listOf(
            generator.decide(DocumentType.OTHER, DocumentEntities(), high),
            generator.decide(DocumentType.INVOICE, DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER), low)
        )

        decisions.forEach { decision ->
            assertNull(decision.suggestedName)
            assertEquals(SuggestedNameBasis.NONE, decision.basis)
            assertTrue(decision.suppression.keptFields.isEmpty())
        }
    }

    @Test
    fun `kept fields describe only what the name renders`() {
        val longTitle = "Dyspozycja wkladow na wypadek smierci posiadacza rachunku"
        val issuerDecision = generator.decide(
            DocumentType.BANK,
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = longTitle, documentTitleConfidence = CONFIDENT_TITLE),
            high
        )
        assertEquals("ENERGIA NOVA", issuerDecision.suggestedName)
        assertEquals(listOf("ENERGIA NOVA"), issuerDecision.suppression.keptFields.map { it.value })

        val titleDecision = generator.decide(
            DocumentType.BANK,
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Umsatzdetails", documentTitleConfidence = CONFIDENT_TITLE),
            high
        )
        assertEquals(listOf("Umsatzdetails"), titleDecision.suppression.keptFields.map { it.value })

        val numberDecision = generator.decide(
            DocumentType.INVOICE,
            DocumentEntities(issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER, documentNumber = "FV-2026-000123"),
            high,
            mode = DocumentNamingMode.DETAILED
        )
        assertEquals("Apple · #000123", numberDecision.suggestedName)
        assertEquals(listOf("Apple", "000123"), numberDecision.suppression.keptFields.map { it.value })
    }

    @Test
    fun `more confidence never makes the name worse`() {
        val entitiesByCase = listOf(
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER, documentTitle = "Rozliczenie energii", documentTitleConfidence = CONFIDENT_TITLE),
            DocumentEntities(issuer = "ENERGIA NOVA", issuerConfidence = CONFIDENT_ISSUER),
            DocumentEntities(documentTitle = "Faktura nr 12", documentTitleConfidence = CONFIDENT_TITLE),
            DocumentEntities()
        )
        val levels = listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f)

        entitiesByCase.forEach { entities ->
            val ranks = levels.map { overall ->
                generator.decide(DocumentType.INVOICE, entities, high.copy(overall = overall)).basis.rank()
            }
            assertEquals("Rank fell for $ranks", ranks.sorted(), ranks)
        }
    }

    @Test
    fun `no category is appended to any basis`() {
        listOf(
            DocumentEntities(issuer = "Vodafone", issuerConfidence = CONFIDENT_ISSUER, language = "de"),
            DocumentEntities(documentTitle = "Rechnung Juli", documentTitleConfidence = CONFIDENT_TITLE, language = "de"),
            DocumentEntities(language = "de")
        ).forEach { entities ->
            val name = requireNotNull(name(DocumentType.INVOICE, entities))
            assertFalse(name, name.contains("·"))
        }
    }

    private fun name(type: DocumentType, entities: DocumentEntities): String? =
        generator.generate(type, entities, high)

    private fun SuggestedNameBasis.rank(): Int = when (this) {
        SuggestedNameBasis.NONE -> 0
        SuggestedNameBasis.GENERIC_TYPE -> 1
        SuggestedNameBasis.ISSUER -> 2
        SuggestedNameBasis.CONCRETE_TITLE -> 3
    }
}
