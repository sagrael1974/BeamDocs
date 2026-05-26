package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCandidateExtractorTest {

    private val textCleaner = TextCleaner()
    private val extractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )

    @Test
    fun `should select postal authorization as official letter candidate`() {
        val result = extractor.extract(cleanFixture("pl_postal_authorization.txt"))

        assertEquals(DocumentType.OFFICIAL_LETTER, result.selected.type)
        assertTrue(result.selected.isSelected)
        assertTrue(result.candidates.any { it.type == DocumentType.OFFICIAL_LETTER })
        assertEquals("Poczta Polska", result.selected.entities.issuer)
        assertEquals("Pelnomocnictwo pocztowe", result.selected.entities.documentTitle)
    }

    @Test
    fun `should keep debt registry notice above generic bank candidate`() {
        val result = extractor.extract(cleanFixture("pl_debt_registry_notice.txt"))

        assertEquals(DocumentType.OFFICIAL_LETTER, result.selected.type)
        assertEquals("BIG InfoMonitor", result.selected.entities.issuer)
        assertEquals(
            "Powiadomienie o wpisaniu do rejestru dluznikow",
            result.selected.entities.documentTitle
        )

        val bankCandidate = result.candidates.firstOrNull { it.type == DocumentType.BANK }
        assertNotNull("Debt notice should retain bank as an alternate candidate", bankCandidate)
        assertTrue(
            "Bank alternate candidate should carry context penalties",
            bankCandidate!!.penalties.isNotEmpty()
        )
    }

    @Test
    fun `should select BNP disposition as bank candidate`() {
        val result = extractor.extract(cleanFixture("bnp_death_disposition.txt"))

        assertEquals(DocumentType.BANK, result.selected.type)
        assertTrue(result.selected.isSelected)
        assertEquals("Dyspozycja wkladow na wypadek smierci", result.selected.entities.documentTitle)
        assertTrue(
            "Selected candidate should carry bank evidence",
            result.selected.evidence.any { it.documentType == DocumentType.BANK }
        )
    }

    private fun cleanFixture(name: String) =
        textCleaner.cleanToDocumentText(readFixture(name))

    private fun readFixture(name: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("document_intelligence/$name")
        assertNotNull("Fixture not found: $name", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }
}
