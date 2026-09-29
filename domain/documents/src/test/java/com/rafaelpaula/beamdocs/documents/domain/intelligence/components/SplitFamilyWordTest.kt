package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Slice D (raster miss measurement 2026-09-28): the engine closes a letter-spaced capital title
 * word only in part. The pieces close up when the word they make is a title-family word; the word
 * confirms the join, never the spacing alone (policy A). The measured pages are the lines and boxes
 * ML Kit reported for the smoke template `spaced_caps_decision` on A065 (probe 20260928-223013).
 */
class SplitFamilyWordTest {

    private val header = HeaderPageFixture()

    @Test
    fun `a partly closed family word closes up in a capital line`() {
        val wrong = listOf(
            "DECIS ION" to "DECISION",
            "DÉCIS ION" to "DÉCISION",
            "PROV VEDIMENTO" to "PROVVEDIMENTO",
            "PROVVED IMENTO" to "PROVVEDIMENTO",
            "DECIS ÃO" to "DECISÃO",
            "DECIS Ã O" to "DECISÃO",
            "D ECIS ION" to "DECISION"
        ).mapNotNull { (raw, expected) ->
            val actual = TitleBlockReconstructor.closeUp(raw)
            "$raw -> $actual".takeIf { actual != expected }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `words that make no family word, or already are one, stay apart`() {
        listOf(
            "PROV VEDIMENT0",
            "Decis ion",
            "TAX DECISION",
            "STEUER BESCHEID",
            "ON THE ASSESSMENT OF PROPERTY TAX",
            "MAYOR OF THE CITY OF KORVANO",
            "PARKING INFORMATION",
            "DOM Z CHARAKTEREM"
        ).forEach { raw -> assertEquals(raw, TitleBlockReconstructor.closeUp(raw)) }
    }

    @Test
    fun `a person's name never closes up`() {
        val changed = HeaderPersonNames.all.filter { TitleBlockReconstructor.closeUp(it) != it }
        assertEquals(emptyList<String>(), changed)
    }

    @Test
    fun `the measured decision pages show the title instead of the subject line or nothing`() {
        val wrong = measured.mapNotNull { (title, lines) ->
            val shown = header.shownName(lines)
            "$title -> $shown".takeIf { shown == null || !key(shown).contains(key(title)) }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `a capital name above or below a split title never joins it`() {
        val leaks = listOf("DECIS ION", "PROV VEDIMENTO", "DECIS ÃO").flatMap { title ->
            HeaderPersonNames.all.flatMap { name ->
                listOf(stacked(title, name), stacked(name, title)).mapNotNull { lines ->
                    val shown = header.shownName(lines) ?: return@mapNotNull null
                    val surname = name.split(' ').filter { it.length > 2 }.last()
                    "$title / $name -> $shown".takeIf { key(shown).contains(key(surname)) }
                }
            }
        }
        assertEquals(emptyList<String>(), leaks)
    }

    @Test
    fun `a split title with a tall box never shows the subject line alone`() {
        // image_en_spaced_caps_decision_raster_low_contrast: on A065 the two lines' height ratio is
        // 0.576. Before slice D the subject line was the only family candidate and became the name;
        // since C/F (ratio from 0.5) the two lines are one title block.
        val lines = page(
            "MAYOR OF THE CITY OF KORVANO" to box(0.096f, 0.090f, 0.408f, 0.101f),
            "Case ref: FN.3120.4471.2026" to box(0.103f, 0.110f, 0.316f, 0.122f),
            "Owner. Jordan Pellow, 12 Harrow Lan e, Testbury TB1 2XY" to box(0.095f, 0.148f, 0.515f, 0.160f),
            "DECIS ION" to box(0.429f, 0.1995f, 0.586f, 0.2185f),
            "ON THE ASSESSMENT OF PROPERTY TAX" to box(0.310f, 0.229f, 0.688f, 0.240f),
            "dated 2026-01-04" to box(0.429f, 0.252f, 0.571f, 0.262f),
            "Under section 21 of the act it is decided as follows:" to box(0.095f, 0.290f, 0.459f, 0.299f)
        )

        val shown = header.shownName(lines)

        assertEquals(null, shown?.takeIf { key(it).contains("assessment") && !key(it).contains("decision") })
    }

    /**
     * Expected title word to the measured page; full OCR unless marked pre-save. Boxes are rounded
     * to three places, as the probe prints them.
     */
    private val measured = listOf(
        // image_fr_spaced_caps_decision_raster_clean
        "DÉCISION" to page(
            "MAIRE DE LA VILLE DE KORVANO" to box(0.096f, 0.090f, 0.394f, 0.100f),
            "Référen ce: FN.3120.4471.2026" to box(0.102f, 0.111f, 0.333f, 0.122f),
            "Propriétaire: Élodie Varen ne, 12 rue des Tilleu ls, 75999 Villeneuve" to box(0.096f, 0.147f, 0.566f, 0.159f),
            "DÉCIS ION" to box(0.420f, 0.199f, 0.581f, 0.216f),
            "RELATIVE À LA TAXE FONCIÈRE" to box(0.356f, 0.227f, 0.642f, 0.242f),
            "du 2026-01-04" to box(0.443f, 0.252f, 0.558f, 0.262f),
            "En application de l'article 21 de la loi, il est décidé ce quisuit:" to box(0.096f, 0.289f, 0.531f, 0.301f)
        ),
        // image_it_spaced_caps_decision_raster_clean
        "PROVVEDIMENTO" to page(
            "SINDACO DELLA CITT DI KORVAN0" to box(0.095f, 0.088f, 0.424f, 0.100f),
            "Protocollo: FN.3120.4471.2026" to box(0.095f, 0.112f, 0.333f, 0.121f),
            "Proprietario: Giulia Raventi, Via dei Tigli 12, 00999 Villanova" to box(0.096f, 0.148f, 0.518f, 0.159f),
            "PROV VEDIMENTO" to box(0.360f, 0.201f, 0.654f, 0.218f),
            "IN MATERIA DI IMPOSTA MUNICIPALE SUGLI IMMOBILI" to box(0.255f, 0.229f, 0.744f, 0.240f),
            "del 2026-01-04" to box(0.440f, 0.252f, 0.561f, 0.262f),
            "Aisensi dell'articolo 21 della legge si disponequanto segue:" to box(0.094f, 0.289f, 0.526f, 0.302f)
        ),
        // image_pt_spaced_caps_decision, pre-save
        "DECISÃO" to page(
            "PRESIDENTE DA CÂMARA MUNICIPAL DE KORVANO" to box(0.096f, 0.088f, 0.568f, 0.100f),
            "Processo: FN.3120.4471.2026" to box(0.096f, 0.112f, 0.326f, 0.121f),
            "Proprietário: Inês Carvalhal, Rua das Tilias 12, 1999-000 Vila Nova" to box(0.096f, 0.148f, 0.569f, 0.159f),
            "DECIS Ã O" to box(0.427f, 0.198f, 0.576f, 0.216f),
            "SOBRE O IMPOSTO MUNICIPAL SOBRE IMÓVEIS" to box(0.287f, 0.228f, 0.712f, 0.240f),
            "de 2026-01-04" to box(0.443f, 0.252f, 0.558f, 0.262f),
            "Nos termos do artigo 21 da lei decide-se o seguinte:" to box(0.096f, 0.290f, 0.470f, 0.301f)
        )
    )

    /** Each line in its own block, as ML Kit reported these headers. */
    private fun page(vararg lines: Pair<String, OcrRelativeBounds>) =
        lines.mapIndexed { index, (raw, bounds) -> line(raw, index, bounds) }

    private fun stacked(first: String, second: String): List<OcrTextLine> =
        listOf(header.big(first, 0), header.big(second, 1, top = 0.128f), header.body("Notatki z projektu", 2))

    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = bounds
    )

    private fun box(left: Float, top: Float, right: Float, bottom: Float) = OcrRelativeBounds(left, top, right, bottom)

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
}
