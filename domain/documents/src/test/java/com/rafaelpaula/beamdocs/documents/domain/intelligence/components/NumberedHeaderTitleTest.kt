package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan R3a: a header that closes with its document number is a title candidate without the
 * number. The number never reaches a name, a generic label stays generic, and a designation, a
 * field or a person's name gains nothing from the cut.
 */
class NumberedHeaderTitleTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val cleaner = TextCleaner()
    private val header = HeaderPageFixture()

    @Test
    fun `a concrete header with a marked number is the title without the number`() {
        val result = extract("Kestrel Media Sp. z o.o.", "Faktura korygująca nr KOR/27/2026", "Data wystawienia: 2026-03-14")

        assertEquals("Faktura korygująca", result.title)
    }

    @Test
    fun `a concrete header with a labelled reference is the title without it`() {
        val result = extract(
            "Stadtverwaltung Korvano",
            "Änderungsbescheid zur Kundennummer 204815937K",
            "Hiermit wird die Entscheidung geändert."
        )

        assertEquals("Änderungsbescheid", result.title)
    }

    @Test
    fun `a generic label with a number stays a generic header`() {
        listOf("Faktura VAT nr FV/12/2026", "Rechnung Nr. 2026-17", "Invoice number 1234567", "Umowa nr 5/2026").forEach { line ->
            val result = extract("Kestrel Media", line)

            assertNull(line, result.title)
            assertTrue(line, TitleBlockReason.GENERIC_HEADER in result.candidates.single().blocks)
        }
    }

    @Test
    fun `a designation with a digit keeps its field refusal`() {
        listOf(
            "Deklaracja PIT-37",
            "Umowa B2B 2026",
            "Rozliczenie 2025",
            "Wyciąg 01/2026",
            "Rechnungsnummer 123456789",
            "Änderungsbescheid A123456789"
        )
            .forEach { line ->
                val result = extract("Aquaro", line)

                assertNull(line, result.title)
                assertTrue(line, TitleBlockReason.FIELD_VALUE in result.candidates.single().blocks)
            }
    }

    @Test
    fun `a period line under a title does not compete with it`() {
        val result = extract("Aquaro", "Rozliczenie mediów", "Okres rozliczeniowy 2025", "Anna Testowska")

        assertEquals("Rozliczenie mediów", result.title)
    }

    @Test
    fun `a numbered line under an admitted title is a reference and does not compete`() {
        val result = extract("Bank Lunaro", "Wyciąg z rachunku", "Saldo końcowe", "Faktura korygująca nr KOR/27/2026")

        assertEquals("Wyciąg z rachunku", result.title)
        assertTrue(TitleBlockReason.BODY_ONLY in result.candidates.last().blocks)
    }

    @Test
    fun `a loose reference word does not mark a number to cut`() {
        val text = javaClass.classLoader!!.getResource("document_intelligence/es_bank_noise.txt")!!.readText()
        val result = extractor.extract(cleaner.cleanToDocumentText(text))

        assertEquals("Extracto bancario", result.title)
        assertTrue(TitleBlockReason.FIELD_VALUE in result.candidates.last().blocks)
    }

    @Test
    fun `the digits of a cut number are not a table row`() {
        val result = extract("Aquaro", "Umowa najmu nr 1234/56/AB")

        assertEquals("Umowa najmu", result.title)
    }

    @Test
    fun `a numbered header after a recipient label is still refused`() {
        val result = extract("Kestrel Media", "Nabywca", "Faktura korygująca nr KOR/27/2026")

        assertNull(result.title)
        assertEquals(setOf(TitleBlockReason.RECIPIENT_CONTEXT), result.candidates.single().blocks)
    }

    @Test
    fun `the shown name is the header without its number`() {
        val shown = header.shownName(
            listOf(
                header.body("Kestrel Media Sp. z o.o.", 0),
                header.big("Faktura korygująca nr KOR/27/2026", 1),
                header.body("Data wystawienia 14.03.2026", 2)
            )
        )

        assertEquals("Faktura korygująca", shown)
    }

    /**
     * Every name form written with capitals or an initial. A name written in lowercase
     * (`anna testowska`, `ANNA testowska`) is not told from a qualifier; the same line without a
     * number is a title today, so the cut adds no case there (plan R3a, open privacy finding).
     */
    @Test
    fun `a person named in a numbered header is never shown`() {
        val layouts = listOf<(String) -> String>(
            { name -> "Zaświadczenie dla $name nr 12/2026" },
            { name -> "Rechnung für $name Nr. 4711" },
            { name -> "Umowa $name Kundennummer 123456789" },
            { name -> "$name Umowa nr 17/2026" }
        )
        val names = HeaderPersonNames.all.filter { name -> name.split(' ').count { it.first().isUpperCase() } > 1 }
        assertEquals(13, names.size)
        val leaks = layouts.flatMapIndexed { layout, line ->
            names.mapIndexedNotNull { index, name ->
                val shown = header.shownName(listOf(header.big(line(name), 0), notes(1))) ?: return@mapIndexedNotNull null
                val surname = name.split(' ').filter { it.length > 2 }.last()
                "layout=$layout name=$index".takeIf { key(shown).contains(key(surname)) }
            }
        }

        assertEquals(emptyList<String>(), leaks)
    }

    @Test
    fun `the numbered smoke templates name their header without the number as text`() {
        ImageSmokeRevisionTemplates.numberedHeaderTemplates.forEach { template ->
            val result = extractor.extract(cleaner.cleanToDocumentText(template.fixture.text))

            assertEquals(template.id, template.fixture.title, result.title)
        }
    }

    @Test
    fun `no digit of a cut number reaches a candidate`() {
        val result = extract("Aquaro", "Umowa najmu nr 1234/56/AB", "Kontoauszug #4711", "Steuerbescheid Nr.12")

        assertFalse(result.candidates.filter { it.isAdmitted }.any { candidate -> candidate.text.any(Char::isDigit) })
    }

    private fun notes(index: Int): OcrTextLine = header.body("Notatki z projektu", index)

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    private fun extract(vararg lines: String): TitleExtraction =
        extractor.extract(cleaner.cleanToDocumentText(lines.joinToString("\n")))
}
