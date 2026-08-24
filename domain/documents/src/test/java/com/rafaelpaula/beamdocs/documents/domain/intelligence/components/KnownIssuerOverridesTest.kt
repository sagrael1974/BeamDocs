package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract gate for [KnownIssuerOverrides].
 *
 * An override is an exception to rule-based issuer extraction, so it stays bounded and proven:
 * at most three per category, fifteen overall, and exactly one fixture per entry.
 *
 * [GENERAL_RULE_FIXTURES] holds the institutions that used to be hardcoded and are now recovered
 * by the general header rules. They stay here so a later change cannot quietly reintroduce an
 * override for a case a general rule already handles.
 */
class KnownIssuerOverridesTest {

    private val cleaner = TextCleaner()
    private val extractor = IssuerExtractor()

    @Test
    fun `override data satisfies its own contract`() {
        assertEquals(emptyList<String>(), KnownIssuerOverrides.validate())
    }

    @Test
    fun `bank aliases keep their canonical name outside OCR extraction`() {
        assertEquals(
            "BNP PARIBAS",
            KnownIssuerOverrides.canonicalizeBankIssuer("BNP PARIBAS BANK POLSKA S.A.")
        )
        assertEquals("ING", KnownIssuerOverrides.canonicalizeBankIssuer("Die ING-DiBo AG"))
    }

    @Test
    fun `override budget stays within the category limit`() {
        val overBudget = KnownIssuerOverrides.overrides
            .groupingBy { it.category }
            .eachCount()
            .filterValues { it > KnownIssuerOverrides.MAX_PER_CATEGORY }

        assertEquals(emptyMap<KnownIssuerOverrides.Category, Int>(), overBudget)
    }

    @Test
    fun `override budget stays within the global limit`() {
        assertTrue(
            "override count ${KnownIssuerOverrides.overrides.size} exceeds ${KnownIssuerOverrides.MAX_TOTAL}",
            KnownIssuerOverrides.overrides.size <= KnownIssuerOverrides.MAX_TOTAL
        )
    }

    @Test
    fun `every override has exactly one fixture`() {
        val overrideIds = KnownIssuerOverrides.overrides.map { it.id }.toSet()
        val fixtureIds = OVERRIDE_FIXTURES.map { it.overrideId }

        assertEquals("fixture ids must be unique", fixtureIds.size, fixtureIds.toSet().size)
        assertEquals("every override needs a fixture", overrideIds, fixtureIds.toSet())
    }

    @Test
    fun `every override fixture resolves to its canonical issuer`() {
        val failures = OVERRIDE_FIXTURES.mapNotNull { fixture ->
            val override = KnownIssuerOverrides.overrides.first { it.id == fixture.overrideId }
            val issuer = extractor.extract(cleaner.cleanToDocumentText(fixture.text))
            if (issuer == override.canonicalName) null else "${fixture.overrideId}: got $issuer"
        }

        assertEquals(emptyList<String>(), failures)
    }

    /**
     * An override must earn its place: without it the general rules must not already produce the
     * canonical name, otherwise the entry is redundant data.
     */
    @Test
    fun `no override fixture is already handled by the general rules`() {
        val redundant = OVERRIDE_FIXTURES.mapNotNull { fixture ->
            val override = KnownIssuerOverrides.overrides.first { it.id == fixture.overrideId }
            val generalIssuer = extractor.extractWithoutOverrides(cleaner.cleanToDocumentText(fixture.text))
            if (generalIssuer == override.canonicalName) fixture.overrideId else null
        }

        assertEquals(emptyList<String>(), redundant)
    }

    @Test
    fun `general header rules recover formerly hardcoded institutions`() {
        val failures = GENERAL_RULE_FIXTURES.mapNotNull { fixture ->
            val text = cleaner.cleanToDocumentText(fixture.text)
            val issuer = extractor.extract(text)
            when {
                KnownIssuerOverrides.resolve(text.matchingReady) != null ->
                    "${fixture.id}: matched an override instead of a general rule"
                issuer != fixture.expectedIssuer -> "${fixture.id}: got $issuer"
                else -> null
            }
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `override and general rule fixtures carry no personal value`() {
        val texts = OVERRIDE_FIXTURES.map { it.overrideId to it.text } +
            GENERAL_RULE_FIXTURES.map { it.id to it.text }
        val failures = texts.mapNotNull { (id, text) ->
            if (FORBIDDEN_VALUE_PATTERNS.any { it.containsMatchIn(text) }) {
                "$id: fixture carries a forbidden value shape"
            } else {
                null
            }
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `override canonical names carry no personal value`() {
        val failures = KnownIssuerOverrides.overrides
            .filter { override -> FORBIDDEN_VALUE_PATTERNS.any { it.containsMatchIn(override.canonicalName) } }
            .map { "${it.id}: canonical name carries a forbidden value shape" }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `unrelated header text does not match an override`() {
        assertNull(KnownIssuerOverrides.resolve("beam labs sp. z o.o faktura nr 12/2026"))
    }

    private data class OverrideFixture(
        val overrideId: String,
        val text: String
    )

    private data class GeneralRuleFixture(
        val id: String,
        val expectedIssuer: String,
        val text: String
    )

    private companion object {
        /**
         * One synthetic fixture per override. Institution names are public organization names; no
         * fixture carries a person, address, account or identifier value.
         */
        val OVERRIDE_FIXTURES = listOf(
            OverrideFixture(
                overrideId = "bank_bnp_paribas",
                text = """
                    BNP PARIBAS BANK POLSKA S.A.
                    Dyspozycja wkladow
                    Data 2026-02-04
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "bank_ing",
                text = """
                    ING-DiBa
                    Kontoauszug Nummer 3
                    Buchungstag 2026-02-04
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "insurance_interrisk",
                text = """
                    InterRisk TU S.A.
                    Wniosek/Polisa seria Dl-J/P nr 892179
                    Od 2021-08-24 godz. 00:00
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "official_poczta_polska",
                text = """
                    POCZTA POLSKA S.A.
                    Pelnomocnictwo pocztowe
                    Data 2026-01-19
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "official_big_infomonitor",
                text = """
                    BIG INFOMONITOR S.A.
                    Powiadomienie o wpisaniu do rejestru dluznikow
                    Data 2026-01-08
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "official_agentur_fuer_arbeit",
                text = """
                    Agentur fur Arbeit Dusseldorf, Grafenberger Allee 300, 40237 Dusseldorf
                    Deutsche Post
                    Vermittlungsvorschlag
                    Bankverbindung BA-Service-Haus Bundesbank
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "car_zentrale_bussgeldstelle",
                text = """
                    LAND BRANDENBURG
                    Zentrale Bußgeldstelle
                    Verwarnung mit Anhorung
                    Tatvorwurf: Geschwindigkeitsuberschreitung
                    Bankverbindung DEUTSCHE BUNDESBANK
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "car_parkraum_service",
                text = """
                    PARKRAUM SERVICE
                    Zahlungsaufforderung
                    Tatvorwurf: Parken ohne Parkscheibe
                    Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                    Bankverbindung Sparkasse
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "car_zarzad_komunikacji_miejskiej",
                text = """
                    ZARZAD KOMUNIKACJI MIEJSKIEJ
                    Wezwanie do zaplaty za przejazd bez waznego biletu
                    Oplata dodatkowa 266,00 PLN
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "housing_administracja_domow_miejskich",
                text = """
                    ADMINISTRACJA DOMOW MIEJSKICH
                    Wysokosc oplat eksploatacyjnych
                    Zimna woda 3,20 m3 18,40
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "housing_zarzad_budynkow_komunalnych",
                text = """
                    ZARZAD BUDYNKOW KOMUNALNYCH sp. z o.o.
                    Centralne ogrzewanie za okres 2025
                    Termin platnosci 2026-03-15
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "housing_administracja_domow_mieszkalnych",
                text = """
                    Aministracja Donmow Miokalnych
                    Zawiadomienie o zmianie zaliczki
                    Obowiazuje od 2026-04-01
                """.trimIndent()
            ),
            OverrideFixture(
                overrideId = "work_intaxo",
                text = """
                    ntaxo Rozliczenie roczne
                    Zestawienie przychodow za 2025
                    Data wystawienia 2026-02-09
                """.trimIndent()
            )
        )

        /** Institutions that were hardcoded before this slice and now need no override. */
        val GENERAL_RULE_FIXTURES = listOf(
            GeneralRuleFixture(
                id = "biuro_obslugi_nieruchomosci",
                expectedIssuer = "Biuro Obslugi Nieruchomosci",
                text = """
                    Biuro Obslugi Nieruchomosci
                    Naliczenie oplat za lokal
                    Obowiazuje od 2026-05-01
                """.trimIndent()
            ),
            GeneralRuleFixture(
                id = "dental_practice",
                expectedIssuer = "Zahnarztpraxis Beamdent",
                text = """
                    Zahnarztpraxis Beamdent
                    Rechnung fur zahnarztliche Leistungen
                    Rechnungsdatum 2026-02-11
                """.trimIndent()
            ),
            GeneralRuleFixture(
                id = "dental_practice_ocr_noise",
                expectedIssuer = "Zanartztpraxis Beamdent",
                text = """
                    Abs.: Zanartztpraxis Beamdent
                    Rechnung fur zahnarztliche Leistungen
                    Rechnungsdatum 2026-02-11
                """.trimIndent()
            )
        )

        /** Value shapes a fixture or a canonical name must never contain. */
        val FORBIDDEN_VALUE_PATTERNS = listOf(
            Regex("(?i)redacted"),
            Regex("\\b[A-Z]{2}\\d{2}[A-Z0-9]{10,}\\b"),
            Regex("\\b\\d{11}\\b"),
            Regex("\\b\\d{4}[ -]\\d{4}[ -]\\d{4}[ -]\\d{4}\\b"),
            Regex("[\\w.+-]+@[\\w-]+\\.[\\w.]+")
        )
    }
}
