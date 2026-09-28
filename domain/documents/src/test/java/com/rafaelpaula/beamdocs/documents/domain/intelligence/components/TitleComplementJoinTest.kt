package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pre-save S4.2b, through the full analysis: a capital title printed as a family word and its
 * object on two lines shows as printed when the object is in the closed complement table; any
 * other line, above all a person's name, never joins it.
 */
class TitleComplementJoinTest {

    private val header = HeaderPageFixture()

    /** The two printed lines of the smoke template `two_column_title`, eight languages. */
    private val reservations = listOf(
        "REZERWACJA" to "PARKINGU",
        "PARKING" to "RESERVATION",
        "PARKPLATZ" to "RESERVIERUNG",
        "RESERVA DE" to "APARCAMIENTO",
        "RÉSERVATION" to "DE PARKING",
        "PRENOTAZIONE" to "PARCHEGGIO",
        "RESERVA DE" to "ESTACIONAMENTO",
        "PARKEER" to "RESERVERING"
    )

    @Test
    fun `a reservation and its object show as printed, below or above the family word`() {
        val wrong = reservations.mapNotNull { (first, second) ->
            val shown = header.shownName(stacked(first, second))
            "$first $second -> $shown".takeIf { shown != "$first $second" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `an object outside the table keeps the family word alone`() {
        assertEquals("REZERWACJA", header.shownName(stacked("REZERWACJA", "SALI KONFERENCYJNEJ")))
        assertEquals("RESERVATION", header.shownName(stacked("CONFERENCE", "RESERVATION")))
    }

    @Test
    fun `a person's name or a lone surname never joins a reservation`() {
        val people = HeaderPersonNames.all + listOf("KOWALSKI", "NOWAK", "MESA", "TISCH", "CAMERA", "ZIMMER")
        val leaks = listOf("REZERWACJA", "RESERVATION", "RESERVA DE").flatMap { title ->
            people.flatMap { name ->
                listOf(stacked(title, name), stacked(name, title)).mapNotNull { lines ->
                    val shown = header.shownName(lines) ?: return@mapNotNull null
                    val surname = name.split(' ').filter { it.length > 2 }.last()
                    "$title / $name".takeIf { key(shown).contains(key(surname)) }
                }
            }
        }
        assertEquals(emptyList<String>(), leaks)
    }

    @Test
    fun `an object in the neighbouring column never joins`() {
        val lines = listOf(
            line("REZERWACJA", 0, OcrRelativeBounds(0.55f, 0.1f, 0.9f, 0.122f)),
            line("PARKINGU", 1, OcrRelativeBounds(0.1f, 0.128f, 0.4f, 0.15f)),
            header.body("Notatki z projektu", 2)
        )
        assertEquals("REZERWACJA", header.shownName(lines))
    }

    @Test
    fun `without line geometry nothing is joined`() {
        val lines = listOf(line("REZERWACJA", 0, null), line("PARKINGU", 1, null), notes(2))
        assertEquals("REZERWACJA", header.shownName(lines))
    }

    @Test
    fun `a field line under the title never joins`() {
        val shown = header.shownName(
            listOf(header.big("REZERWACJA", 0), header.big("PARKINGU 2", 1, top = 0.128f), notes(2))
        )
        assertNull(shown?.takeIf { it.contains("PARKINGU") })
    }

    private fun stacked(first: String, second: String): List<OcrTextLine> =
        listOf(header.big(first, 0), header.big(second, 1, top = 0.128f), notes(2))

    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds?) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = bounds
    )

    private fun notes(index: Int) = header.body("Notatki z projektu", index)

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
}
