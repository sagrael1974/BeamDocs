package com.rafaelpaula.beamdocs.ocr.data

import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderDecision
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderDecisionPolicy
import com.rafaelpaula.beamdocs.folders.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisRequest
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingSettings
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.ocr.data.worker.OcrDocumentAnalysis
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCase
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRendering
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeReport
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRow
import com.rafaelpaula.beamdocs.testutils.common.quality.NameObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private val ocrDispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Image smoke of the OCR naming quality plan (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`,
 * slice 8). Every template of [ImageSmokeCorpus] is drawn once as PDF text and four times as
 * pixels only (clean, low contrast, rotated, blurred), read by the real `OcrManager` and analysed
 * by the production [OcrDocumentAnalysis] (layout, segmentation, ML Kit language detection). The
 * same fixture read as clean text, as the JVM `NameQualityReportTest` reads it, is the reference
 * that separates extraction errors from naming and folder errors. The same PDF is also read by the
 * real pre-save header recognizer, which PostScan shows before the document is saved; its name is
 * reported beside the full OCR result, never in place of it.
 *
 * Hard checks: every case is read through the path its rendering forces, the report is
 * privacy-safe, and no shown name leaks a declared value. Quality numbers are recorded, not
 * enforced. The report goes to logcat under [Tag] (codes and counts only) and, when the runner
 * passes `additionalTestOutputDir`, to a file there.
 *
 * Run it with `scripts/ocr_image_qa.ps1`; it needs a device with API 35 for native text.
 */
@RunWith(AndroidJUnit4::class)
class OcrImageQualitySmokeInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val manager = OcrManager(PrivacyLogger(), ocrDispatchers)
    private val textCleaner = TextCleaner()
    private val languageDetector = AndroidMlKitLanguageDetector(PrivacyLogger(), ocrDispatchers)
    private val presaveRecognizers = mutableMapOf<String, AndroidPreSaveHeaderRecognizer>()

    /**
     * The release `DocumentAnalyzer` (`:app`) with its no-op model classifier and no correction
     * memory: entities, candidates with the detected language, then understanding.
     */
    private val analyzer = object : DocumentIntelligenceAnalyzer {
        private val entityReader = OcrTextEntityReader.default()
        private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
        private val understandingEngine = DocumentUnderstandingEngine(
            ConfidenceScorer(),
            DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
        )

        override fun analyze(request: DocumentAnalysisRequest): DocumentAnalysisResult {
            val candidateSet = candidateExtractor.extract(
                text = request.ocrText,
                detectedEntities = entityReader.read(request.ocrText).entities,
                detectedLanguage = request.detectedLanguage
            )
            return understandingEngine.understand(
                candidateSet = candidateSet,
                namingMode = request.namingMode,
                nameLanguage = request.nameLanguage
            ).analysis
        }
    }

    @Test
    fun everyTemplateIsReadThroughTheForcedPathAndReportedWithoutLeaks() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        assertEquals(
            "The header edge templates must follow the pre-save crop",
            PreSaveHeaderRenderPolicy.HEADER_HEIGHT_RATIO,
            ImageSmokeCorpus.PRESAVE_HEADER_FRACTION
        )
        val font = OcrImageQualityFont.load()
        val pages = OcrImageQualityPages(font)
        val rows = ImageSmokeCorpus.cases.map { case -> run(case, pages) }
        val report = ImageSmokeReport(manifest(font), rows).render()

        publish(report)

        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(
                report,
                ImageSmokeCorpus.cases.map { it.nameFixture },
                ImageSmokeCorpus.cases.map { it.folderFixture }
            )
        )
        assertEquals("Cases read through the wrong path", emptyList<ImageSmokeRow>(), rows.filterNot { it.sourceVerified })
        assertEquals(
            "Shown image names that leak a declared value",
            emptyList<ImageSmokeRow>(),
            rows.filter { it.imageName.leaked.isNotEmpty() }
        )
        assertEquals(
            "Pre-save names that leak a declared value",
            emptyList<ImageSmokeRow>(),
            rows.filter { it.presaveName.leaked.isNotEmpty() }
        )
    }

    private fun run(case: ImageSmokeCase, pages: OcrImageQualityPages): ImageSmokeRow {
        val file = File.createTempFile("ocr-image-qa-", ".pdf", context.cacheDir)
        try {
            pages.write(case, file)
            val recognitions = mutableListOf<OcrExtractionEvent>()
            val observer = object : OcrExtractionObserver {
                override fun record(event: OcrExtractionEvent) {
                    if (event.stage == OcrExtractionStage.PAGE_RECOGNITION_STARTED) {
                        synchronized(recognitions) { recognitions += event }
                    }
                }
            }
            val language = case.template.fixture.language.code
            val start = SystemClock.elapsedRealtime()
            val extraction = runBlocking { manager.extract(file.absolutePath, observer) }
            val imageAnalysis = extraction?.let {
                runBlocking { productionAnalysis(language).analyze(it, CreatedAt) {}.analysis }
            }
            val millis = SystemClock.elapsedRealtime() - start
            val presave = runBlocking { presaveRecognizer(language).recognizeReadablePdf(file, CreatedAt) }
            val textAnalysis = analyzer.analyze(
                DocumentAnalysisRequest(
                    ocrText = textCleaner.cleanToDocumentText(case.template.fixture.text),
                    createdAtMillis = CreatedAt,
                    nameLanguage = language
                )
            )
            return ImageSmokeEvaluation.evaluate(
                case = case,
                source = extraction?.source?.name ?: ImageSmokeEvaluation.NO_SOURCE,
                recognitions = synchronized(recognitions) { recognitions.size },
                extractedText = extraction?.text.orEmpty(),
                textName = nameObservation(textAnalysis),
                imageName = imageAnalysis?.let(::nameObservation) ?: NameObservation.ExtractionError,
                textFolder = folderObservation(textAnalysis),
                imageFolder = imageAnalysis?.let(::folderObservation) ?: FolderObservation.None,
                millis = millis,
                presaveName = presaveObservation(presave),
                presaveStatus = presave.status.name,
                presaveFolder = presaveFolderObservation(presave)
            )
        } finally {
            file.delete()
        }
    }

    /**
     * The production analysis step with the app language set to the document language, as in
     * the contract set, and Private naming. Only the app language is answered by the settings proxy.
     */
    private fun productionAnalysis(language: String): OcrDocumentAnalysis =
        OcrDocumentAnalysis(analyzer, settings(language), PrivateNamingSettings, textCleaner, languageDetector)

    /**
     * The production pre-save recognizer with the same analyzer and app language, one per language
     * because each holds its own ML Kit client. The test hands it the PDF directly, so the artifact
     * store it would otherwise read through is never called.
     */
    private fun presaveRecognizer(language: String): AndroidPreSaveHeaderRecognizer =
        presaveRecognizers.getOrPut(language) { newPresaveRecognizer(language) }

    private fun newPresaveRecognizer(language: String): AndroidPreSaveHeaderRecognizer {
        val store = Proxy.newProxyInstance(
            DocumentArtifactStore::class.java.classLoader,
            arrayOf(DocumentArtifactStore::class.java)
        ) { _, method, _ -> throw UnsupportedOperationException(method.name) } as DocumentArtifactStore
        return AndroidPreSaveHeaderRecognizer(store, analyzer, textCleaner, settings(language), PrivacyLogger(), ocrDispatchers)
    }

    /** "Shown" as PostScan offers a header proposal: a ready result with a name. */
    private fun presaveObservation(result: PreSaveHeaderRecognitionResult): NameObservation {
        val name = result.safeSuggestedName?.trim().orEmpty()
        return if (result.status == PreSaveHeaderRecognitionStatus.READY && name.isNotEmpty()) {
            NameObservation.Shown(name)
        } else {
            NameObservation.Abstained
        }
    }

    /** The folder category a ready pre-save result proposes; PostScan offers it with or without a name. */
    private fun presaveFolderObservation(result: PreSaveHeaderRecognitionResult): FolderObservation {
        val category = result.safeProposedFolderName?.trim().orEmpty()
        return if (result.status == PreSaveHeaderRecognitionStatus.READY && category.isNotEmpty()) {
            FolderObservation.Proposed(category)
        } else {
            FolderObservation.None
        }
    }

    private fun settings(language: String): SettingsRepository {
        return Proxy.newProxyInstance(
            SettingsRepository::class.java.classLoader,
            arrayOf(SettingsRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getLanguageFlow" -> flowOf(language)
                else -> throw UnsupportedOperationException(method.name)
            }
        } as SettingsRepository
    }

    /** Private naming, as the contract set expects. */
    private object PrivateNamingSettings : DocumentNamingSettings {
        override val documentNamingModeFlow: Flow<DocumentNamingMode> = flowOf(DocumentNamingMode.PRIVATE)

        override suspend fun setDocumentNamingMode(mode: DocumentNamingMode) = throw UnsupportedOperationException()
    }

    /** "Shown" as in `NameQualityReportTest`: what PostScan may offer. */
    private fun nameObservation(analysis: DocumentAnalysisResult): NameObservation {
        val name = analysis.nameDecision.suggestedName?.trim().orEmpty()
        val standaloneTitle = !analysis.hasUserFacingType() && StandaloneTitleSuggestion.qualifies(analysis.nameDecision)
        val shown = (RecognitionThresholds.isVisible(analysis.confidence.overall) || standaloneTitle) &&
            analysis.nameDecision.privacySafety.band == PrivacySafetyBand.HIGH &&
            name.isNotEmpty() &&
            !name.equals(ScanFallback, ignoreCase = true)
        return if (shown) NameObservation.Shown(name) else NameObservation.Abstained
    }

    /**
     * The folder decision on an empty library for what the OCR result write stores: the category
     * and confidence of a user-facing type, nothing otherwise.
     */
    private fun folderObservation(analysis: DocumentAnalysisResult): FolderObservation {
        val userFacing = analysis.hasUserFacingType()
        val decision = FolderDecisionPolicy.decide(
            categoryKey = analysis.recognitionSuggestedType?.categoryKey?.takeIf { userFacing },
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(
                analysis.confidence.overall.takeIf { userFacing }
            ),
            folders = emptyList()
        )
        return when (decision) {
            is FolderDecision.ExistingFolder -> FolderObservation.Existing(decision.folder.id)
            is FolderDecision.ProposedCategory -> FolderObservation.Proposed(decision.categoryKey)
            FolderDecision.Ambiguous -> FolderObservation.Ambiguous
            FolderDecision.None -> FolderObservation.None
        }
    }

    private fun DocumentAnalysisResult.hasUserFacingType(): Boolean =
        recognitionStatus == RecognitionSuggestionStatus.SUGGESTION && recognitionStrength != SuggestionStrength.LOW

    /** What reproduces the run; anything the test cannot know is marked `unavailable`. */
    private fun manifest(font: OcrImageQualityFont): List<Pair<String, String>> = buildList {
        add("seed_base" to ImageSmokeCorpus.SEED_BASE.toString())
        add("templates" to ImageSmokeCorpus.templates.size.toString())
        add("page" to "a4_${OcrImageQualityPages.PageWidth}x${OcrImageQualityPages.PageHeight}pt")
        add("font" to font.description)
        ImageSmokeRendering.entries.forEach { r ->
            add(
                "rendering_${r.name}" to "dpi_${r.dpi ?: "text_layer"}_fg_${r.foregroundGray}_bg_${r.backgroundGray}_" +
                    "rotation_${r.rotationDegrees}_blur_${r.blurRadiusPx}_noise_${r.noiseSigma}"
            )
        }
        add("ocr_engine" to "mlkit_text_recognition_latin_bundled")
        add("mlkit_text_recognition" to argument("mlkitTextRecognition"))
        add("mlkit_language_id" to argument("mlkitLanguageId"))
        add("app_version" to "not_applicable_library_test_apk")
        add("commit" to argument("gitCommit"))
        add("device" to "${Build.MANUFACTURER}_${Build.MODEL}")
        add("android_api" to Build.VERSION.SDK_INT.toString())
        add("build_id" to Build.ID)
    }

    private fun argument(name: String): String = arguments.getString(name) ?: ImageSmokeReport.UNAVAILABLE

    private fun publish(report: String) {
        report.lines().filter { it.isNotBlank() }.forEach { Log.i(Tag, it) }
        arguments.getString("additionalTestOutputDir")?.let { dir ->
            runCatching { File(dir, ReportFile).writeText(report) }
                .onFailure { Log.w(Tag, "report_file_not_written ${it.javaClass.simpleName}") }
        }
    }

    private companion object {
        const val Tag = "OcrImageQuality"
        const val ReportFile = "ocr-image-quality-report.txt"
        const val NativeTextApi = 35
        const val CreatedAt = 0L
        const val ScanFallback = "Scan"
    }
}
