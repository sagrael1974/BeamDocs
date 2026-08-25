package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DocumentNameGeneratorTest {

    private val shadowStatsRecorder = SmartNamingShadowStatsRecorder()
    private val generator = DocumentNameGenerator(PrivacySafetyEvaluator(), shadowStatsRecorder)

    @Test
    fun `should generate high confidence invoice name`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.9f, 0f)
        
        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)
        assertEquals("Apple Invoice 2026-05-14", name)
    }

    @Test
    fun `private naming should not include document number`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-2026-000123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.7f, 0f)

        val name = generator.generate(
            type = DocumentType.INVOICE,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            mode = DocumentNamingMode.PRIVATE
        )

        assertEquals("Apple Invoice 2026-05-14", name)
    }

    @Test
    fun `detailed naming should append shortened validated document number`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-2026-000123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.7f, 0f)

        val name = generator.generate(
            type = DocumentType.INVOICE,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Apple Invoice 2026-05-14 #000123", name)
    }

    @Test
    fun `detailed naming should not append low confidence document number`() {
        val entities = DocumentEntities(
            issuer = "Apple",
            date = "2026-05-14",
            documentNumber = "FV-2026-000123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.69f, 0f)

        val name = generator.generate(
            type = DocumentType.INVOICE,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Apple Invoice 2026-05-14", name)
    }

    @Test
    fun `detailed naming should not append account-like document number`() {
        val entities = DocumentEntities(
            issuer = "ING",
            date = "2026-05-14",
            documentNumber = "123456789012"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.7f, 0f)

        val name = generator.generate(
            type = DocumentType.BANK,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("ING Bank 2026-05-14", name)
    }

    @Test
    fun `detailed naming should not append amount-like document number`() {
        val entities = DocumentEntities(
            issuer = "Shop",
            date = "2026-05-14",
            documentNumber = "999.00"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.7f, 0f)

        val name = generator.generate(
            type = DocumentType.RECEIPT,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Shop Receipt 2026-05-14", name)
    }

    @Test
    fun `private naming should not include receipt amount`() {
        val entities = DocumentEntities(
            issuer = "Shop",
            date = "2026-05-14",
            amount = "999.00 EUR"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0.9f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence, 0L)

        assertEquals("Shop Receipt 2026-05-14", name)
    }

    @Test
    fun `private naming should drop person-like issuer`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("Medical 2026-05-14", name)
    }

    @Test
    fun `decision records suppressed private fields without leaking them to metrics snapshot`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska",
            date = "2026-05-14",
            amount = "999.00 EUR"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0.9f)

        val decision = generator.decide(DocumentType.MEDICAL, entities, confidence, 0L)
        val snapshot = shadowStatsRecorder.snapshot()

        assertEquals("Medical 2026-05-14", decision.suggestedName)
        assertEquals(PrivacySafetyBand.HIGH, decision.suppression.finalPrivacyBand)
        assertEquals(1, decision.suppression.suppressedForPrivacy.size)
        assertEquals(1, decision.suppression.suppressedForPolicy.size)
        assertEquals(1f, snapshot.leakageMetrics.safeSuggestionCoverage)
        assertEquals(0, snapshot.leakageMetrics.personNameLeakageCount)
        assertEquals(0, snapshot.leakageMetrics.forbiddenAmountInNameCount)
        assertFalse(snapshot.toString().contains("Anna Kowalska"))
        assertFalse(snapshot.toString().contains("999.00"))
    }

    @Test
    fun `private naming should drop identifier-like title`() {
        val entities = DocumentEntities(
            issuer = "ING",
            documentTitle = "IBAN DE12 5001 0517 5433 5989 49",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence, 0L)

        assertEquals("ING Bank 2026-05-14", name)
    }

    @Test
    fun `should fallback for low confidence`() {
        val entities = DocumentEntities(date = "2026-05-14")
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        
        val name = generator.generate(DocumentType.OTHER, entities, confidence, 0L)
        assertEquals("Scan 1970-01-01", name)
    }

    @Test
    fun `should use official form title instead of generic document for medium confidence`() {
        val entities = DocumentEntities(
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence, 0L)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should use import date for a medium confidence official letter without a title or document date`() {
        val entities = DocumentEntities(issuer = "Poczta Polska")
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence, 0L)

        assertEquals("Poczta Polska Letter 1970-01-01", name)
    }

    @Test
    fun `should omit date from high confidence official form name`() {
        val entities = DocumentEntities(
            issuer = "Poczta Polska",
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.8f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence, 0L)

        assertEquals("Poczta Polska Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should remove trailing polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should remove complete polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should not append generic reference to medical name`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14",
            documentNumber = "umowyz"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.7f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-05-14", name)
    }

    @Test
    fun `should remove noisy polish company suffix with OCR zero`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP . z O 0.",
            date = "2026-06.14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence, 0L)

        assertEquals("GRUPA PANDA MED HOLDING Medical 2026-06-14", name)
    }

    @Test
    fun `should use bank document title when available`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.",
            documentTitle = "Dyspozycja wkladow na wypadek smierci",
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence, 0L)

        assertEquals("BNP PARIBAS Dyspozycja wkladow na wypadek smierci 2026-05-10", name)
    }

    @Test
    fun `should normalize noisy ING issuer variants`() {
        val entities = DocumentEntities(
            issuer = "ING-DiRo AG 60628 Fronkfurt orn Main",
            date = "2023-11-06"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0.8f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence, 0L)

        assertEquals("ING Bank 2023-11-06", name)
    }

    @Test
    fun `should use FATCA CRS title for tax self certification names`() {
        val entities = DocumentEntities(
            issuer = "ING-DiBo AG",
            documentTitle = "FATCA CRS Self-certification",
            date = "2003-05-31",
            documentNumber = "GBFCFE403"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence, 0L)

        assertEquals("ING FATCA CRS Self-certification 2003-05-31", name)
    }

    @Test
    fun `should use polish type label for polish document names`() {
        val entities = DocumentEntities(
            issuer = "InterRisk",
            date = "2021-08-24",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence, 0L)

        assertEquals("InterRisk Ubezpieczenie", name)
    }

    @Test
    fun `should use german type label for german document names`() {
        val entities = DocumentEntities(
            issuer = "Vodafone",
            date = "2026-07-21",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)

        assertEquals("Vodafone Rechnung 2026-07-21", name)
    }

    @Test
    fun `should omit a type label already present as an issuer word`() {
        val entities = DocumentEntities(
            issuer = "Agentur fur Arbeit",
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence, 0L)

        assertEquals("Agentur fur Arbeit 2026-05-14", name)
    }

    @Test
    fun `should keep a type label that is not an issuer word`() {
        val entities = DocumentEntities(
            issuer = "Finanzamt",
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence, 0L)

        assertEquals("Finanzamt Steuer 2026-05-14", name)
    }

    @Test
    fun `should omit document date from a one-off name with a title`() {
        val entities = DocumentEntities(
            issuer = "Agentur fur Arbeit",
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence, 0L)

        assertEquals("Agentur fur Arbeit Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should not substitute import date for a recurring name without a document date`() {
        val entities = DocumentEntities(issuer = "Apple")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)

        assertEquals("Apple Invoice", name)
    }

    @Test
    fun `should use import date for an otherwise indistinguishable one-off name`() {
        val entities = DocumentEntities(issuer = "Agentur fur Arbeit", language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence, 0L)

        assertEquals("Agentur fur Arbeit 1970-01-01", name)
    }

    @Test
    fun `should use UI language for the type label without changing document title`() {
        val entities = DocumentEntities(
            issuer = "Vodafone",
            documentTitle = "Rechnung Juli",
            date = "2026-07-21",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(
            type = DocumentType.INVOICE,
            entities = entities,
            confidence = confidence,
            createdAtMillis = 0L,
            nameLanguage = "pl"
        )

        assertEquals("Vodafone Faktura 2026-07-21", name)
        assertEquals("Rechnung Juli", entities.documentTitle)
        assertEquals("de", entities.language)
    }

    @Test
    fun `should not append OCR word fragments without a valid document number format`() {
        listOf("ered", "erred", "tionality").forEach { fragment ->
            val entities = DocumentEntities(
                issuer = "ING",
                date = "2003-05-31",
                documentNumber = fragment
            )
            val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

            val name = generator.generate(DocumentType.TAX, entities, confidence, 0L)

            assertEquals("Failed for $fragment", "ING Tax 2003-05-31", name)
        }
    }

    @Test
    fun `should not append insurance series label as document number`() {
        val entities = DocumentEntities(
            issuer = "InterRisk",
            date = "2021-08-24",
            documentNumber = "seria",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence, 0L)

        assertEquals("InterRisk Ubezpieczenie", name)
    }

    @Test
    fun `should omit an oversized segment instead of truncating it`() {
        val longIssuer = "Issuer".repeat(13)
        val entities = DocumentEntities(
            issuer = longIssuer,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence, 0L)

        assertEquals("Invoice 2026-05-14", name)
    }

}
