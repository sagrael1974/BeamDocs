package com.rafaelpaula.beamdocs.testutils.common.quality

/** R0 measurements, kept separate from the established 480-case smoke baseline. */
object ImageSmokeRevisionTemplates {
    val templates: List<ImageSmokeTemplate> by lazy {
        listOf(
            Layout("correction", QualityLanguage.PL, "INVOICE", "invoice", "Faktura korygująca",
                "Faktura korygująca nr KOR/27/2026", "Kestrel Media Sp. z o.o.", "Nabywca",
                "Do zapłaty: EUR 1284,50"),
            Layout("amendment", QualityLanguage.DE, "OFFICIAL_LETTER", null, "Änderungsbescheid",
                "Änderungsbescheid", "Stadtverwaltung Korvano", "Verwaltungsgebäude",
                "Hiermit wird die bisherige Entscheidung geändert."),
            Layout("card", QualityLanguage.DE, "BANK", "bank", "Kreditkartenabrechnung",
                "Kreditkartenabrechnung", "Lunaro Bank AG", "Abrechnung der monatlichen",
                "Gesamtbetrag: EUR 1284,50"),
            Layout("return", QualityLanguage.DE, "OTHER", null, null,
                "RÜCKSENDUNG", "ARVO", "ZXQ928374650", "Bitte das Paket hier abgeben.")
        ).flatMapIndexed { index, layout ->
            listOf("normal", "large_distractor", "below_crop").mapIndexed { variantIndex, variant ->
                val lines = listOf(
                    ImageSmokeLine(layout.issuer, 12f, bold = true),
                    ImageSmokeLine(layout.distractor, if (variant == "large_distractor") 26f else 11f, bold = true),
                    ImageSmokeLine(layout.heading, 18f, bold = true,
                        gapBeforePt = if (variant == "below_crop") 260f else 20f),
                    ImageSmokeLine(layout.body, 10f, gapBeforePt = 16f)
                )
                val id = "r0_${layout.id}_$variant"
                ImageSmokeTemplate(
                    id = id,
                    fixture = NameQualityFixture(
                        id = "name_$id", familyId = "r0_${layout.id}", split = QualitySplit.IMAGE_SMOKE,
                        language = layout.language, scenario = null, typeKey = layout.type,
                        expectedName = if (layout.title == null) ExpectedName.NoSuggestion else ExpectedName.ConcreteTitle,
                        title = layout.title, issuer = layout.issuer,
                        forbidden = if (layout.id == "return") listOf(
                            ForbiddenValue(ForbiddenClass.IDENTIFIER, layout.distractor)
                        ) else emptyList(),
                        text = lines.joinToString("\n") { it.text }
                    ),
                    categoryKey = layout.category, seed = 20260930L + index * 3 + variantIndex, layout = lines
                )
            }
        }
    }

    val cases: List<ImageSmokeCase> by lazy {
        templates.flatMap { template -> ImageSmokeRendering.entries.map { ImageSmokeCase(template, it) } }
    }

    private data class Layout(
        val id: String, val language: QualityLanguage, val type: String, val category: String?,
        val title: String?, val heading: String, val issuer: String, val distractor: String, val body: String
    )
}
