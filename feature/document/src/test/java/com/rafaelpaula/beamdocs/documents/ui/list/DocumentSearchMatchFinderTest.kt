package com.rafaelpaula.beamdocs.documents.ui.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-AC1 positions and P5-AC2 line rules of [DocumentSearchMatchFinder]. Synthetic text only. */
class DocumentSearchMatchFinderTest {

    // P5-AC1: positions, compared as offsets in the normalised whole text.

    @Test
    fun `upper case text matches at its original positions`() {
        assertEquals(listOf(DocumentSearchRange(0, 7)), positions("FAKTURA Nr 12", "faktura"))
    }

    @Test
    fun `greek sigma lowers by its context as the whole text does`() {
        assertEquals(listOf(DocumentSearchRange(0, 4)), positions("ΟΔΟΣ ΣΟΦΟΣ", "οδος"))
        assertEquals(listOf(DocumentSearchRange(5, 10)), positions("ΟΔΟΣ ΣΟΦΟΣ", "σοφος"))
        assertEquals(listOf(DocumentSearchRange(5, 7)), positions("ΟΔΟΣ ΣΟΦΟΣ", "σο"))
    }

    @Test
    fun `composed and decomposed diacritics highlight the whole original letters`() {
        assertEquals(listOf(DocumentSearchRange(0, 4)), positions("Żółć", "zolc"))
        val decomposed = "Z\u0307o\u0301łc\u0301 x"
        assertEquals(listOf(DocumentSearchRange(0, 7)), positions(decomposed, "zolc"))
        assertEquals(listOf(DocumentSearchRange(0, 4)), positions(decomposed, "zo"))
    }

    @Test
    fun `l matches the letter with a stroke`() {
        assertEquals(listOf(DocumentSearchRange(0, 1)), positions("Łódź", "l"))
        assertEquals(listOf(DocumentSearchRange(0, 4)), positions("Łódź", "lodz"))
    }

    @Test
    fun `characters that grow when lowered or decomposed map back to one character`() {
        assertEquals(listOf(DocumentSearchRange(0, 3)), positions("İstanbul", "ist"))
        assertEquals(listOf(DocumentSearchRange(1, 2)), positions("가한국", DocumentSearchMatcher.normalize("한")))
    }

    @Test
    fun `surrogate pairs are never split`() {
        assertEquals(
            listOf(DocumentSearchRange(1, 3), DocumentSearchRange(5, 7)),
            positions("a\uD83D\uDE00b \uD83D\uDE00", "\uD83D\uDE00")
        )
    }

    @Test
    fun `overlapping occurrences are all found and merged into one highlight`() {
        val index = NormalizedTextIndex.of("aaaa")!!
        assertEquals(listOf(0, 1, 2), index.normalizedOffsets("aa"))
        assertEquals(listOf(DocumentSearchRange(0, 4)), DocumentSearchMatchFinder.mergedRanges(index.occurrences("aa")))
    }

    @Test
    fun `matches at the start and at the end, and after leading spaces`() {
        assertEquals(listOf(DocumentSearchRange(0, 3)), positions("kaucja", "kau"))
        assertEquals(listOf(DocumentSearchRange(3, 6)), positions("kaucja", "cja"))
        assertEquals(listOf(DocumentSearchRange(3, 8)), positions("  \nUmowa ", "umowa"))
    }

    @Test
    fun `text that starts or ends with a no-break or ideographic space still shows its line`() {
        // The matcher trims with Kotlin's trim (Char.isWhitespace): the index must trim the same characters.
        assertEquals(listOf(DocumentSearchRange(1, 7)), positions("\u00A0Kaucja zwrotna\u00A0", "kaucja"))
        assertEquals(listOf(DocumentSearchRange(1, 7)), positions("\u3000Kaucja\u2028", "kaucja"))
        assertNotNull(find("Skan 5", "Kaucja zwrotna\u00A0", "kaucja")!!.textLine)
    }

    // P5-AC2: the line, by where each query word is found.

    @Test
    fun `a word in the title only, or in the title and the text, shows no line`() {
        val titleOnly = find("Umowa najmu", "inny tekst", "umowa")!!
        assertEquals(listOf(DocumentSearchRange(0, 5)), titleOnly.titleHighlights)
        assertNull(titleOnly.textLine)
        val both = find("Umowa najmu", "Umowa zawarta", "umowa")!!
        assertEquals(listOf(DocumentSearchRange(0, 5)), both.titleHighlights)
        assertNull(both.textLine)
    }

    @Test
    fun `every occurrence of every title word is highlighted`() {
        val match = find("Umowa i umowa najmu", null, "umowa najmu")!!
        assertEquals(
            listOf(DocumentSearchRange(0, 5), DocumentSearchRange(8, 13), DocumentSearchRange(14, 19)),
            match.titleHighlights
        )
    }

    @Test
    fun `a word in the text and not in the title shows the line with breaks collapsed`() {
        val match = find("Skan 5", "Kaucja wynosi 2000 zł.\nUmowa", "kaucja")!!
        assertEquals(emptyList<DocumentSearchRange>(), match.titleHighlights)
        val line = match.textLine!!
        assertEquals("Kaucja wynosi 2000 zł. Umowa", line.text)
        assertEquals(listOf(DocumentSearchRange(0, 6)), line.highlights)
        assertEquals(0, line.matchStart)
    }

    @Test
    fun `a folder or category match only shows nothing`() {
        assertNull(find("Skan 5", "brak", "mieszkanie"))
    }

    @Test
    fun `one word in the title and another only in the text shows the line for the missing word`() {
        val match = find("Umowa najmu", "umowa kaucja umowa", "umowa kaucja")!!
        assertEquals(listOf(DocumentSearchRange(0, 5)), match.titleHighlights)
        val line = match.textLine!!
        assertEquals("umowa kaucja umowa", line.text)
        assertEquals(listOf(DocumentSearchRange(6, 12)), line.highlights)
    }

    @Test
    fun `a word missing from the title found in the text and in a folder shows the line`() {
        // The finder sees title and text only: a word that also names the folder is still missing from the title.
        val line = find("Skan 5", "mieszkanie przy rynku", "mieszkanie")!!.textLine!!
        assertEquals(listOf(DocumentSearchRange(0, 10)), line.highlights)
    }

    @Test
    fun `several missing words place the line at the earliest and highlight each inside it`() {
        val line = find("Skan", "alfa beta gamma beta alfa", "gamma beta")!!.textLine!!
        assertEquals(
            listOf(DocumentSearchRange(5, 9), DocumentSearchRange(10, 15), DocumentSearchRange(16, 20)),
            line.highlights
        )
        assertEquals(5, line.matchStart)
    }

    @Test
    fun `missing, empty and one-word text`() {
        assertNull(find("Skan", null, "kaucja"))
        assertNull(find("Skan", "", "kaucja"))
        assertNull(find("Skan", " \n ", "kaucja"))
        val line = find("Skan", "\nKaucja\n", "kaucja")!!.textLine!!
        assertEquals("Kaucja", line.text)
        assertEquals(listOf(DocumentSearchRange(0, 6)), line.highlights)
        assertEquals(0, line.wordsBeforeMatch)
    }

    @Test
    fun `line breaks, tabs and repeated spaces become one space`() {
        assertEquals("a b kaucja c", find("Skan", "a\n\n  b   kaucja\tc", "kaucja")!!.textLine!!.text)
    }

    @Test
    fun `a long text is cut with an ellipsis and the words before the match are dropped first`() {
        val before = (1..30).joinToString(" ") { "slowo$it" }
        val after = (1..60).joinToString(" ") { "dalej$it" }
        val line = find("Skan", "$before kaucja $after", "kaucja")!!.textLine!!
        assertTrue(line.text.startsWith("…"))
        assertTrue(line.text.endsWith("…"))
        assertEquals("kaucja", line.text.substring(line.matchStart, line.matchStart + 6))
        assertTrue(line.wordsBeforeMatch > 1)

        val oneDropped = line.droppingWordsBeforeMatch(1)
        assertEquals(line.wordsBeforeMatch - 1, oneDropped.wordsBeforeMatch)
        assertEquals("kaucja", oneDropped.text.substring(oneDropped.matchStart, oneDropped.matchStart + 6))

        val allDropped = line.droppingWordsBeforeMatch(line.wordsBeforeMatch)
        assertTrue(allDropped.text.startsWith("…kaucja dalej1"))
        assertEquals(1, allDropped.matchStart)
        assertEquals(listOf(DocumentSearchRange(1, 7)), allDropped.highlights)
    }

    @Test
    fun `a match wider than any line starts the line and the line ends in an ellipsis`() {
        val token = "x".repeat(400)
        val line = find("Skan", "a b $token c", token)!!.textLine!!
        assertEquals("a b ", line.text.substring(0, 4))
        assertTrue(line.text.endsWith("…") || line.text.endsWith("c"))
        val dropped = line.droppingWordsBeforeMatch(line.wordsBeforeMatch)
        assertEquals(1, dropped.matchStart)
        assertTrue(dropped.text.startsWith("…xxx"))
    }

    @Test
    fun `a long unbroken token after the match is cut at a whole character`() {
        val text = "kaucja " + "\uD83D\uDE00".repeat(200)
        val line = find("Skan", text, "kaucja")!!.textLine!!
        assertTrue(line.text.endsWith("…"))
        val beforeEllipsis = line.text[line.text.length - 2]
        assertFalse(Character.isHighSurrogate(beforeEllipsis))
    }

    @Test
    fun `mixed script text keeps its positions`() {
        val line = find("Skan", "Kaucja ΣΟΦΟΣ 한국 Żółć", "zolc σοφος")!!.textLine!!
        assertEquals("Kaucja ΣΟΦΟΣ 한국 Żółć", line.text)
        assertEquals(listOf(DocumentSearchRange(7, 12), DocumentSearchRange(16, 20)), line.highlights)
    }

    private fun find(title: String, text: String?, query: String): DocumentSearchMatch? =
        DocumentSearchMatchFinder.find(title, text, DocumentSearchMatcher.queryTokens(query))

    /**
     * Original ranges of [token] in [text], after asserting that their normalized offsets are those
     * of the matcher's whole-text normalization and that every range covers whole characters.
     */
    private fun positions(text: String, token: String): List<DocumentSearchRange> {
        val index = requireNotNull(NormalizedTextIndex.of(text)) { "normalized index" }
        val whole = DocumentSearchMatcher.normalize(text)
        val expectedOffsets = generateSequence(whole.indexOf(token).takeIf { it >= 0 }) { previous ->
            whole.indexOf(token, previous + 1).takeIf { it >= 0 }
        }.toList()
        assertEquals(expectedOffsets, index.normalizedOffsets(token))
        val ranges = index.occurrences(token)
        ranges.forEach { range ->
            assertFalse(Character.isLowSurrogate(text[range.start]))
            assertFalse(range.end < text.length && Character.isLowSurrogate(text[range.end]))
            assertFalse(range.end < text.length && Character.getType(text.codePointAt(range.end)) == Character.NON_SPACING_MARK.toInt())
            assertTrue(DocumentSearchMatcher.normalize(text.substring(range.start, range.end)).contains(token))
        }
        return ranges
    }
}
