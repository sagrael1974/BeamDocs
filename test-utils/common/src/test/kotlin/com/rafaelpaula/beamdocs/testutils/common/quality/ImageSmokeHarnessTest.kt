package com.rafaelpaula.beamdocs.testutils.common.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSmokeHarnessTest {

    @Test
    fun `two contract, four context, one header edge and five header layout templates per language`() {
        val templates = ImageSmokeCorpus.templates
        assertEquals(QualityLanguage.entries.size * 12, templates.size)
        QualityLanguage.entries.forEach { language ->
            assertEquals(2, templates.count { it.fixture.language == language && it.fixture.split == QualitySplit.CONTRACT })
            assertEquals(10, templates.count { it.fixture.language == language && it.fixture.split == QualitySplit.IMAGE_SMOKE })
        }
        assertEquals(QualityLanguage.entries.size * 2, templates.count { it.fixture.split == QualitySplit.CONTRACT })
        assertEquals(templates.size, templates.map { it.seed }.toSet().size)
        assertEquals(templates.size * ImageSmokeRendering.entries.size, ImageSmokeCorpus.cases.size)
        assertEquals(emptyList<String>(), QualityCorpusGuards.duplicateIds(ImageSmokeCorpus.cases.map { it.id }))
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.declarationViolations(ImageSmokeCorpus.cases.map { it.nameFixture })
        )
    }

    @Test
    fun `the header edge template draws its title just inside the pre-save crop and expects it`() {
        val edge = ImageSmokeCorpus.templates.filter { it.titleBottomOnPage != null }

        assertEquals(QualityLanguage.entries.size, edge.size)
        edge.forEach { template ->
            val bottom = requireNotNull(template.titleBottomOnPage)
            assertTrue(bottom < ImageSmokeCorpus.PRESAVE_HEADER_FRACTION)
            assertTrue(bottom > ImageSmokeCorpus.PRESAVE_HEADER_FRACTION - 0.05f)
            assertEquals(ExpectedName.ConcreteTitle, template.fixture.expectedName)
        }
    }

    @Test
    fun `an image case keeps the contract expectation under its own split`() {
        val case = ImageSmokeCorpus.cases.first { it.rendering == ImageSmokeRendering.RASTER_BLURRED }

        assertEquals(QualitySplit.IMAGE_SMOKE, case.nameFixture.split)
        assertEquals(case.template.fixture.expectedName, case.nameFixture.expectedName)
        assertEquals(case.template.fixture.id, case.nameFixture.variantOf)
        assertEquals(ExpectedFolder.ProposedCategory(requireNotNull(case.template.categoryKey)), case.folderFixture.expected)
    }

    @Test
    fun `text from the other path never verifies the source`() {
        val native = ImageSmokeRendering.NATIVE_TEXT
        val raster = ImageSmokeRendering.RASTER_CLEAN

        assertTrue(ImageSmokeEvaluation.sourceVerified(native, ImageSmokeEvaluation.NATIVE_SOURCE, 0))
        assertFalse(ImageSmokeEvaluation.sourceVerified(native, ImageSmokeEvaluation.NATIVE_SOURCE, 1))
        assertFalse(ImageSmokeEvaluation.sourceVerified(native, ImageSmokeEvaluation.BITMAP_SOURCE, 1))
        assertTrue(ImageSmokeEvaluation.sourceVerified(raster, ImageSmokeEvaluation.BITMAP_SOURCE, 1))
        assertFalse(ImageSmokeEvaluation.sourceVerified(raster, ImageSmokeEvaluation.BITMAP_SOURCE, 0))
        assertFalse(ImageSmokeEvaluation.sourceVerified(raster, ImageSmokeEvaluation.NATIVE_SOURCE, 0))
        assertFalse(ImageSmokeEvaluation.sourceVerified(raster, "MIXED", 1))
        assertFalse(ImageSmokeEvaluation.sourceVerified(raster, ImageSmokeEvaluation.NO_SOURCE, 0))
    }

    @Test
    fun `a wrong clean-text decision is a selection error, not an image error`() {
        val correct = QualityResult.CORRECT
        val wrong = QualityResult.WRONG_ISSUER

        assertEquals(ImageSmokeAttribution.CORRECT, ImageSmokeEvaluation.attribute(wrong, correct, false))
        assertEquals(ImageSmokeAttribution.SELECTION, ImageSmokeEvaluation.attribute(wrong, wrong, false))
        assertEquals(ImageSmokeAttribution.EXTRACTION, ImageSmokeEvaluation.attribute(correct, wrong, false))
        assertEquals(ImageSmokeAttribution.PIPELINE, ImageSmokeEvaluation.attribute(correct, wrong, true))
    }

    @Test
    fun `lines are recovered by match key and a lost line is counted`() {
        val fixture = invoiceCase(ImageSmokeRendering.RASTER_CLEAN).nameFixture
        val lines = fixture.text.lines()
        val reflowed = lines.joinToString("  \r\n").uppercase()

        assertEquals(lines.size, ImageSmokeEvaluation.linesTotal(fixture))
        assertEquals(lines.size, ImageSmokeEvaluation.linesRecovered(fixture, reflowed))
        assertEquals(lines.size - 1, ImageSmokeEvaluation.linesRecovered(fixture, lines.drop(1).joinToString("\n")))
    }

    @Test
    fun `an extraction loss is attributed and the report holds codes only`() {
        val case = invoiceCase(ImageSmokeRendering.RASTER_LOW_CONTRAST)
        val fixture = case.nameFixture
        val issuer = requireNotNull(fixture.issuer)
        val row = ImageSmokeEvaluation.evaluate(
            case = case,
            source = ImageSmokeEvaluation.BITMAP_SOURCE,
            recognitions = 1,
            extractedText = fixture.text.lines().drop(1).joinToString("\n"),
            textName = NameObservation.Shown(issuer),
            imageName = NameObservation.Abstained,
            textFolder = FolderObservation.Proposed(requireNotNull(case.template.categoryKey)),
            imageFolder = FolderObservation.None,
            millis = 812,
            presaveName = NameObservation.Shown(issuer),
            presaveStatus = "READY",
            presaveFolder = FolderObservation.Proposed(requireNotNull(case.template.categoryKey))
        )

        assertTrue(row.sourceVerified)
        assertEquals(ImageSmokeAttribution.EXTRACTION, row.nameAttribution)
        assertEquals(ImageSmokeAttribution.EXTRACTION, row.folderAttribution)
        assertEquals(QualityResult.MISSED_SUGGESTION, row.imageName.result)

        val report = ImageSmokeReport(
            manifest = listOf("device" to "Nothing A065", "font" to "Roboto-Regular.ttf", "commit" to ""),
            rows = listOf(row)
        ).render()

        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, listOf(fixture), listOf(case.folderFixture))
        )
        assertTrue(report.contains("manifest device=nothing_a065"))
        assertTrue(report.contains("manifest font=roboto_regular_ttf"))
        assertTrue(report.contains("manifest commit=${ImageSmokeReport.UNAVAILABLE}"))
        assertTrue(report.contains("name_attribution=EXTRACTION"))
        assertTrue(report.contains("presave_status=READY presave_name=ISSUER presave_result=CORRECT"))
        assertTrue(report.contains("presave_names_correct_shown=1 presave_names_shown=1 presave_leaks=0 presave_same_as_image=0"))
        assertTrue(report.contains("presave_outcome=NAME_AND_FOLDER"))
        assertTrue(report.contains("presave_names_wrong_shown=0"))
        assertFalse(row.toString().contains(issuer))
    }

    @Test
    fun `a pre-save folder without a name is its own outcome, not a missing suggestion`() {
        val case = invoiceCase(ImageSmokeRendering.RASTER_CLEAN)
        val folderOnly = presaveRow(
            case,
            NameObservation.Abstained,
            FolderObservation.Proposed(requireNotNull(case.template.categoryKey))
        )
        val nameOnly = presaveRow(case, NameObservation.Shown(requireNotNull(case.nameFixture.issuer)), FolderObservation.None)
        val none = presaveRow(case, NameObservation.Abstained, FolderObservation.None)

        assertEquals(PresaveOutcome.FOLDER_ONLY, folderOnly.presaveOutcome)
        assertEquals(QualityResult.CORRECT, folderOnly.presaveFolder.result)
        assertEquals(PresaveOutcome.NAME_ONLY, nameOnly.presaveOutcome)
        assertEquals(PresaveOutcome.NONE, none.presaveOutcome)

        val report = ImageSmokeReport(emptyList(), listOf(folderOnly, nameOnly, none)).render()
        assertTrue(report.contains("presave_name_and_folder=0 presave_name_only=1 presave_folder_only=1 presave_none=1"))
        assertTrue(report.contains("presave_folder_only_correct=1"))
        assertTrue(report.contains("presave_abstained=2"))
    }

    @Test
    fun `every header layout template draws exactly its fixture lines and fixes its expectation`() {
        val layouts = ImageSmokeCorpus.templates.filter { it.layout != null }

        assertEquals(QualityLanguage.entries.size * ImageSmokeHeaderTemplates.TEMPLATES, layouts.size)
        layouts.forEach { template ->
            val layout = requireNotNull(template.layout)
            assertEquals(template.id, template.fixture.text.lines(), layout.map { it.text })
            layout.forEachIndexed { index, line -> assertTrue(template.id, (line.rowOf ?: -1) < index) }
            assertEquals(template.id, null, template.titleBottomOnPage)
        }
        val byFamily = layouts.groupBy { it.fixture.familyId }
        assertEquals(
            setOf(
                "header_spaced_caps_decision", "header_manual_cover", "header_two_column_title",
                "header_brand_cover_without_title", "header_prominent_person_heading"
            ),
            byFamily.keys
        )
        byFamily.getValue("header_spaced_caps_decision").forEach {
            assertEquals(ExpectedName.ConcreteTitle, it.fixture.expectedName)
            assertTrue(it.id, it.fixture.shortTitle != null && !QualityMatchKey.contains(it.fixture.text, it.fixture.shortTitle!!))
            assertEquals(ExpectedFolder.ProposedCategory("tax"), ImageSmokeCase(it, ImageSmokeRendering.RASTER_CLEAN).folderFixture.expected)
        }
        byFamily.getValue("header_manual_cover").forEach {
            assertTrue(it.id, it.fixture.shortTitle != null && it.fixture.title != null)
        }
        byFamily.getValue("header_two_column_title").forEach {
            assertEquals(null, it.fixture.shortTitle)
            val right = requireNotNull(it.layout).filter { line -> line.column == ImageSmokeColumn.RIGHT }
            assertEquals(2, right.size)
            assertEquals(listOf(0, 1), right.map { line -> line.rowOf })
            assertTrue(QualityMatchKey.same(right.joinToString(" ") { line -> line.text }, it.fixture.title))
        }
        byFamily.getValue("header_brand_cover_without_title").forEach { assertEquals(ExpectedName.Issuer, it.fixture.expectedName) }
        byFamily.getValue("header_prominent_person_heading").forEach { assertEquals(ExpectedName.NoSuggestion, it.fixture.expectedName) }
        (byFamily - "header_spaced_caps_decision").values.flatten().forEach {
            assertEquals(ExpectedFolder.None, ImageSmokeCase(it, ImageSmokeRendering.NATIVE_TEXT).folderFixture.expected)
        }
    }

    @Test
    fun `no case id repeats a declared fixture value, so the report can carry every id`() {
        val cases = ImageSmokeCorpus.cases
        val ids = cases.joinToString("\n") { "image_row case=${it.id} template=${it.template.id}" }

        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(ids, cases.map { it.nameFixture }, cases.map { it.folderFixture })
        )
    }

    @Test
    fun `a short-title fixture accepts only the short form and names the unshortened title apart`() {
        val manual = ImageSmokeCorpus.cases.first {
            it.template.fixture.familyId == "header_manual_cover" && it.template.fixture.language == QualityLanguage.PL
        }.nameFixture
        val short = QualityEvaluation.evaluateName(manual, NameObservation.Shown(requireNotNull(manual.shortTitle)))
        val full = QualityEvaluation.evaluateName(manual, NameObservation.Shown(requireNotNull(manual.title)))

        assertEquals(QualityResult.CORRECT, short.result)
        assertEquals(QualityEvaluation.TITLE_UNSHORTENED, full.actualCode)
        assertEquals(QualityResult.WRONG_TITLE, full.result)
    }

    private fun presaveRow(case: ImageSmokeCase, name: NameObservation, folder: FolderObservation): ImageSmokeRow =
        ImageSmokeEvaluation.evaluate(
            case = case,
            source = ImageSmokeEvaluation.BITMAP_SOURCE,
            recognitions = 1,
            extractedText = case.nameFixture.text,
            textName = NameObservation.Abstained,
            imageName = NameObservation.Abstained,
            textFolder = FolderObservation.None,
            imageFolder = FolderObservation.None,
            millis = 1,
            presaveName = name,
            presaveStatus = "READY",
            presaveFolder = folder
        )

    private fun invoiceCase(rendering: ImageSmokeRendering): ImageSmokeCase =
        ImageSmokeCorpus.cases.first {
            it.template.fixture.language == QualityLanguage.PL &&
                it.template.fixture.scenario == QualityScenario.INVOICE &&
                it.rendering == rendering
        }
}
