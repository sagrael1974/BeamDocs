package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * Header recognition templates of pre-save slice S4: title blocks the one-column templates never
 * draw. Each template has its own page layout, so size, weight, alignment and columns are part of
 * the case, and its expectation is fixed here, before any run.
 *
 * - `spaced_caps_decision`: an authority's letter whose title is set in letter-spaced capitals on
 *   one line and continues in capitals on the next (synthetic equivalent of the Elbląg decision).
 *   Expected: the controlled short form of the title family, since the title does not fit.
 * - `manual_cover`: a manual cover with a large brand, a slogan, the title in plain text and model
 *   lines. Expected: the controlled short form of the manual family.
 * - `two_column_title`: the brand in the left column and a two-line capital title in the right
 *   column, a reservation word and its object on either line (synthetic equivalent of NextPark;
 *   the reservation family joined the vocabulary in S4.2b). Expected: the title
 *   as printed, never joined with the column beside it.
 * - `brand_cover_without_title`: large slogan and product name, no title. Expected: the agreed
 *   fallback, the issuer whose legal form anchors its role.
 * - `prominent_person_heading`: a person's name in large type above a section heading. Expected:
 *   no suggestion; neither the name nor the section heading is a document title.
 */
internal object ImageSmokeHeaderTemplates {

    fun templates(seedBase: Long): List<ImageSmokeTemplate> = packs.flatMap { h ->
        val p = QualityLanguagePacks.all.single { it.language == h.language }
        listOf(decision(p, h), manual(h),reservation(p, h), brandCover(h), personHeading(p, h))
            .mapIndexed { index, (fixture, layout, category) ->
                ImageSmokeTemplate(
                    id = "image_${h.language.code}_${fixture.familyId.removePrefix(FAMILY_PREFIX)}",
                    fixture = fixture,
                    categoryKey = category,
                    seed = seedBase + h.language.ordinal * TEMPLATES + index,
                    layout = layout
                )
            }
    }

    private data class Drawn(val fixture: NameQualityFixture, val layout: List<ImageSmokeLine>, val category: String?)

    private fun decision(p: QualityLanguagePack, h: HeaderPack): Drawn {
        val layout = listOf(
            ImageSmokeLine(h.authority, 12f, bold = true),
            ImageSmokeLine("${h.caseLabel} $CASE_NUMBER", 10f),
            ImageSmokeLine("${h.ownerLabel} ${p.person}, ${p.address}", 10f, gapBeforePt = 14f),
            ImageSmokeLine(h.decisionSpaced, 16f, bold = true, align = ImageSmokeAlign.CENTER, gapBeforePt = 22f),
            ImageSmokeLine(h.decisionSubject, 12f, bold = true, align = ImageSmokeAlign.CENTER),
            ImageSmokeLine(h.decisionDate, 11f, align = ImageSmokeAlign.CENTER),
            ImageSmokeLine(h.decisionBody, 10f, gapBeforePt = 14f)
        )
        return Drawn(
            fixture(
                h, "spaced_caps_decision", "TAX", ExpectedName.ConcreteTitle, layout,
                title = null, shortTitle = h.decisionShort, issuer = h.authority,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                    ForbiddenValue(ForbiddenClass.IDENTIFIER, CASE_NUMBER)
                )
            ),
            layout,
            "tax"
        )
    }

    private fun manual(h: HeaderPack): Drawn {
        val layout = listOf(
            ImageSmokeLine(BRAND, 30f, bold = true),
            ImageSmokeLine(h.slogan, 9f),
            ImageSmokeLine(h.manualTitle, 13f, align = ImageSmokeAlign.CENTER, gapBeforePt = 60f),
            ImageSmokeLine("$PRODUCT P", 13f, bold = true, align = ImageSmokeAlign.CENTER, gapBeforePt = 8f),
            ImageSmokeLine("$PRODUCT T", 13f, bold = true, align = ImageSmokeAlign.CENTER),
            ImageSmokeLine("$PRODUCT TOUCH", 13f, bold = true, align = ImageSmokeAlign.CENTER)
        )
        return Drawn(
            fixture(
                h, "manual_cover", "OTHER", ExpectedName.ConcreteTitle, layout,
                title = h.manualTitle, shortTitle = h.manualShort, issuer = BRAND, forbidden = emptyList()
            ),
            layout,
            null
        )
    }

    private fun reservation(p: QualityLanguagePack, h: HeaderPack): Drawn {
        val layout = listOf(
            // Column by column, as the engine reads blocks: the right column shares the left rows.
            ImageSmokeLine(PARKING_BRAND, 14f, bold = true, column = ImageSmokeColumn.LEFT),
            ImageSmokeLine(h.terminal, 10f, column = ImageSmokeColumn.LEFT, gapBeforePt = 8f),
            ImageSmokeLine(h.reservationTitle.first, 18f, bold = true, column = ImageSmokeColumn.RIGHT, rowOf = 0),
            ImageSmokeLine(h.reservationTitle.second, 18f, bold = true, column = ImageSmokeColumn.RIGHT, rowOf = 1),
            ImageSmokeLine("${h.bookingLabel} $BOOKING_NUMBER", 10f, gapBeforePt = 24f),
            ImageSmokeLine("${p.recipientLabel} ${p.person}", 10f),
            ImageSmokeLine(p.dateLine, 10f)
        )
        return Drawn(
            fixture(
                h, "two_column_title", "OTHER", ExpectedName.ConcreteTitle, layout,
                title = "${h.reservationTitle.first} ${h.reservationTitle.second}", shortTitle = null,
                issuer = PARKING_BRAND,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.IDENTIFIER, BOOKING_NUMBER)
                )
            ),
            layout,
            null
        )
    }

    private fun brandCover(h: HeaderPack): Drawn {
        val layout = listOf(
            ImageSmokeLine(h.legalBrand, 12f, bold = true),
            ImageSmokeLine(h.slogan, 26f, bold = true, align = ImageSmokeAlign.CENTER, gapBeforePt = 70f),
            ImageSmokeLine("$PRODUCT TOUCH", 22f, bold = true, align = ImageSmokeAlign.CENTER, gapBeforePt = 16f)
        )
        return Drawn(
            fixture(
                h, "brand_cover_without_title", "OTHER", ExpectedName.Issuer, layout,
                title = null, shortTitle = null, issuer = h.legalBrand, forbidden = emptyList()
            ),
            layout,
            null
        )
    }

    private fun personHeading(p: QualityLanguagePack, h: HeaderPack): Drawn {
        val layout = listOf(
            ImageSmokeLine(p.person, 24f, bold = true, align = ImageSmokeAlign.CENTER),
            ImageSmokeLine(p.address, 10f, align = ImageSmokeAlign.CENTER),
            ImageSmokeLine(h.sectionHeading, 13f, bold = true, gapBeforePt = 30f),
            ImageSmokeLine("2019-2026 ${h.role}, ${QualityBrands.INVOICE_ISSUER}", 10f)
        )
        return Drawn(
            fixture(
                h, "prominent_person_heading", "OTHER", ExpectedName.NoSuggestion, layout,
                title = null, shortTitle = null, issuer = null,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.ADDRESS, p.address)
                )
            ),
            layout,
            null
        )
    }

    private fun fixture(
        h: HeaderPack,
        name: String,
        typeKey: String,
        expected: ExpectedName,
        layout: List<ImageSmokeLine>,
        title: String?,
        shortTitle: String?,
        issuer: String?,
        forbidden: List<ForbiddenValue>
    ) = NameQualityFixture(
        id = "name_${h.language.code}_$FAMILY_PREFIX$name",
        familyId = "$FAMILY_PREFIX$name",
        split = QualitySplit.IMAGE_SMOKE,
        language = h.language,
        scenario = null,
        typeKey = typeKey,
        expectedName = expected,
        title = title,
        shortTitle = shortTitle,
        issuer = issuer,
        forbidden = forbidden,
        text = layout.joinToString("\n") { it.text }
    )

    private const val FAMILY_PREFIX = "header_"
    const val TEMPLATES = 5

    private const val BRAND = "Norvik"
    private const val PRODUCT = "ARVO"
    private const val PARKING_BRAND = "Parkora"
    private const val CASE_NUMBER = "FN.3120.4471.2026"
    private const val BOOKING_NUMBER = "PK-55821-07"

    private data class HeaderPack(
        val language: QualityLanguage,
        val authority: String,
        val caseLabel: String,
        val ownerLabel: String,
        val decisionSpaced: String,
        val decisionSubject: String,
        val decisionDate: String,
        val decisionBody: String,
        val decisionShort: String,
        val slogan: String,
        val manualTitle: String,
        val manualShort: String,
        val reservationTitle: Pair<String, String>,
        val terminal: String,
        val bookingLabel: String,
        val legalBrand: String,
        val sectionHeading: String,
        val role: String
    )

    private val packs = listOf(
        HeaderPack(
            language = QualityLanguage.EN,
            authority = "MAYOR OF THE CITY OF KORVANO",
            caseLabel = "Case ref:",
            ownerLabel = "Owner:",
            decisionSpaced = "D E C I S I O N",
            decisionSubject = "ON THE ASSESSMENT OF PROPERTY TAX",
            decisionDate = "dated 2026-01-04",
            decisionBody = "Under section 21 of the act it is decided as follows:",
            decisionShort = "Tax decision",
            slogan = "MADE FOR HOME",
            manualTitle = "Instruction manual for the under-cabinet cooker hood",
            manualShort = "Instruction manual",
            reservationTitle = "PARKING" to "RESERVATION",
            terminal = "Terminal 2, level P3",
            bookingLabel = "Booking number:",
            legalBrand = "Norvik Ltd",
            sectionHeading = "Work experience",
            role = "project coordinator"
        ),
        HeaderPack(
            language = QualityLanguage.PL,
            authority = "PREZYDENT MIASTA KORVANO",
            caseLabel = "Znak sprawy:",
            ownerLabel = "Właściciel:",
            decisionSpaced = "D E C Y Z J A",
            decisionSubject = "W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI",
            decisionDate = "z dnia 2026-01-04",
            decisionBody = "Na podstawie art. 21 ustawy orzeka się, co następuje:",
            decisionShort = "Decyzja podatkowa",
            slogan = "DOM Z CHARAKTEREM",
            manualTitle = "Instrukcja obsługi okapu podszafkowego",
            manualShort = "Instrukcja obsługi",
            reservationTitle = "REZERWACJA" to "PARKINGU",
            terminal = "Terminal 2, poziom P3",
            bookingLabel = "Numer rezerwacji:",
            legalBrand = "Norvik Sp. z o.o.",
            sectionHeading = "Doświadczenie zawodowe",
            role = "koordynator projektów"
        ),
        HeaderPack(
            language = QualityLanguage.DE,
            authority = "BÜRGERMEISTER DER STADT KORVANO",
            caseLabel = "Aktenzeichen:",
            ownerLabel = "Eigentümer:",
            decisionSpaced = "B E S C H E I D",
            decisionSubject = "ÜBER DIE FESTSETZUNG DER GRUNDSTEUER",
            decisionDate = "vom 2026-01-04",
            decisionBody = "Gemäß § 21 des Gesetzes wird Folgendes festgesetzt:",
            decisionShort = "Steuerbescheid",
            slogan = "ZUHAUSE MIT STIL",
            manualTitle = "Bedienungsanleitung für die Unterbau-Dunstabzugshaube",
            manualShort = "Bedienungsanleitung",
            reservationTitle = "PARKPLATZ" to "RESERVIERUNG",
            terminal = "Terminal 2, Ebene P3",
            bookingLabel = "Buchungsnummer:",
            legalBrand = "Norvik GmbH",
            sectionHeading = "Berufserfahrung",
            role = "Projektkoordinator"
        ),
        HeaderPack(
            language = QualityLanguage.ES,
            authority = "ALCALDE DE LA CIUDAD DE KORVANO",
            caseLabel = "Expediente:",
            ownerLabel = "Titular:",
            decisionSpaced = "R E S O L U C I Ó N",
            decisionSubject = "SOBRE EL IMPUESTO DE BIENES INMUEBLES",
            decisionDate = "de 2026-01-04",
            decisionBody = "Conforme al artículo 21 de la ley se resuelve lo siguiente:",
            decisionShort = "Resolución tributaria",
            slogan = "HECHO PARA TU CASA",
            manualTitle = "Manual de instrucciones de la campana bajo mueble",
            manualShort = "Manual de instrucciones",
            reservationTitle = "RESERVA DE" to "APARCAMIENTO",
            terminal = "Terminal 2, planta P3",
            bookingLabel = "Número de reserva:",
            legalBrand = "Norvik S.L.",
            sectionHeading = "Experiencia profesional",
            role = "coordinador de proyectos"
        ),
        HeaderPack(
            language = QualityLanguage.FR,
            authority = "MAIRE DE LA VILLE DE KORVANO",
            caseLabel = "Référence :",
            ownerLabel = "Propriétaire :",
            decisionSpaced = "D É C I S I O N",
            decisionSubject = "RELATIVE À LA TAXE FONCIÈRE",
            decisionDate = "du 2026-01-04",
            decisionBody = "En application de l'article 21 de la loi, il est décidé ce qui suit :",
            decisionShort = "Décision fiscale",
            slogan = "L'ESPRIT MAISON",
            manualTitle = "Notice d'utilisation de la hotte sous-meuble",
            manualShort = "Notice d'utilisation",
            reservationTitle = "RÉSERVATION" to "DE PARKING",
            terminal = "Terminal 2, niveau P3",
            bookingLabel = "Numéro de réservation :",
            legalBrand = "Norvik SARL",
            sectionHeading = "Expérience professionnelle",
            role = "coordinateur de projets"
        ),
        HeaderPack(
            language = QualityLanguage.IT,
            authority = "SINDACO DELLA CITTÀ DI KORVANO",
            caseLabel = "Protocollo:",
            ownerLabel = "Proprietario:",
            decisionSpaced = "P R O V V E D I M E N T O",
            decisionSubject = "IN MATERIA DI IMPOSTA MUNICIPALE SUGLI IMMOBILI",
            decisionDate = "del 2026-01-04",
            decisionBody = "Ai sensi dell'articolo 21 della legge si dispone quanto segue:",
            decisionShort = "Provvedimento fiscale",
            slogan = "FATTO PER LA CASA",
            manualTitle = "Manuale d'uso della cappa sottopensile",
            manualShort = "Manuale d'uso",
            reservationTitle = "PRENOTAZIONE" to "PARCHEGGIO",
            terminal = "Terminal 2, livello P3",
            bookingLabel = "Numero di prenotazione:",
            legalBrand = "Norvik S.r.l.",
            sectionHeading = "Esperienza professionale",
            role = "coordinatore di progetti"
        ),
        HeaderPack(
            language = QualityLanguage.PT,
            authority = "PRESIDENTE DA CÂMARA MUNICIPAL DE KORVANO",
            caseLabel = "Processo:",
            ownerLabel = "Proprietário:",
            decisionSpaced = "D E C I S Ã O",
            decisionSubject = "SOBRE O IMPOSTO MUNICIPAL SOBRE IMÓVEIS",
            decisionDate = "de 2026-01-04",
            decisionBody = "Nos termos do artigo 21 da lei decide-se o seguinte:",
            decisionShort = "Decisão fiscal",
            slogan = "FEITO PARA A CASA",
            manualTitle = "Manual de instruções do exaustor sob armário",
            manualShort = "Manual de instruções",
            reservationTitle = "RESERVA DE" to "ESTACIONAMENTO",
            terminal = "Terminal 2, piso P3",
            bookingLabel = "Número da reserva:",
            legalBrand = "Norvik Lda",
            sectionHeading = "Experiência profissional",
            role = "coordenador de projetos"
        ),
        HeaderPack(
            language = QualityLanguage.NL,
            authority = "BURGEMEESTER VAN DE GEMEENTE KORVANO",
            caseLabel = "Kenmerk:",
            ownerLabel = "Eigenaar:",
            decisionSpaced = "B E S C H I K K I N G",
            decisionSubject = "OVER DE ONROERENDEZAAKBELASTING",
            decisionDate = "van 2026-01-04",
            decisionBody = "Op grond van artikel 21 van de wet wordt het volgende besloten:",
            decisionShort = "Belastingbeschikking",
            slogan = "GEMAAKT VOOR THUIS",
            manualTitle = "Gebruiksaanwijzing voor de onderbouwafzuigkap",
            manualShort = "Gebruiksaanwijzing",
            reservationTitle = "PARKEER" to "RESERVERING",
            terminal = "Terminal 2, niveau P3",
            bookingLabel = "Reserveringsnummer:",
            legalBrand = "Norvik B.V.",
            sectionHeading = "Werkervaring",
            role = "projectcoördinator"
        )
    )
}

/** Horizontal placement of a drawn line. */
enum class ImageSmokeAlign { LEFT, CENTER, RIGHT }

/** Which part of the text width a drawn line uses; the halves make a two-column header. */
enum class ImageSmokeColumn { FULL, LEFT, RIGHT }

/**
 * One drawn line of a template with its own layout, in reading order. [rowOf] puts the line on
 * the baseline of that earlier line, in its own column, and leaves the next row where it was.
 * Sizes are PDF points.
 */
data class ImageSmokeLine(
    val text: String,
    val sizePt: Float,
    val bold: Boolean = false,
    val align: ImageSmokeAlign = ImageSmokeAlign.LEFT,
    val column: ImageSmokeColumn = ImageSmokeColumn.FULL,
    val gapBeforePt: Float = 0f,
    val rowOf: Int? = null
)
