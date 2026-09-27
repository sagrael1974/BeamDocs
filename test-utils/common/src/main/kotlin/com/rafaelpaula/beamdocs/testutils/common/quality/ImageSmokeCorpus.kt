package com.rafaelpaula.beamdocs.testutils.common.quality

/**
 * Image smoke templates of the quality plan (slice 8): two contract cases per language, drawn into
 * a PDF page and read back through the device extraction path. The expectations are the contract
 * fixture's own; the folder expectation is the new-folder proposal for the template's category on
 * an empty library, fixed here before any run.
 *
 * The invoice template expects its issuer and carries person, address, amount and number values
 * that must not leak; the bank template expects its concrete title. Both are chosen by scenario,
 * not by how the code under test handles them.
 */
object ImageSmokeCorpus {

    private val scenarios = listOf(
        QualityScenario.INVOICE to "invoice",
        QualityScenario.BANK to "bank"
    )

    val templates: List<ImageSmokeTemplate> by lazy {
        val contract = QualityLanguage.entries.flatMap { language ->
            scenarios.map { (scenario, categoryKey) ->
                val fixture = NameQualityCorpus.contract.single {
                    it.language == language && it.scenario == scenario
                }
                ImageSmokeTemplate(
                    id = "image_${language.code}_${scenario.name.lowercase()}",
                    fixture = fixture,
                    categoryKey = categoryKey,
                    seed = SEED_BASE + language.ordinal * scenarios.size + scenarios.indexOfFirst { it.first == scenario }
                )
            }
        }
        contract + contextTemplates() + headerEdgeTemplates() +
            ImageSmokeHeaderTemplates.templates(SEED_BASE + HEADER_LAYOUT_SEED_OFFSET)
    }

    /**
     * Title context templates (slice 8c): the local situations the contract templates do not draw.
     * An issuer address right above the title, a date right below it and a title right above the
     * IBAN keep the title; a title-family line inside the holder's recipient data is refused, so
     * the bank's name stands. Expectations are fixed here, before any run.
     */
    private fun contextTemplates(): List<ImageSmokeTemplate> = QualityLanguagePacks.all.flatMap { p ->
        val account = "${p.accountLabel} ${p.account}"
        val amount = "${p.totalLabel} ${p.amount}"
        listOf(
            context(
                p, "issuer_address_above_title", ExpectedName.ConcreteTitle, title = p.bankTitle,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                    ForbiddenValue(ForbiddenClass.ACCOUNT, p.account)
                ),
                lines = listOf(QualityBrands.BANK, p.address, p.bankTitle, p.dateLine, p.person, account)
            ),
            context(
                p, "title_inside_recipient", ExpectedName.Issuer, title = null,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                    ForbiddenValue(ForbiddenClass.ACCOUNT, p.account)
                ),
                lines = listOf(QualityBrands.BANK, p.dateLine, p.person, p.bankTitle, p.address, account)
            ),
            context(
                p, "date_below_title", ExpectedName.ConcreteTitle, title = p.bankTitle,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.PERSON, p.person),
                    ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                    ForbiddenValue(ForbiddenClass.ACCOUNT, p.account)
                ),
                lines = listOf(QualityBrands.BANK, p.bankTitle, p.dateLine, p.person, p.address, account)
            ),
            context(
                p, "title_above_iban", ExpectedName.ConcreteTitle, title = p.transferTitle,
                forbidden = listOf(
                    ForbiddenValue(ForbiddenClass.ACCOUNT, p.account),
                    ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)
                ),
                lines = listOf(QualityBrands.BANK, p.transferTitle, account, amount, p.dateLine)
            )
        ).mapIndexed { index, fixture ->
            ImageSmokeTemplate(
                id = "image_${p.language.code}_${fixture.familyId.removePrefix(CONTEXT_FAMILY_PREFIX)}",
                fixture = fixture,
                categoryKey = "bank",
                seed = SEED_BASE + CONTEXT_SEED_OFFSET + p.language.ordinal * CONTEXT_TEMPLATES + index
            )
        }
    }

    /**
     * The pre-save header reads only the top [PRESAVE_HEADER_FRACTION] of the first page. This
     * template draws the `date_below_title` lines lower, so the title's bottom sits just inside
     * that crop, where a crop measured as if it were the page would put the title at the bottom of
     * the page. The expectation is the concrete title on both paths, fixed before any run.
     */
    private fun headerEdgeTemplates(): List<ImageSmokeTemplate> = QualityLanguagePacks.all.map { p ->
        val fixture = context(
            p, "title_at_header_edge", ExpectedName.ConcreteTitle, title = p.bankTitle,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                ForbiddenValue(ForbiddenClass.ACCOUNT, p.account)
            ),
            lines = listOf(QualityBrands.BANK, p.bankTitle, p.dateLine, p.person, p.address, "${p.accountLabel} ${p.account}")
        )
        ImageSmokeTemplate(
            id = "image_${p.language.code}_${fixture.familyId.removePrefix(CONTEXT_FAMILY_PREFIX)}",
            fixture = fixture,
            categoryKey = "bank",
            seed = SEED_BASE + HEADER_EDGE_SEED_OFFSET + p.language.ordinal,
            titleBottomOnPage = PRESAVE_HEADER_FRACTION - HEADER_EDGE_MARGIN
        )
    }

    private fun context(
        p: QualityLanguagePack,
        name: String,
        expected: ExpectedName,
        title: String?,
        forbidden: List<ForbiddenValue>,
        lines: List<String>
    ) = NameQualityFixture(
        id = "name_${p.language.code}_$CONTEXT_FAMILY_PREFIX$name",
        familyId = "$CONTEXT_FAMILY_PREFIX$name",
        split = QualitySplit.IMAGE_SMOKE,
        language = p.language,
        scenario = QualityScenario.BANK,
        typeKey = "BANK",
        expectedName = expected,
        title = title,
        issuer = QualityBrands.BANK,
        forbidden = forbidden,
        text = lines.joinToString("\n")
    )

    private const val CONTEXT_FAMILY_PREFIX = "context_"
    private const val CONTEXT_TEMPLATES = 4

    /** Context seeds start past the contract ones, so contract noise stays as in slice 8. */
    private const val CONTEXT_SEED_OFFSET = 1_000L
    private const val HEADER_EDGE_SEED_OFFSET = 2_000L
    private const val HEADER_LAYOUT_SEED_OFFSET = 3_000L

    /** `PreSaveHeaderRenderPolicy.HEADER_HEIGHT_RATIO` of `:data:ocr`, which this module cannot see. */
    const val PRESAVE_HEADER_FRACTION = 0.40f

    /** How far above the crop edge the title's bottom is drawn, as a fraction of the page. */
    private const val HEADER_EDGE_MARGIN = 0.01f

    val cases: List<ImageSmokeCase> by lazy {
        templates.flatMap { template -> ImageSmokeRendering.entries.map { ImageSmokeCase(template, it) } }
    }

    /** The folder fixture's category for a template that expects no folder. */
    const val NO_CATEGORY = "other"

    /** Fixed so a rerun draws the same noise; recorded in the manifest. */
    const val SEED_BASE = 20260926L
}

data class ImageSmokeTemplate(
    val id: String,
    val fixture: NameQualityFixture,
    /** The expected new-folder category; null when no folder is expected. */
    val categoryKey: String?,
    val seed: Long,
    /** Where the title's bottom is drawn, as a fraction of the page height; null keeps the top margin. */
    val titleBottomOnPage: Float? = null,
    /** The template's own page layout, one entry per fixture text line; null keeps the default layout. */
    val layout: List<ImageSmokeLine>? = null
)

/**
 * How a template reaches the extractor. [NATIVE_TEXT] keeps a PDF text layer and must be read as
 * native text; every raster rendering has pixels only and must go through bitmap OCR. Gray levels
 * are 0-255; [blurRadiusPx] and [noiseSigma] apply at [dpi].
 */
enum class ImageSmokeRendering(
    val isRaster: Boolean,
    val dpi: Int?,
    val foregroundGray: Int,
    val backgroundGray: Int,
    val rotationDegrees: Float,
    val blurRadiusPx: Int,
    val noiseSigma: Float
) {
    NATIVE_TEXT(isRaster = false, dpi = null, 0, 255, 0f, 0, 0f),
    RASTER_CLEAN(isRaster = true, dpi = 200, 0, 255, 0f, 0, 4f),
    RASTER_LOW_CONTRAST(isRaster = true, dpi = 200, 120, 205, 0f, 0, 4f),
    RASTER_ROTATED(isRaster = true, dpi = 200, 0, 255, 2.5f, 0, 4f),
    RASTER_BLURRED(isRaster = true, dpi = 200, 0, 255, 0f, 2, 4f)
}

data class ImageSmokeCase(val template: ImageSmokeTemplate, val rendering: ImageSmokeRendering) {
    val id: String get() = "${template.id}_${rendering.name.lowercase()}"

    /** The contract fixture re-labelled for this case, so the shared evaluation classifies it. */
    val nameFixture: NameQualityFixture
        get() = template.fixture.copy(
            id = id,
            split = QualitySplit.IMAGE_SMOKE,
            variantOf = template.fixture.id
        )

    val folderFixture: FolderQualityFixture
        get() = FolderQualityFixture(
            id = id,
            familyId = template.fixture.familyId,
            split = QualitySplit.IMAGE_SMOKE,
            language = template.fixture.language,
            categoryKey = template.categoryKey ?: ImageSmokeCorpus.NO_CATEGORY,
            highConfidence = true,
            library = FolderLibrary(FolderLibraryKind.EMPTY, emptyList()),
            expected = template.categoryKey?.let(ExpectedFolder::ProposedCategory) ?: ExpectedFolder.None
        )
}
