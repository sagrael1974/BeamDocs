package com.rafaelpaula.beamdocs.ocr.data

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentCandidateSet
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCase
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import java.io.File
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measurement probe, not a gate: for selected synthetic image-smoke cases, dumps what each naming
 * path actually received (OCR lines with page-relative boxes and structural segments) and what it
 * decided (type, title, short form, issuer, name basis, privacy reasons, confidence). It exists to
 * attribute raster misses to a cause instead of guessing from the smoke report's codes.
 *
 * The content dump reads generated templates only; every value is synthetic. A separate opt-in
 * private probe reports codes and geometry only and deletes its explicitly supplied input copies.
 * The synthetic dump goes to the additional test output file only, never logcat.
 * Select cases with the runner argument `probeCases` (comma-separated substrings of case ids).
 */
@RunWith(AndroidJUnit4::class)
class OcrImageMissProbeInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val manager = OcrManager(PrivacyLogger())
    private val textCleaner = TextCleaner()
    private val languageDetector = AndroidMlKitLanguageDetector(PrivacyLogger())
    private val headerRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun measureExplicitPrivateInputsWithoutContentOutput() {
        assumeTrue(arguments.getString("privateProbe") == "true")
        val dir = File(context.filesDir, "private-probe")
        val report = StringBuilder("PRIVATE_PROBE codes_and_geometry_only\n")
        val cues = listOf("visa classic", "", "faktura korygująca", "änderungsbescheid")
        repeat(4) { index ->
            val file = File(dir, "case-$index.pdf")
            require(file.isFile) { "Missing explicit private input" }
            try {
                val full = runBlocking { manager.extract(file.absolutePath) }
                val header = runBlocking { PreSaveHeaderPageReader.read(file, headerRecognizer) }
                listOf("full" to full, "presave" to header).forEach { (path, extraction) ->
                    if (extraction == null) {
                        report.append("case=$index path=$path no_extraction\n")
                    } else {
                        val text = OcrStructuredDocumentText.of(extraction, textCleaner).documentText
                        val detected = if (path == "full") runBlocking { languageDetector.detect(text) } else null
                        val candidates = candidateExtractor.extract(text, entityReader.read(text).entities, detected)
                        val analysis = understandingEngine.understand(candidateSet = candidates,
                            namingMode = DocumentNamingMode.PRIVATE,
                            nameLanguage = DocumentNameLanguageResolver.resolve(if (index == 2) "pl" else "de")).analysis
                        val decision = analysis.nameDecision
                        val name = decision.suggestedName
                        val nameKind = when {
                            name == null -> "NONE"
                            cues[index].isNotBlank() && name.contains(cues[index], ignoreCase = true) -> "TITLE_CORE"
                            name.equals("Nabywca", ignoreCase = true) -> "BUYER_LABEL"
                            name.contains("diese Abrechnung bereit", ignoreCase = true) -> "BODY_FRAGMENT"
                            decision.basis.toString() == "ISSUER" -> "ISSUER"
                            else -> "OTHER"
                        }
                        val line = text.lines.firstOrNull {
                            cues[index].isNotBlank() && it.raw.contains(cues[index], ignoreCase = true)
                        }
                        report.append("case=$index path=$path source=${extraction.source} lines=${text.lines.size} ")
                        report.append("cue=${line != null} cue_index=${line?.lineIndex} top=${line?.bounds?.top} ")
                        report.append("bottom=${line?.bounds?.bottom} cue_digits=${line?.raw?.any(Char::isDigit)} ")
                        report.append("title_admitted=${candidates.selected.entities.documentTitle != null} ")
                        report.append("basis=${decision.basis} privacy=${decision.privacySafety.band} name_kind=$nameKind ")
                        report.append("header_status=${if (path == "presave") PreSaveHeaderProposal.of(analysis, 0L).status else null}\n")
                    }
                }
            } finally {
                file.delete()
            }
        }
        // Private content and candidate strings never enter this report or logcat.
        File(dir, "private-probe-codes.txt").writeText(report.toString())
    }

    @Test
    fun dumpSelectedCases() {
        assumeTrue(arguments.getString("privateProbe") != "true")
        assumeTrue(Build.VERSION.SDK_INT >= 35)
        val filters = (arguments.getString("probeCases") ?: DefaultCases)
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val cases = (ImageSmokeCorpus.cases + ImageSmokeRevisionTemplates.cases)
            .filter { case -> filters.any { case.id.contains(it) } }
        require(cases.isNotEmpty()) { "No synthetic cases selected" }
        val pages = OcrImageQualityPages(OcrImageQualityFont.load())
        val out = StringBuilder("IMAGE_MISS_PROBE v1 cases=${cases.size}\n")
        cases.forEach { out.append(probe(it, pages)) }
        val dir = arguments.getString("additionalTestOutputDir") ?: error("no additionalTestOutputDir")
        File(dir, ReportFile).writeText(out.toString())
    }

    private fun probe(case: ImageSmokeCase, pages: OcrImageQualityPages): String {
        val file = File.createTempFile("ocr-miss-probe-", ".pdf", context.cacheDir)
        try {
            pages.write(case, file)
            val fixture = case.template.fixture
            val language = fixture.language.code
            val sb = StringBuilder()
            sb.append("\n=== case ${case.id} expected=${fixture.expectedName.code}")
            sb.append(" title=\"${fixture.title}\" short=\"${fixture.shortTitle}\" issuer=\"${fixture.issuer}\"\n")

            val full = runBlocking { manager.extract(file.absolutePath) }
            if (full == null) {
                sb.append("--- full: extraction null\n")
            } else {
                val structured = OcrStructuredDocumentText.of(full, textCleaner)
                val detected = runCatching { runBlocking { languageDetector.detect(structured.documentText) } }.getOrNull()
                sb.append("--- full source=${full.source} detectedLanguage=$detected\n")
                sb.append(dump(structured.documentText, detected, language, presave = false))
            }

            val header = runBlocking { PreSaveHeaderPageReader.read(file, headerRecognizer) }
            if (header == null) {
                sb.append("--- presave: no page\n")
            } else {
                val structured = OcrStructuredDocumentText.of(header, textCleaner)
                sb.append("--- presave chars=${header.text.trim().length}\n")
                sb.append(dump(structured.documentText, null, language, presave = true))
            }
            return sb.toString()
        } finally {
            file.delete()
        }
    }

    private fun dump(text: OcrDocumentText, detectedLanguage: DetectedLanguage?, language: String, presave: Boolean): String {
        val nameLanguage = DocumentNameLanguageResolver.resolve(language)
        val sb = StringBuilder()
        text.lines.forEach { line ->
            val b = line.bounds
            val box = if (b == null) "no-box" else
                "l=${f(b.left)} t=${f(b.top)} r=${f(b.right)} b=${f(b.bottom)} h=${f(b.bottom - b.top)}"
            sb.append("  L${line.lineIndex} blk=${line.blockIndex} $box | ${line.raw}\n")
        }
        text.lines.zipWithNext().forEach { (upper, lower) ->
            val a = upper.bounds
            val b = lower.bounds
            if (a != null && b != null) {
                val ha = a.bottom - a.top
                val hb = b.bottom - b.top
                val minH = minOf(ha, hb)
                sb.append("  P L${upper.lineIndex}>L${lower.lineIndex} heightRatio=${f(minH / maxOf(ha, hb))} ")
                sb.append("gapPerMinHeight=${f((b.top - a.bottom) / minH)} ")
                sb.append("centreDiff=${f(kotlin.math.abs((a.left + a.right) - (b.left + b.right)) / 2f)} ")
                sb.append("leftDiff=${f(kotlin.math.abs(a.left - b.left))}\n")
            }
        }
        text.structuralSegments.forEach { sb.append("  SEG $it\n") }
        val candidateSet: DocumentCandidateSet = candidateExtractor.extract(
            text = text,
            detectedEntities = entityReader.read(text).entities,
            detectedLanguage = detectedLanguage
        )
        val analysis: DocumentAnalysisResult = understandingEngine.understand(
            candidateSet = candidateSet,
            namingMode = DocumentNamingMode.PRIVATE,
            nameLanguage = nameLanguage
        ).analysis
        val e = candidateSet.selected.entities
        sb.append("  TYPE selected=${candidateSet.selected.type} score=${f(candidateSet.selected.score)} ")
        sb.append("conf=${f(candidateSet.selected.confidence)} others=")
        sb.append(candidateSet.candidates.filterNot { it.isSelected }.take(3).joinToString { "${it.type}:${f(it.score)}" })
        sb.append("\n  ENT title=\"${e.documentTitle}\" titleConf=${e.documentTitleConfidence?.value?.let(::f)} ")
        sb.append("short=\"${e.documentTitleShortForm}\" issuer=\"${e.issuer}\" issuerConf=${e.issuerConfidence?.value?.let(::f)} ")
        sb.append("standaloneIssuer=\"${e.standaloneIssuer}\"\n")
        val d = analysis.nameDecision
        sb.append("  NAME \"${d.suggestedName}\" basis=${d.basis} privacy=${d.privacySafety.band} ")
        sb.append("reasons=${d.privacySafety.reasonCodes.sorted()} overall=${f(analysis.confidence.overall)} ")
        sb.append("status=${analysis.recognitionStatus} strength=${analysis.recognitionStrength}\n")
        if (presave) {
            val proposal = PreSaveHeaderProposal.of(analysis, 0L)
            sb.append("  PRESAVE status=${proposal.status} name=\"${proposal.safeSuggestedName}\"\n")
        }
        return sb.toString()
    }

    private fun f(value: Float): String = String.format(Locale.US, "%.3f", value)

    private companion object {
        const val ReportFile = "ocr-image-miss-probe.txt"
        const val DefaultCases = "spaced_caps_decision,two_column_title,manual_cover," +
            "nl_title_inside_recipient,de_title_above_iban"
    }
}
