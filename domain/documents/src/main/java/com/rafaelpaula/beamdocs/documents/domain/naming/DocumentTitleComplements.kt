package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary.matchesStem

/**
 * Closed complements of title families (pre-save slice S4.2b, Rafael 2026-09-28). A capital title
 * often prints its object on its own line, under the family word (`REZERWACJA` / `PARKINGU`) or,
 * in English, German and Dutch word order, above it (`PARKING` / `RESERVATION`). A single capital
 * word cannot be told apart from a surname by its shape, so under policy A the words confirm it:
 * a line completes a title only when every word is an object of the title's family or a
 * preposition (`DE PARKING`). Any other line is not joined and the title keeps its family word
 * alone.
 *
 * The table never recognises a title and never admits a line on its own: the title still needs its
 * family word, and [com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TitleBlockReconstructor]
 * still needs the page layout of one block and no person-name shape. Objects that are also common
 * surnames (`Mesa`, `Tisch`, `Camera`, `Zimmer`) are deliberately absent.
 */
internal object DocumentTitleComplements {

    /** Whether [line] is a complement of the family word carried by [title]. */
    fun completes(title: String, line: String): Boolean {
        val titleWords = DocumentTitleVocabulary.words(title)
        val lineWords = DocumentTitleVocabulary.words(line)
        return entries.any { entry ->
            titleWords.any { word -> entry.families.any { word.matchesStem(it) } } &&
                lineWords.any { it in entry.objects } &&
                lineWords.all { it in entry.objects || it in PREPOSITIONS }
        }
    }

    /** Every object word of the table, for its contract test. */
    val objects: Set<String> get() = entries.flatMap { it.objects }.toSet()

    /** A family, by its [DocumentTitleVocabulary] stems, and its objects in dictionary-key form. */
    private class Entry(val families: List<String>, val objects: Set<String>)

    /** Prepositions that may stand between a family word and its object (`RÉSERVATION DE PARKING`). */
    private val PREPOSITIONS = setOf("de", "del", "du", "des", "di", "da", "do", "dla", "for", "voor", "fur")

    private val entries = listOf(
        // Reservations: parking, hotel, flight.
        Entry(
            families = listOf("rezerwacj", "reservation", "reservierung", "reserva", "prenotazion", "reservering"),
            objects = setOf(
                // Polish
                "parkingu", "parking", "parkingowa", "hotelu", "hotel", "lotu", "lot", "samolotu",
                // English
                "car", "park", "flight", "hotel",
                // German
                "parkplatz", "parkplatzes", "parkhaus", "flug", "fluges",
                // Spanish
                "aparcamiento", "estacionamiento", "vuelo",
                // French
                "stationnement", "vol",
                // Italian
                "parcheggio", "albergo", "volo",
                // Portuguese
                "estacionamento", "voo",
                // Dutch
                "parkeer", "parkeren", "parkeerplaats", "vlucht"
            )
        )
    )
}
