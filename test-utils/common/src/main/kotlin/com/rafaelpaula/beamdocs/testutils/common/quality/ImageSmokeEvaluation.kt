package com.rafaelpaula.beamdocs.testutils.common.quality

import java.util.Locale

/**
 * Where an image case went wrong, judged against the same fixture read as clean text.
 *
 * - [SELECTION]: the clean text already misses the expectation, so the naming or folder choice
 *   is at fault, not the image.
 * - [EXTRACTION]: the clean text passes, the image does not, and at least one fixture line did
 *   not come back from the page.
 * - [PIPELINE]: the clean text passes and every line came back, yet the image decision differs;
 *   the layout, segmentation or language-detection steps of the device path changed it.
 */
enum class ImageSmokeAttribution {
    CORRECT,
    SELECTION,
    EXTRACTION,
    PIPELINE
}

/**
 * What the pre-save header offers PostScan for one case: a name with a folder, a name alone (a
 * header without a type), a folder alone (a typed header whose name the shared policy withheld),
 * or nothing. A missing name is not a missing suggestion when the folder is still proposed.
 */
enum class PresaveOutcome {
    NAME_AND_FOLDER,
    NAME_ONLY,
    FOLDER_ONLY,
    NONE;

    companion object {
        fun of(name: NameResultRow, folder: FolderResultRow): PresaveOutcome = when {
            name.shown && folder.shown -> NAME_AND_FOLDER
            name.shown -> NAME_ONLY
            folder.shown -> FOLDER_ONLY
            else -> NONE
        }
    }
}

/**
 * One image case. The extracted text is never kept here; only counts and codes are. [textName]
 * and [textFolder] are the clean-text reference for the same fixture. [presaveName] is what the
 * pre-save header offers for the same PDF before it is saved: a separate path that reads less of
 * the page, reported beside the full OCR result and never folded into it.
 */
data class ImageSmokeRow(
    val case: ImageSmokeCase,
    val source: String,
    val recognitions: Int,
    val sourceVerified: Boolean,
    val linesRecovered: Int,
    val linesTotal: Int,
    val textName: NameResultRow,
    val imageName: NameResultRow,
    val nameAttribution: ImageSmokeAttribution,
    val textFolder: FolderResultRow,
    val imageFolder: FolderResultRow,
    val folderAttribution: ImageSmokeAttribution,
    val millis: Long,
    val presaveName: NameResultRow,
    /** The pre-save recognizer's closed status code, such as `READY` or `NO_SIGNAL`. */
    val presaveStatus: String,
    /** The folder category the pre-save header proposes, judged like the full-path folder. */
    val presaveFolder: FolderResultRow
) {
    val presaveOutcome: PresaveOutcome get() = PresaveOutcome.of(presaveName, presaveFolder)

    /** Codes only: a failing assertion must not print extracted text or a suggested name. */
    override fun toString(): String =
        "${case.id} source=$source recognitions=$recognitions verified=$sourceVerified " +
            "name=${imageName.result} presave=${presaveName.result} folder=${imageFolder.result}"
}

object ImageSmokeEvaluation {

    const val NATIVE_SOURCE = "NATIVE_PDF_TEXT"
    const val BITMAP_SOURCE = "OCR"
    const val NO_SOURCE = "NONE"

    /**
     * The text must come from the path the rendering forces: the text layer without any bitmap
     * recognition, or bitmap OCR on a page without one. A result from the other path fails.
     */
    fun sourceVerified(rendering: ImageSmokeRendering, source: String, recognitions: Int): Boolean =
        if (rendering.isRaster) {
            source == BITMAP_SOURCE && recognitions > 0
        } else {
            source == NATIVE_SOURCE && recognitions == 0
        }

    /** Fixture lines found again, by match key, in the extracted text. */
    fun linesRecovered(fixture: NameQualityFixture, extractedText: String): Int =
        fixtureLines(fixture).count { QualityMatchKey.contains(extractedText, it) }

    fun linesTotal(fixture: NameQualityFixture): Int = fixtureLines(fixture).size

    fun attribute(
        textResult: QualityResult,
        imageResult: QualityResult,
        allLinesRecovered: Boolean
    ): ImageSmokeAttribution = when {
        imageResult == QualityResult.CORRECT -> ImageSmokeAttribution.CORRECT
        textResult != QualityResult.CORRECT -> ImageSmokeAttribution.SELECTION
        !allLinesRecovered -> ImageSmokeAttribution.EXTRACTION
        else -> ImageSmokeAttribution.PIPELINE
    }

    fun evaluate(
        case: ImageSmokeCase,
        source: String,
        recognitions: Int,
        extractedText: String,
        textName: NameObservation,
        imageName: NameObservation,
        textFolder: FolderObservation,
        imageFolder: FolderObservation,
        millis: Long,
        presaveName: NameObservation,
        presaveStatus: String,
        presaveFolder: FolderObservation
    ): ImageSmokeRow {
        val nameFixture = case.nameFixture
        val folderFixture = case.folderFixture
        val recovered = linesRecovered(nameFixture, extractedText)
        val total = linesTotal(nameFixture)
        val textNameRow = QualityEvaluation.evaluateName(nameFixture, textName)
        val imageNameRow = QualityEvaluation.evaluateName(nameFixture, imageName)
        val textFolderRow = QualityEvaluation.evaluateFolder(folderFixture, textFolder, emptyList())
        val imageFolderRow = QualityEvaluation.evaluateFolder(folderFixture, imageFolder, emptyList())
        return ImageSmokeRow(
            case = case,
            source = source,
            recognitions = recognitions,
            sourceVerified = sourceVerified(case.rendering, source, recognitions),
            linesRecovered = recovered,
            linesTotal = total,
            textName = textNameRow,
            imageName = imageNameRow,
            nameAttribution = attribute(textNameRow.result, imageNameRow.result, recovered == total),
            textFolder = textFolderRow,
            imageFolder = imageFolderRow,
            folderAttribution = attribute(textFolderRow.result, imageFolderRow.result, recovered == total),
            millis = millis,
            presaveName = QualityEvaluation.evaluateName(nameFixture, presaveName),
            presaveStatus = presaveStatus,
            presaveFolder = QualityEvaluation.evaluateFolder(folderFixture, presaveFolder, emptyList())
        )
    }

    private fun fixtureLines(fixture: NameQualityFixture): List<String> =
        fixture.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * The privacy-safe image smoke report: a manifest of the run, one aggregate per rendering and per
 * language, and one row per case. Rows hold ids, closed codes and counts; manifest values are
 * reduced to `[a-z0-9_]`. Neither extracted text nor any fixture value is rendered.
 */
class ImageSmokeReport(
    private val manifest: List<Pair<String, String>>,
    private val rows: List<ImageSmokeRow>
) {
    fun render(): String = buildString {
        appendLine("IMAGE_SMOKE_REPORT v2")
        manifest.forEach { (key, value) -> appendLine("manifest ${manifestAtom(key)}=${manifestAtom(value)}") }
        ImageSmokeRendering.entries.forEach { rendering ->
            appendLine(aggregate("rendering=${rendering.name}", rows.filter { it.case.rendering == rendering }))
        }
        QualityLanguage.entries.forEach { language ->
            appendLine(aggregate("lang=${language.code}", rows.filter { it.case.template.fixture.language == language }))
        }
        appendLine(aggregate("all", rows))
        rows.forEach { row ->
            appendLine(
                "image_row id=${row.case.id} family=${row.case.template.fixture.familyId} " +
                    "lang=${row.case.template.fixture.language.code} rendering=${row.case.rendering.name} " +
                    "source=${row.source} recognitions=${row.recognitions} source_verified=${row.sourceVerified} " +
                    "lines_recovered=${row.linesRecovered} lines_total=${row.linesTotal} " +
                    "name_expected=${row.imageName.fixture.expectedName.code} " +
                    "name_text=${row.textName.actualCode} name_image=${row.imageName.actualCode} " +
                    "name_result=${row.imageName.result} name_attribution=${row.nameAttribution} " +
                    "leaked=${row.imageName.leaked.map { it.name }.sorted()} " +
                    "presave_status=${row.presaveStatus} presave_name=${row.presaveName.actualCode} presave_result=${row.presaveName.result} " +
                    "presave_leaked=${row.presaveName.leaked.map { it.name }.sorted()} " +
                    "presave_outcome=${row.presaveOutcome} presave_folder=${row.presaveFolder.actualCode} " +
                    "presave_folder_result=${row.presaveFolder.result} " +
                    "folder_expected=${row.imageFolder.fixture.expected.code} " +
                    "folder_text=${row.textFolder.actualCode} folder_image=${row.imageFolder.actualCode} " +
                    "folder_result=${row.imageFolder.result} folder_attribution=${row.folderAttribution} " +
                    "ms=${row.millis}"
            )
        }
    }

    private fun aggregate(label: String, group: List<ImageSmokeRow>): String {
        val names = NameQualityCounts.of(group.map { it.imageName })
        val textNames = NameQualityCounts.of(group.map { it.textName })
        val folders = FolderQualityCounts.of(group.map { it.imageFolder })
        val presave = NameQualityCounts.of(group.map { it.presaveName })
        return "image_group $label cases=${group.size} " +
            "source_verified=${group.count { it.sourceVerified }} " +
            "lines_complete=${group.count { it.linesRecovered == it.linesTotal }} " +
            "names_correct_shown=${names.correctShown} names_text_correct_shown=${textNames.correctShown} " +
            "names_shown=${names.shown} leaks=${names.leaks} " +
            "suggestion_precision=${names.suggestionPrecision.render()} coverage=${names.coverage.render()} " +
            "unsafe_leak_rate=${names.unsafeLeakRate.render()} " +
            "presave_names_correct_shown=${presave.correctShown} presave_names_shown=${presave.shown} " +
            "presave_leaks=${presave.leaks} presave_same_as_image=" +
            "${group.count { it.presaveName.decisionKey == it.imageName.decisionKey }} " +
            "presave_names_wrong_shown=${presave.shown - presave.correctShown} " +
            "presave_coverage=${presave.coverage.render()} presave_abstained=${presave.abstained} " +
            PresaveOutcome.entries.joinToString(" ") { outcome ->
                "presave_${outcome.name.lowercase()}=${group.count { it.presaveOutcome == outcome }}"
            } + " " +
            "presave_folder_only_correct=${group.count {
                it.presaveOutcome == PresaveOutcome.FOLDER_ONLY && it.presaveFolder.result == QualityResult.CORRECT
            }} " +
            "presave_folders_correct=${group.count { it.presaveFolder.result == QualityResult.CORRECT }} " +
            "folders_correct=${group.count { it.imageFolder.result == QualityResult.CORRECT }} " +
            "folders_text_correct=${group.count { it.textFolder.result == QualityResult.CORRECT }} " +
            "folder_decision_precision=${folders.folderDecisionPrecision.render()} " +
            attributionCounts("name", group.map { it.nameAttribution }) + " " +
            attributionCounts("folder", group.map { it.folderAttribution })
    }

    private fun attributionCounts(prefix: String, values: List<ImageSmokeAttribution>): String =
        ImageSmokeAttribution.entries.joinToString(" ") { attribution ->
            "${prefix}_${attribution.name.lowercase()}=${values.count { it == attribution }}"
        }

    companion object {
        private val outsideAtom = Regex("[^a-z0-9_]+")

        /** A manifest key or value as a report atom: lower case, anything else becomes `_`. */
        fun manifestAtom(raw: String): String =
            raw.lowercase(Locale.ROOT).replace(outsideAtom, "_").trim('_').ifEmpty { UNAVAILABLE }

        const val UNAVAILABLE = "unavailable"
    }
}
