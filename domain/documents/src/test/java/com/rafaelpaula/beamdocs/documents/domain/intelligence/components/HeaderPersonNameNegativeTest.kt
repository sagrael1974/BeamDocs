package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pre-save S4.2: a person's name in the header never reaches a shown name, whatever its form
 * (several parts, particles, initials, any letter case) and whatever the layout does with it:
 * alone in large type, joined with a capital title above or below it, and with no contact data
 * nearby. Geometry only nominates lines; it never makes a name a title.
 */
class HeaderPersonNameNegativeTest {

    private val header = HeaderPageFixture()

    private val names = listOf(
        "ANNA MARIA KOWALSKA-NOWAK",
        "MARÍA JOSÉ GARCÍA LÓPEZ",
        "JEAN-PIERRE DE LA FONTAINE",
        "JAN VAN DER BERG",
        "OLIWIA WIŚNIEWSKA-ZAJĄC",
        "María José García López",
        "Jean-Pierre de la Fontaine",
        "Jan van der Berg",
        "A. Testowska",
        "J. P. Pellow",
        "Anna T.",
        "anna testowska",
        "ANNA testowska",
        "ANNA TESTOWSKA",
        "Anna Testowska"
    )

    @Test
    fun `a name alone in large type at the top is never shown`() {
        assertEquals(emptyList<String>(), leaks { name -> listOf(header.big(name, 0), notes(1)) })
    }

    @Test
    fun `a name right below a capital title is never shown`() {
        assertEquals(
            emptyList<String>(),
            leaks { name -> listOf(header.big(TITLE, 0), header.big(name, 1, top = 0.128f), notes(2)) }
        )
    }

    @Test
    fun `a name right above a capital title is never shown`() {
        assertEquals(
            emptyList<String>(),
            leaks { name -> listOf(header.big(name, 0), header.big(TITLE, 1, top = 0.128f), notes(2)) }
        )
    }

    /** The cases, as `name -> shown name` codes only when a surname fragment was shown. */
    private fun leaks(layout: (String) -> List<OcrTextLine>): List<String> = names.mapNotNull { name ->
        val shown = header.shownName(layout(name)) ?: return@mapNotNull null
        val surname = name.split(' ').filter { it.length > 2 }.last()
        "${names.indexOf(name)}".takeIf { key(shown).contains(key(surname)) }
    }

    private fun notes(index: Int) = header.body("Notatki z projektu", index)

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    private companion object {
        const val TITLE = "ZAŚWIADCZENIE"
    }
}
