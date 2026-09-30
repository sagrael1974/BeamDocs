package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentTypeEvidencePolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Title phrases that let a bank statement, a transfer confirmation or a numbered invoice reach the
 * type confidence a new folder needs (OCR naming quality plan, missing-folder measurement
 * 2026-09-29). Before them each of these documents scored on one type word and stayed below 0.4.
 */
class DocumentTypeFolderPhrasesTest {

    private val cleaner = TextCleaner()
    private val classifier = DocumentTypeClassifier()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(classifier, DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun `bank statement titles in Polish, Spanish and Portuguese are detected`() {
        listOf(
            "Wyciąg z rachunku" to "Numer rachunku: PL00 0000 0000 0000 0000 0000 0000",
            "Extracto de cuenta" to "IBAN: ES00 0000 0000 0000 0000 0000",
            "Extrato de conta" to "IBAN: PT00 0000 0000 0000 0000 0000 0"
        ).forEach { (title, account) ->
            assertDetected(DocumentType.BANK, "Corvane Bank\n$title\nAnna Testowska\nul. Klonowa 12\n$account\n2026-03-14")
        }
    }

    @Test
    fun `transfer confirmation titles in seven languages are detected`() {
        listOf(
            "Transfer confirmation", "Potwierdzenie przelewu", "Justificante de transferencia",
            "Confirmation de virement", "Conferma di bonifico", "Comprovativo de transferência",
            "Bevestiging overboeking"
        ).forEach { title ->
            assertDetected(DocumentType.BANK, "Corvane Bank\n$title\nIBAN: XX00 0000 0000 0000\nEUR 1.284,50\n2026-03-14")
        }
    }

    /**
     * German `rechnung` weighs 2, not 3, so the title phrase alone stays at 0.63; a German invoice
     * reaches detection with one more `Rechnung...` line, here the recipient label of the smoke template.
     */
    /**
     * The phrases are bank anchors too: without them the evidence pack failed, the strength fell to
     * LOW and no type or folder was offered, however high the confidence.
     */
    @Test
    fun `bank statement and transfer titles offer the bank type with folder confidence`() {
        listOf(
            "Wyciąg z rachunku", "Extracto de cuenta", "Extrato de conta",
            "Transfer confirmation", "Potwierdzenie przelewu", "Justificante de transferencia",
            "Confirmation de virement", "Conferma di bonifico", "Comprovativo de transferência",
            "Bevestiging overboeking"
        ).forEach { title ->
            val text = cleaner.cleanToDocumentText("Corvane Bank\n$title\nIBAN: ES00 0000 0000 0000 0000 0000\n2026-03-14")
            val candidates = candidateExtractor.extract(text, entityReader.read(text).entities)
            val analysis = understandingEngine.understand(candidateSet = candidates, nameLanguage = "en").analysis
            assertTrue("pack for $title", DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidates.selected))
            assertTrue("$title strength ${analysis.recognitionStrength}", analysis.recognitionStrength != SuggestionStrength.LOW)
            assertEquals(title, "bank", analysis.recognitionSuggestedType?.categoryKey)
            assertTrue("$title overall ${analysis.confidence.overall}", RecognitionThresholds.isDetected(analysis.confidence.overall))
        }
    }

    @Test
    fun `numbered invoice titles outside English and Polish are detected`() {
        listOf(
            "Rechnung Nr. RE/12/2026" to "Rechnungsempfänger:",
            "Facture n° FA/12/2026" to "Client :",
            "Factura n.º FV/12/2026" to "Cliente:",
            "Fattura n. FT/12/2026" to "Cliente:",
            "Fatura n.º FT/12/2026" to "Cliente:",
            "Factuur nr. FN/12/2026" to "Klant:"
        ).forEach { (title, recipient) ->
            assertDetected(DocumentType.INVOICE, "Kestrel Media\n$title\n14/03/2026\n$recipient\nLucía Ferrande\nCalle del Olmo 12\nEUR 1.284,50")
        }
    }

    /**
     * An invoice pack needs a second signal group besides the anchor. Without a tax identifier these
     * invoices had only their total, written currency code first, which the entity reader missed:
     * the pack failed, the strength fell to LOW and no type or folder was offered.
     */
    @Test
    fun `numbered invoices with a code-first total offer the invoice type with folder confidence`() {
        listOf(
            Triple("Rechnung Nr. RE/12/2026", "Rechnungsempfänger:", "Gesamtbetrag: EUR 1.284,50"),
            Triple("Facture n° FA/12/2026", "Client :", "Montant à payer : EUR 1 284,50"),
            Triple("Factura n.º FV/12/2026", "Cliente:", "Total a pagar: EUR 1.284,50"),
            Triple("Fattura n. FT/12/2026", "Cliente:", "Totale da pagare: EUR 1.284,50"),
            Triple("Fatura n.º FT/12/2026", "Cliente:", "Total a pagar: EUR 1.284,50"),
            Triple("Factuur nr. FN/12/2026", "Klant:", "Te betalen: EUR 1.284,50")
        ).forEach { (title, recipient, total) ->
            val text = cleaner.cleanToDocumentText("Kestrel Media\n$title\n14/03/2026\n$recipient\nLucía Ferrande\nCalle del Olmo 12\n$total")
            val candidates = candidateExtractor.extract(text, entityReader.read(text).entities)
            val analysis = understandingEngine.understand(candidateSet = candidates, nameLanguage = "en").analysis
            assertTrue("pack for $title", DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidates.selected))
            assertTrue("$title strength ${analysis.recognitionStrength}", analysis.recognitionStrength != SuggestionStrength.LOW)
            assertEquals(title, "invoice", analysis.recognitionSuggestedType?.categoryKey)
            assertTrue("$title overall ${analysis.confidence.overall}", RecognitionThresholds.isDetected(analysis.confidence.overall))
        }
    }

    /**
     * A municipal tax decision names its tax once, in the subject line under the title. One generic
     * tax word scored 3 and is no tax anchor, so the type stayed LOW; the Polish genitive `podatku`
     * did not even match `podatek`. The property tax by name is both the score and the anchor.
     */
    @Test
    fun `property tax decisions in eight languages offer the tax type with folder confidence`() {
        listOf(
            Triple("MAYOR OF THE CITY OF KORVANO", "D E C I S I O N\nON THE ASSESSMENT OF PROPERTY TAX", "dated 2026-01-04"),
            Triple("PREZYDENT MIASTA KORVANO", "D E C Y Z J A\nW SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI", "z dnia 2026-01-04"),
            Triple("BÜRGERMEISTER DER STADT KORVANO", "B E S C H E I D\nÜBER DIE FESTSETZUNG DER GRUNDSTEUER", "vom 2026-01-04"),
            Triple("ALCALDE DE LA CIUDAD DE KORVANO", "R E S O L U C I Ó N\nSOBRE EL IMPUESTO DE BIENES INMUEBLES", "de 2026-01-04"),
            Triple("MAIRE DE LA VILLE DE KORVANO", "D É C I S I O N\nRELATIVE À LA TAXE FONCIÈRE", "du 2026-01-04"),
            Triple("SINDACO DELLA CITTÀ DI KORVANO", "P R O V V E D I M E N T O\nIN MATERIA DI IMPOSTA MUNICIPALE SUGLI IMMOBILI", "del 2026-01-04"),
            Triple("PRESIDENTE DA CÂMARA MUNICIPAL DE KORVANO", "D E C I S Ã O\nSOBRE O IMPOSTO MUNICIPAL SOBRE IMÓVEIS", "de 2026-01-04"),
            Triple("BURGEMEESTER VAN DE GEMEENTE KORVANO", "B E S C H I K K I N G\nOVER DE ONROERENDEZAAKBELASTING", "van 2026-01-04")
        ).forEach { (authority, title, date) ->
            val text = cleaner.cleanToDocumentText(
                "$authority\nRef: FN.3120.4471.2026\nAnna Testowska, ul. Klonowa 12\n$title\n$date\nArt. 21"
            )
            val candidates = candidateExtractor.extract(text, entityReader.read(text).entities)
            val analysis = understandingEngine.understand(candidateSet = candidates, nameLanguage = "en").analysis
            assertTrue("pack for $title", DocumentTypeEvidencePolicy.hasMinimumEvidencePack(candidates.selected))
            assertTrue("$title strength ${analysis.recognitionStrength}", analysis.recognitionStrength != SuggestionStrength.LOW)
            assertEquals(title, "tax", analysis.recognitionSuggestedType?.categoryKey)
            assertTrue("$title overall ${analysis.confidence.overall}", RecognitionThresholds.isDetected(analysis.confidence.overall))
        }
    }

    @Test
    fun `the tax amount lines of an invoice are no tax evidence`() {
        val result = classifier.classify(
            cleaner.clean(
                "Faktura VAT nr FV/12/2026\nSprzedawca: Kestrel Media\nNIP: 1234567890\nStawka podatku VAT 23%\n" +
                    "Kwota podatku: 240,19 PLN\nDo zapłaty: 1 284,50 PLN"
            )
        )
        assertEquals("evidence=${result.evidenceSummary()}", DocumentType.INVOICE, result.type)
        assertTrue("no tax evidence, evidence=${result.evidenceSummary()}", result.evidence.none { it.documentType == DocumentType.TAX })
    }

    @Test
    fun `a housing fee notice that lists property tax as one position stays a detected housing notice`() {
        assertDetected(
            DocumentType.HOUSING_FEES,
            """
                Administracja Domów Korvano
                Zawiadomienie o wysokości opłat
                Czynsz 420,00
                Fundusz remontowy 120,00
                Zimna woda 86,40
                Podatek od nieruchomości 12,30
                Ogółem opłaty 638,70
            """.trimIndent()
        )
    }

    @Test
    fun `a transfer named only as an invoice payment method stays an invoice`() {
        listOf(
            "Faktura VAT nr FV/12/2026\nSprzedawca: Kestrel Media\nForma płatności: przelew\nNIP: 1234567890\nDo zapłaty: 1 284,50 PLN",
            "Facture n° FA/12/2026\nKestrel Media\nMode de paiement : virement\nTVA 20 %\nTotal : 1 284,50 EUR",
            "Fattura n. FT/12/2026\nKestrel Media\nPagamento: bonifico bancario\nPartita IVA 00000000000\nTotale: 1.284,50 EUR"
        ).forEach { text ->
            val result = classifier.classify(cleaner.clean(text))
            assertEquals("text=$text evidence=${result.evidenceSummary()}", DocumentType.INVOICE, result.type)
            assertTrue("no bank evidence, evidence=${result.evidenceSummary()}", result.evidence.none { it.documentType == DocumentType.BANK })
        }
    }

    @Test
    fun `a statement that lists one invoice payment stays a detected bank statement`() {
        assertDetected(
            DocumentType.BANK,
            """
                Corvane Bank
                Extracto de cuenta
                IBAN: ES00 0000 0000 0000 0000 0000
                Periodo: 01/03/2026 - 31/03/2026
                Pago factura n.º FV/12/2026 -1.284,50
                Nómina marzo +2.100,00
                Saldo final 3.420,10
            """.trimIndent()
        )
    }

    private fun assertDetected(type: DocumentType, text: String) {
        val result = classifier.classify(cleaner.clean(text))
        assertEquals("text=$text evidence=${result.evidenceSummary()}", type, result.type)
        assertTrue(
            "confidence ${result.confidence} below detected, evidence=${result.evidenceSummary()}",
            RecognitionThresholds.isDetected(result.confidence)
        )
    }
}
