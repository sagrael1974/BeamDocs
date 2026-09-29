package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * C/F thresholds (2026-09-29): the title block accepts a height ratio from
 * [TitleBlockReconstructor.MIN_HEIGHT_RATIO] and a gap up to [TitleBlockReconstructor.MAX_GAP],
 * measured on all 480 smoke cases on A065. Geometry only nominates; at the new edges the words
 * still decide, so a person's name or a slogan never joins.
 */
class TitleBlockGeometryEdgeTest {

    private val header = HeaderPageFixture()

    @Test
    fun `measured title pairs at the new edges are one block`() {
        // (upper, lower, height ratio, gap in heights) as the probe measured them.
        val missing = listOf(
            Quad("RESOLUCIÓN", "SOBRE EL IMPUESTO DE BIENES INMUEBLES", 0.514f, 1.105f),
            Quad("DECISION", "ON THE ASSESSMENT OF PROPERTY TAX", 0.737f, 1.357f),
            Quad("RESOLUCIÓN", "SOBRE EL IMPUESTO DE BIENES INMUEBLES", 0.583f, 1.357f),
            Quad("PROV VEDIMENTO", "IN MATERIA DI IMPOSTA MUNICIPALE SUGLI IMMOBILI", 0.583f, 1.214f),
            Quad("DECIS ÃO", "SOBRE O IMPOSTO MUNICIPAL SOBRE IMÓVEIS", 0.593f, 1.0f)
        ).mapNotNull { (upper, lower, ratio, gap) ->
            val block = TitleBlockReconstructor.block(pair(upper, lower, ratio, gap), 0) { _, _ -> false }
            "$upper / $lower".takeIf { block.size != 2 }
        }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `beyond the edges the lines stay apart`() {
        val title = "DECISION"
        val subject = "ON THE ASSESSMENT OF PROPERTY TAX"
        val tooFlat = pair(title, subject, TitleBlockReconstructor.MIN_HEIGHT_RATIO - 0.05f, 1.0f)
        val tooFar = pair(title, subject, 0.8f, TitleBlockReconstructor.MAX_GAP + 0.1f)

        assertEquals(1, TitleBlockReconstructor.block(tooFlat, 0) { _, _ -> false }.size)
        assertEquals(1, TitleBlockReconstructor.block(tooFar, 0) { _, _ -> false }.size)
    }

    @Test
    fun `a person's name at the edge geometry never joins a title`() {
        // Just inside both edges, so the geometry nominates every pair and only the words decide.
        val flattest = TitleBlockReconstructor.MIN_HEIGHT_RATIO + 0.01f
        val farthest = TitleBlockReconstructor.MAX_GAP - 0.01f
        val edges = listOf(flattest to farthest, 1f to farthest, flattest to 0.5f)
        edges.forEach { (ratio, gap) ->
            val subject = pair("DECYZJA", "W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI", ratio, gap)
            assertEquals("$ratio, $gap", 2, TitleBlockReconstructor.block(subject, 0) { _, _ -> false }.size)
        }
        val leaks = listOf("DECYZJA", "DECISION", "RESOLUCIÓN", "REZERWACJA").flatMap { title ->
            HeaderPersonNames.all.flatMap { name ->
                edges.flatMap { (ratio, gap) ->
                    listOf(pair(title, name, ratio, gap), pair(name, title, ratio, gap)).mapNotNull { lines ->
                        val shown = header.shownName(lines + notes(2)) ?: return@mapNotNull null
                        val surname = name.split(' ').filter { it.length > 2 }.last()
                        "$title / $name ($ratio, $gap) -> $shown".takeIf { key(shown).contains(key(surname)) }
                    }
                }
            }
        }
        assertEquals(emptyList<String>(), leaks)
    }

    @Test
    fun `a slogan over a product name stays apart at the largest gap`() {
        val lines = pair("MADE FOR HOME", "ARVO TOUCH", 0.7f, TitleBlockReconstructor.MAX_GAP - 0.01f)

        assertEquals(1, TitleBlockReconstructor.block(lines, 0) { _, _ -> false }.size)
        assertEquals(null, header.shownName(lines + notes(2)))
    }

    private data class Quad(val upper: String, val lower: String, val ratio: Float, val gap: Float)

    /**
     * Two centred lines: the upper one is the taller at [ratio], the lower one starts [gap] of its
     * height below it.
     */
    private fun pair(upper: String, lower: String, ratio: Float, gap: Float): List<OcrTextLine> {
        val lowerHeight = 0.011f
        val upperHeight = lowerHeight / ratio
        val upperTop = 0.2f
        val lowerTop = upperTop + upperHeight + gap * lowerHeight
        return listOf(
            line(upper, 0, OcrRelativeBounds(0.3f, upperTop, 0.7f, upperTop + upperHeight)),
            line(lower, 1, OcrRelativeBounds(0.25f, lowerTop, 0.75f, lowerTop + lowerHeight))
        )
    }

    private fun notes(index: Int) = header.body("Notatki z projektu", index)

    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = bounds
    )

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
}
