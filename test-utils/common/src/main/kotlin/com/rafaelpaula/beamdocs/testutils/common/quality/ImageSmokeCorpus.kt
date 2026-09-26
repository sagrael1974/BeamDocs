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
        QualityLanguage.entries.flatMap { language ->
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
    }

    val cases: List<ImageSmokeCase> by lazy {
        templates.flatMap { template -> ImageSmokeRendering.entries.map { ImageSmokeCase(template, it) } }
    }

    /** Fixed so a rerun draws the same noise; recorded in the manifest. */
    const val SEED_BASE = 20260926L
}

data class ImageSmokeTemplate(
    val id: String,
    val fixture: NameQualityFixture,
    val categoryKey: String,
    val seed: Long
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
            categoryKey = template.categoryKey,
            highConfidence = true,
            library = FolderLibrary(FolderLibraryKind.EMPTY, emptyList()),
            expected = ExpectedFolder.ProposedCategory(template.categoryKey)
        )
}
