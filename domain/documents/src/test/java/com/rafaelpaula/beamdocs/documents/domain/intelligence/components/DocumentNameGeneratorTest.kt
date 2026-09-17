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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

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
        
        val name = generator.generate(DocumentType.INVOICE, entities, confidence)
        assertEquals("Apple · Invoice", name)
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
            mode = DocumentNamingMode.PRIVATE
        )

        assertEquals("Apple · Invoice", name)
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
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Apple · Invoice · #000123", name)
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
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Apple · Invoice", name)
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
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("ING · Bank", name)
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
            mode = DocumentNamingMode.DETAILED
        )

        assertEquals("Shop · Receipt", name)
    }

    @Test
    fun `private naming should not include receipt amount`() {
        val entities = DocumentEntities(
            issuer = "Shop",
            date = "2026-05-14",
            amount = "999.00 EUR"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0.9f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertEquals("Shop · Receipt", name)
    }

    @Test
    fun `private naming should drop person-like issuer`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("Medical", name)
    }

    @Test
    fun `decision records suppressed private fields without leaking them to metrics snapshot`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska",
            date = "2026-05-14",
            amount = "999.00 EUR"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0.9f)

        val decision = generator.decide(DocumentType.MEDICAL, entities, confidence)
        val snapshot = shadowStatsRecorder.snapshot()

        assertEquals("Medical", decision.suggestedName)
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

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("ING · Bank", name)
    }

    @Test
    fun `should fallback for low confidence`() {
        val entities = DocumentEntities(date = "2026-05-14")
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        
        val name = generator.generate(DocumentType.OTHER, entities, confidence)
        assertEquals("Scan", name)
    }

    @Test
    fun `should use official form title instead of generic document for medium confidence`() {
        val entities = DocumentEntities(
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should not add an import date to a medium confidence official letter without a title`() {
        val entities = DocumentEntities(issuer = "Poczta Polska")
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Poczta Polska · Letter", name)
    }

    @Test
    fun `should omit date from high confidence official form name`() {
        val entities = DocumentEntities(
            issuer = "Poczta Polska",
            documentTitle = "Pelnomocnictwo pocztowe",
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.8f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Poczta Polska · Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should remove trailing polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING · Medical", name)
    }

    @Test
    fun `should remove complete polish company suffix before appending type`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING · Medical", name)
    }

    @Test
    fun `should not append generic reference to medical name`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.",
            date = "2026-05-14",
            documentNumber = "umowyz"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.7f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING · Medical", name)
    }

    @Test
    fun `should remove noisy polish company suffix with OCR zero`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP . z O 0.",
            date = "2026-06.14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING · Medical", name)
    }

    @Test
    fun `should use bank document title when available`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.",
            documentTitle = "Dyspozycja na wypadek smierci",
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("BNP PARIBAS · Dyspozycja na wypadek smierci", name)
    }

    @Test
    fun `should normalize noisy ING issuer variants`() {
        val entities = DocumentEntities(
            issuer = "ING-DiRo AG 60628 Fronkfurt orn Main",
            date = "2023-11-06"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0.8f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("ING · Bank", name)
    }

    @Test
    fun `should fall back to the type label when a title does not fit`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.",
            documentTitle = "Dyspozycja wkladow na wypadek smierci posiadacza rachunku",
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("BNP PARIBAS · Bank", name)
    }

    @Test
    fun `should drop trailing issuer words before dropping the title`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.",
            documentTitle = "Dyspozycja wkladow na wypadek smierci",
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("BNP \u00B7 Dyspozycja wkladow na wypadek smierci", name)
    }

    @Test
    fun `should keep the type label and shorten a long issuer by whole words`() {
        val entities = DocumentEntities(
            issuer = "Administracja Domow Miejskich Sp z o o Oddzial Polnocny",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.HOUSING_FEES, entities, confidence)

        assertTrue("Type label lost: $name", name.endsWith(" \u00B7 " + DocumentTypeNames.forLanguage(DocumentType.HOUSING_FEES, "pl")))
        assertTrue("Issuer not a word prefix: $name", name.startsWith("Administracja Domow"))
        assertTrue("Over limit: $name", name.codePointCount(0, name.length) <= 50)
    }

    @Test
    fun `shortened issuer should not end on a connector in german polish or english`() {
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)
        val cases = listOf(
            Triple("Nordwind Stadtwerke Versorgung und Entsorgung GmbH", "de", "Nordwind Stadtwerke Versorgung · Rechnung"),
            Triple("Nordwind Stadtwerke Gesellschaft für Energieversorgung", "de", "Nordwind Stadtwerke Gesellschaft · Rechnung"),
            Triple("Zaklad Wodociagow Miejskich i Kanalizacji Spolka", "pl", "Zaklad Wodociagow Miejskich · Faktura"),
            Triple("Northern Regional Water Supply and Wastewater Ltd", "en", "Northern Regional Water Supply · Invoice"),
            Triple("Northern Regional Water Supply & Wastewater Ltd", "en", "Northern Regional Water Supply · Invoice")
        )

        cases.forEach { (issuer, language, expected) ->
            val entities = DocumentEntities(issuer = issuer, language = language)
            assertEquals(expected, generator.generate(DocumentType.INVOICE, entities, confidence))
        }
    }

    @Test
    fun `issuer that fits keeps its inner connector`() {
        val entities = DocumentEntities(issuer = "Stadtwerke Nord und Ost", language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Stadtwerke Nord und Ost · Rechnung", name)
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

        val name = generator.generate(DocumentType.TAX, entities, confidence)

        assertEquals("ING · FATCA CRS Self-certification", name)
    }

    @Test
    fun `should use polish type label for polish document names`() {
        val entities = DocumentEntities(
            issuer = "InterRisk",
            date = "2021-08-24",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence)

        assertEquals("InterRisk · Ubezpieczenie", name)
    }

    @Test
    fun `should use german type label for german document names`() {
        val entities = DocumentEntities(
            issuer = "Vodafone",
            date = "2026-07-21",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Vodafone · Rechnung", name)
    }

    @Test
    fun `should omit a type label already present as an issuer word`() {
        val entities = DocumentEntities(
            issuer = "Agentur fur Arbeit",
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Agentur fur Arbeit", name)
    }

    @Test
    fun `should keep a type label that is not an issuer word`() {
        val entities = DocumentEntities(
            issuer = "Finanzamt",
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence)

        assertEquals("Finanzamt · Steuer", name)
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

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Agentur fur Arbeit · Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should not substitute import date for a recurring name without a document date`() {
        val entities = DocumentEntities(issuer = "Apple")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Apple · Invoice", name)
    }

    @Test
    fun `should not add an import date to a one-off name without a title`() {
        val entities = DocumentEntities(issuer = "Agentur fur Arbeit", language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Agentur fur Arbeit", name)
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
            nameLanguage = "pl"
        )

        assertEquals("Vodafone · Faktura", name)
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

            val name = generator.generate(DocumentType.TAX, entities, confidence)

            assertEquals("Failed for $fragment", "ING · Tax", name)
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

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence)

        assertEquals("InterRisk · Ubezpieczenie", name)
    }

    @Test
    fun `should omit an oversized segment instead of truncating it`() {
        val longIssuer = "Issuer".repeat(13)
        val entities = DocumentEntities(
            issuer = longIssuer,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Invoice", name)
    }

    @Test
    fun `should never add the document date to a recurring name`() {
        val entities = DocumentEntities(issuer = "Vodafone", date = "2026-07-21", language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        listOf(0.9f, 0.55f).forEach { overall ->
            val name = generator.generate(
                DocumentType.INVOICE,
                entities,
                confidence.copy(overall = overall)
            )

            assertFalse("Dated name for $overall: $name", name.contains("2026"))
        }
    }

    @Test
    fun `should count the name limit in code points, not UTF-16 units`() {
        // 22 supplementary letters: 22 code points but 44 UTF-16 units.
        val issuer = "\uD801\uDC00".repeat(22)
        val entities = DocumentEntities(issuer = issuer, language = "en")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertTrue("Issuer dropped: $name", name.startsWith(issuer))
        assertTrue("Over limit: $name", name.codePointCount(0, name.length) <= 50)
    }

    @Test
    fun `should compose decomposed diacritics instead of stripping them`() {
        val composed = "Biuro Obs\u0142ugi Nieruchomo\u015Bci"
        val decomposed = Normalizer.normalize(composed, Normalizer.Form.NFD)
        val entities = DocumentEntities(issuer = decomposed, language = "en")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertEquals("$composed \u00B7 Receipt", name)
    }

    @Test
    fun `should fall back to Scan when the only segment is oversized`() {
        val entities = DocumentEntities(documentTitle = "Title".repeat(11))
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.OTHER, entities, confidence)

        assertEquals("Scan", name)
    }

}
