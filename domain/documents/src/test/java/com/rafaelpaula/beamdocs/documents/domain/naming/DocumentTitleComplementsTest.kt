package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pre-save S4.2b: the closed complement table confirms an object line and nothing else. */
class DocumentTitleComplementsTest {

    /** A family line and an object line per language; together they use every object word. */
    private val examples = listOf(
        "REZERWACJA" to "PARKINGU", "REZERWACJA" to "PARKING", "REZERWACJA" to "PARKINGOWA",
        "REZERWACJA" to "HOTELU", "REZERWACJA" to "HOTEL", "REZERWACJA" to "LOTU", "REZERWACJA" to "LOT",
        "REZERWACJA" to "SAMOLOTU",
        "RESERVATION" to "CAR PARK", "RESERVATION" to "FLIGHT",
        "RESERVIERUNG" to "PARKPLATZ", "RESERVIERUNG" to "DES PARKPLATZES", "RESERVIERUNG" to "PARKHAUS",
        "RESERVIERUNG" to "FLUG", "RESERVIERUNG" to "DES FLUGES",
        "RESERVA DE" to "APARCAMIENTO", "RESERVA DE" to "ESTACIONAMIENTO", "RESERVA DE" to "VUELO",
        "RÉSERVATION" to "DE STATIONNEMENT", "RÉSERVATION" to "DE VOL",
        "PRENOTAZIONE" to "PARCHEGGIO", "PRENOTAZIONE" to "ALBERGO", "PRENOTAZIONE" to "VOLO",
        "RESERVA DE" to "ESTACIONAMENTO", "RESERVA DE" to "VOO",
        "RESERVERING" to "PARKEER", "RESERVERING" to "PARKEREN", "RESERVERING" to "PARKEERPLAATS",
        "RESERVERING" to "VLUCHT"
    )

    @Test
    fun `every object word completes its family`() {
        val failing = examples.filterNot { (title, line) -> DocumentTitleComplements.completes(title, line) }
        assertEquals(emptyList<Pair<String, String>>(), failing)
        val used = examples.flatMap { DocumentTitleVocabulary.words(it.second) }.toSet()
        assertEquals(emptySet<String>(), DocumentTitleComplements.objects - used)
    }

    @Test
    fun `an object completes only its own family`() {
        assertFalse(DocumentTitleComplements.completes("DECYZJA", "PARKINGU"))
        assertFalse(DocumentTitleComplements.completes("FAKTURA", "HOTEL"))
        assertFalse(DocumentTitleComplements.completes("NOTATKI", "PARKING"))
    }

    @Test
    fun `a line with any other word is no complement`() {
        assertFalse(DocumentTitleComplements.completes("REZERWACJA", "PARKINGU KOWALSKI"))
        assertFalse(DocumentTitleComplements.completes("REZERWACJA", "KOWALSKI"))
        assertFalse(DocumentTitleComplements.completes("RESERVA DE", "MESA"))
        assertFalse(DocumentTitleComplements.completes("RÉSERVATION", "DE LA FONTAINE"))
        assertFalse(DocumentTitleComplements.completes("RÉSERVATION", "DE"))
        assertFalse(DocumentTitleComplements.completes("REZERWACJA", ""))
    }

    @Test
    fun `reservation family words are title families and a rights footer is not`() {
        listOf("Rezerwacja", "Reservation", "Reservierung", "Reserva", "Prenotazione", "Reservering")
            .forEach { assertTrue(it, DocumentTitleVocabulary.hasFamilyWord(it)) }
        assertFalse(DocumentTitleVocabulary.hasFamilyWord("Todos los derechos reservados"))
        assertFalse(DocumentTitleVocabulary.hasFamilyWord("Todos os direitos reservados"))
    }
}
