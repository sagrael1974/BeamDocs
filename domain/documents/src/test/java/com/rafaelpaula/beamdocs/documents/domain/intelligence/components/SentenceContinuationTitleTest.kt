package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan R3b: the rest of a sentence is not a title, however short it is. The refusal needs both
 * signs (a lowercase opening and running text right above) and, on a page with geometry, the line
 * above is the one in the same column, never just the one before it in reading order.
 */
class SentenceContinuationTitleTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val cleaner = TextCleaner()

    // Reading order only

    @Test
    fun `the short rest of a sentence is refused`() {
        val result = extract(ISSUER, RUNNING, TAIL)

        assertNull(result.title)
        assertEquals(setOf(TitleBlockReason.BODY_ONLY), result.candidates.single().blocks)
    }

    @Test
    fun `the rest of a sentence is never the shown name`() {
        val shown = HeaderPageFixture().shownName(
            listOf(line(ISSUER, 0), line(RUNNING, 1), line(TAIL, 2), line("Gesamtbetrag: EUR 1284,50", 3))
        )

        assertNotEquals(TAIL.trimEnd('.'), shown?.trimEnd('.'))
    }

    @Test
    fun `a lowercase title under a finished sentence stays a candidate`() {
        val result = extract(ISSUER, "Ihre Unterlagen für das laufende Jahr liegen bei.", "rechnung für juli")

        assertEquals("rechnung für juli", result.title)
    }

    @Test
    fun `a lowercase title under a short header line stays a candidate`() {
        assertEquals("rozliczenie mediów", extract("Aquaro", "rozliczenie mediów").title)
        assertEquals("rozliczenie mediów", extract("Aquaro Sp. z o.o.", "Nowe Miasto, 14 marca", "rozliczenie mediów").title)
    }

    @Test
    fun `a capitalised line under running text stays a candidate`() {
        assertEquals("Kreditkartenabrechnung", extract(ISSUER, RUNNING, "Kreditkartenabrechnung").title)
    }

    // Page geometry: the line above is the one in the same column

    @Test
    fun `the rest of a sentence under its own paragraph line is refused`() {
        val result = extractor.extract(
            page(line(ISSUER, 0, box(0.10f, 0.10f, 0.40f)), line(RUNNING, 1, box(0.10f, 0.30f, 0.80f)), line(TAIL, 2, box(0.10f, 0.32f, 0.35f)))
        )

        assertNull(result.title)
        assertTrue(TitleBlockReason.BODY_ONLY in result.candidates.single().blocks)
    }

    @Test
    fun `running text of the other column right before in reading order does not refuse`() {
        val result = extractor.extract(
            page(
                line(RUNNING, 0, box(0.08f, 0.30f, 0.45f)),
                line("kontoauszug", 1, box(0.55f, 0.10f, 0.80f)),
                line("Hinweise zur Abrechnung folgen separat.", 2, box(0.08f, 0.32f, 0.45f))
            )
        )

        assertEquals("kontoauszug", result.title)
    }

    @Test
    fun `a line of another column between a sentence and its rest does not hide the sentence`() {
        val result = extractor.extract(
            page(
                line(RUNNING, 0, box(0.08f, 0.30f, 0.45f)),
                line("Seite eins", 1, box(0.60f, 0.31f, 0.75f)),
                line(TAIL, 2, box(0.08f, 0.32f, 0.30f))
            )
        )

        assertNull(result.title)
        assertTrue(TitleBlockReason.BODY_ONLY in result.candidates.single().blocks)
    }

    @Test
    fun `running text behind a gap does not refuse`() {
        val result = extractor.extract(
            page(line(RUNNING, 0, box(0.10f, 0.10f, 0.80f)), line("kontoauszug", 1, box(0.10f, 0.20f, 0.35f)))
        )

        assertEquals("kontoauszug", result.title)
    }

    @Test
    fun `running text with another left edge does not refuse`() {
        val result = extractor.extract(
            page(line(RUNNING, 0, box(0.10f, 0.10f, 0.80f)), line("kontoauszug", 1, box(0.40f, 0.12f, 0.60f)))
        )

        assertEquals("kontoauszug", result.title)
    }

    private fun extract(vararg lines: String): TitleExtraction =
        extractor.extract(cleaner.cleanToDocumentText(lines.joinToString("\n")))

    private fun box(left: Float, top: Float, right: Float) = OcrRelativeBounds(left, top, right, top + LINE_HEIGHT)

    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds? = null) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = bounds
    )

    private fun page(vararg lines: OcrTextLine) = OcrDocumentText(
        rawText = lines.joinToString("\n") { it.raw },
        extractionReady = lines.joinToString(" ") { it.raw },
        matchingReady = lines.joinToString(" ") { it.normalized },
        lines = lines.toList()
    )

    private companion object {
        const val ISSUER = "Lunaro Bank AG"
        const val RUNNING = "Sehr geehrte Kundin, für Ihre Karte steht ab sofort"
        const val TAIL = "diese Abrechnung bereit."
        const val LINE_HEIGHT = 0.012f
    }
}
