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
    fun `should name a high confidence invoice after its issuer without a category`() {
        val entities = DocumentEntities(
            issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14",
            documentNumber = "FV-123"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0.9f, 0f)
        
        val name = generator.generate(DocumentType.INVOICE, entities, confidence)
        assertEquals("Apple", name)
    }

    @Test
    fun `private naming should not include document number`() {
        val entities = DocumentEntities(
            issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER,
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

        assertEquals("Apple", name)
    }

    @Test
    fun `detailed naming should append shortened validated document number`() {
        val entities = DocumentEntities(
            issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER,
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

        assertEquals("Apple · #000123", name)
    }

    @Test
    fun `detailed naming should not append low confidence document number`() {
        val entities = DocumentEntities(
            issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER,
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

        assertEquals("Apple", name)
    }

    @Test
    fun `detailed naming should not append account-like document number`() {
        val entities = DocumentEntities(
            issuer = "ING", issuerConfidence = CONFIDENT_ISSUER,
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

        assertEquals("ING", name)
    }

    @Test
    fun `detailed naming should not append amount-like document number`() {
        val entities = DocumentEntities(
            issuer = "Shop", issuerConfidence = CONFIDENT_ISSUER,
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

        assertEquals("Shop", name)
    }

    @Test
    fun `private naming should not include receipt amount`() {
        val entities = DocumentEntities(
            issuer = "Shop", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14",
            amount = "999.00 EUR"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0.9f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertEquals("Shop", name)
    }

    @Test
    fun `private naming should drop person-like issuer`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        assertEquals("Medical", name)
    }

    @Test
    fun `decision records suppressed private fields without leaking them to metrics snapshot`() {
        val entities = DocumentEntities(
            issuer = "Anna Kowalska", issuerConfidence = CONFIDENT_ISSUER,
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
            issuer = "ING", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "IBAN DE12 5001 0517 5433 5989 49", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("ING", name)
    }

    @Test
    fun `should suggest nothing for low confidence instead of Scan`() {
        val entities = DocumentEntities(date = "2026-05-14")
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)
        
        val name = generator.generate(DocumentType.OTHER, entities, confidence)
        assertEquals(null, name)
    }

    @Test
    fun `should use official form title instead of generic document for medium confidence`() {
        val entities = DocumentEntities(
            documentTitle = "Pelnomocnictwo pocztowe", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should not add an import date to a medium confidence official letter without a title`() {
        val entities = DocumentEntities(issuer = "Poczta Polska", issuerConfidence = CONFIDENT_ISSUER)
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Poczta Polska", name)
    }

    @Test
    fun `should prefer a concrete official form title over the issuer`() {
        val entities = DocumentEntities(
            issuer = "Poczta Polska", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Pelnomocnictwo pocztowe", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-26"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.8f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.OFFICIAL_LETTER, entities, confidence)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should remove trailing polish company suffix from the issuer`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING", name)
    }

    @Test
    fun `should remove complete polish company suffix from the issuer`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING", name)
    }

    @Test
    fun `should not append generic reference to medical name`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP. Z O.O.", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14",
            documentNumber = "umowyz"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.7f, 0f, 0f)

        val name = generator.generate(DocumentType.MEDICAL, entities, confidence)

        // Since slice 3 of the OCR naming quality plan a medical document never renders its issuer.
        assertEquals("Medical", name)
    }

    @Test
    fun `should remove noisy polish company suffix with OCR zero`() {
        val entities = DocumentEntities(
            issuer = "GRUPA PANDA MED HOLDING SP . z O 0.", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-06.14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("GRUPA PANDA MED HOLDING", name)
    }

    @Test
    fun `should use bank document title when available`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Dyspozycja na wypadek smierci", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("Dyspozycja na wypadek smierci", name)
    }

    @Test
    fun `should normalize noisy ING issuer variants`() {
        val entities = DocumentEntities(
            issuer = "ING-DiRo AG 60628 Fronkfurt orn Main", issuerConfidence = CONFIDENT_ISSUER,
            date = "2023-11-06"
        )
        val confidence = ConfidenceBreakdown(0.55f, 0.7f, 0.8f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("ING", name)
    }

    @Test
    fun `should fall back to the issuer when a title does not fit`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Dyspozycja wkladow na wypadek smierci posiadacza rachunku", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("BNP PARIBAS", name)
    }

    @Test
    fun `should keep a fitting title whole instead of combining it with the issuer`() {
        val entities = DocumentEntities(
            issuer = "BNP PARIBAS BANK POLSKA S.A.", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Dyspozycja wkladow na wypadek smierci", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-10"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.BANK, entities, confidence)

        assertEquals("Dyspozycja wkladow na wypadek smierci", name)
    }

    @Test
    fun `should shorten a long issuer by whole words`() {
        val entities = DocumentEntities(
            issuer = "Administracja Domow Miejskich Sp z o o Oddzial Polnocny", issuerConfidence = CONFIDENT_ISSUER,
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.HOUSING_FEES, entities, confidence)

        requireNotNull(name)
        assertFalse("Type label appended: $name", name.contains("\u00B7"))
        assertTrue("Issuer not a word prefix: $name", name.startsWith("Administracja Domow"))
        assertTrue("Over limit: $name", name.codePointCount(0, name.length) <= 50)
    }

    @Test
    fun `shortened issuer should not end on a connector in german polish or english`() {
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)
        val cases = listOf(
            Triple("Nordwind Stadtwerke Versorgung und Entsorgungsbetriebe", "de", "Nordwind Stadtwerke Versorgung"),
            Triple("Nordwind Stadtwerke Gesellschaft für Energieversorgung", "de", "Nordwind Stadtwerke Gesellschaft"),
            Triple("Przedsiebiorstwo Wodociagow Miejskich i Kanalizacji", "pl", "Przedsiebiorstwo Wodociagow Miejskich"),
            Triple("Northern Regional Water Supply Services and Wastewater", "en", "Northern Regional Water Supply Services"),
            Triple("Nordwind Stadtwerke Versorgung und Entsorgung GmbH", "de", "Nordwind Stadtwerke Versorgung und Entsorgung GmbH")
        )

        cases.forEach { (issuer, language, expected) ->
            val entities = DocumentEntities(issuer = issuer, issuerConfidence = CONFIDENT_ISSUER, language = language)
            assertEquals(expected, generator.generate(DocumentType.INVOICE, entities, confidence))
        }
    }

    @Test
    fun `issuer that fits keeps its inner connector`() {
        val entities = DocumentEntities(issuer = "Stadtwerke Nord und Ost", issuerConfidence = CONFIDENT_ISSUER, language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Stadtwerke Nord und Ost", name)
    }

    @Test
    fun `should use FATCA CRS title for tax self certification names`() {
        val entities = DocumentEntities(
            issuer = "ING-DiBo AG", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "FATCA CRS Self-certification", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2003-05-31",
            documentNumber = "GBFCFE403"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence)

        assertEquals("FATCA CRS Self-certification", name)
    }

    @Test
    fun `should use the issuer for a polish insurance document`() {
        val entities = DocumentEntities(
            issuer = "InterRisk", issuerConfidence = CONFIDENT_ISSUER,
            date = "2021-08-24",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence)

        assertEquals("InterRisk", name)
    }

    @Test
    fun `should use the issuer for a german invoice`() {
        val entities = DocumentEntities(
            issuer = "Vodafone", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-07-21",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Vodafone", name)
    }

    @Test
    fun `should keep an issuer that contains a type word`() {
        val entities = DocumentEntities(
            issuer = "Agentur fur Arbeit", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Agentur fur Arbeit", name)
    }

    @Test
    fun `should not append a type label to the issuer`() {
        val entities = DocumentEntities(
            issuer = "Finanzamt", issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.TAX, entities, confidence)

        assertEquals("Finanzamt", name)
    }

    @Test
    fun `should use a one-off title without the issuer or document date`() {
        val entities = DocumentEntities(
            issuer = "Agentur fur Arbeit", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Pelnomocnictwo pocztowe", documentTitleConfidence = CONFIDENT_TITLE,
            date = "2026-05-14",
            language = "de"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Pelnomocnictwo pocztowe", name)
    }

    @Test
    fun `should not substitute import date for a recurring name without a document date`() {
        val entities = DocumentEntities(issuer = "Apple", issuerConfidence = CONFIDENT_ISSUER)
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Apple", name)
    }

    @Test
    fun `should not add an import date to a one-off name without a title`() {
        val entities = DocumentEntities(issuer = "Agentur fur Arbeit", issuerConfidence = CONFIDENT_ISSUER, language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.WORK, entities, confidence)

        assertEquals("Agentur fur Arbeit", name)
    }

    @Test
    fun `should keep a concrete title in its source language`() {
        val entities = DocumentEntities(
            issuer = "Vodafone", issuerConfidence = CONFIDENT_ISSUER,
            documentTitle = "Rechnung Juli", documentTitleConfidence = CONFIDENT_TITLE,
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

        assertEquals("Rechnung Juli", name)
        assertEquals("Rechnung Juli", entities.documentTitle)
        assertEquals("de", entities.language)
    }

    @Test
    fun `should not append OCR word fragments without a valid document number format`() {
        listOf("ered", "erred", "tionality").forEach { fragment ->
            val entities = DocumentEntities(
                issuer = "ING", issuerConfidence = CONFIDENT_ISSUER,
                date = "2003-05-31",
                documentNumber = fragment
            )
            val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

            val name = generator.generate(DocumentType.TAX, entities, confidence)

            assertEquals("Failed for $fragment", "ING", name)
        }
    }

    @Test
    fun `should not append insurance series label as document number`() {
        val entities = DocumentEntities(
            issuer = "InterRisk", issuerConfidence = CONFIDENT_ISSUER,
            date = "2021-08-24",
            documentNumber = "seria",
            language = "pl"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.8f, 0.3f, 0f)

        val name = generator.generate(DocumentType.INSURANCE, entities, confidence)

        assertEquals("InterRisk", name)
    }

    @Test
    fun `should fall back to the type label when the issuer is a single oversized word`() {
        val longIssuer = "Issuer".repeat(13)
        val entities = DocumentEntities(
            issuer = longIssuer, issuerConfidence = CONFIDENT_ISSUER,
            date = "2026-05-14"
        )
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.INVOICE, entities, confidence)

        assertEquals("Invoice", name)
    }

    @Test
    fun `should never add the document date to a recurring name`() {
        val entities = DocumentEntities(issuer = "Vodafone", issuerConfidence = CONFIDENT_ISSUER, date = "2026-07-21", language = "de")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f)

        listOf(0.9f, 0.55f).forEach { overall ->
            val name = generator.generate(
                DocumentType.INVOICE,
                entities,
                confidence.copy(overall = overall)
            )

            assertFalse("Dated name for $overall: $name", name.orEmpty().contains("2026"))
        }
    }

    @Test
    fun `should count the name limit in code points, not UTF-16 units`() {
        // 22 supplementary letters: 22 code points but 44 UTF-16 units.
        val issuer = "\uD801\uDC00".repeat(22)
        val entities = DocumentEntities(issuer = issuer, issuerConfidence = CONFIDENT_ISSUER, language = "en")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertEquals(issuer, name)
    }

    @Test
    fun `should compose decomposed diacritics instead of stripping them`() {
        val composed = "Biuro Obs\u0142ugi Nieruchomo\u015Bci"
        val decomposed = Normalizer.normalize(composed, Normalizer.Form.NFD)
        val entities = DocumentEntities(issuer = decomposed, issuerConfidence = CONFIDENT_ISSUER, language = "en")
        val confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.RECEIPT, entities, confidence)

        assertEquals(composed, name)
    }

    @Test
    fun `should suggest nothing when the only candidate is oversized`() {
        val entities = DocumentEntities(documentTitle = "Title".repeat(11), documentTitleConfidence = CONFIDENT_TITLE)
        val confidence = ConfidenceBreakdown(0.1f, 0f, 0f, 0f, 0f, 0f)

        val name = generator.generate(DocumentType.OTHER, entities, confidence)

        assertEquals(null, name)
    }

}
