package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentIntelligenceCorpusGateTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )
    private val analyzer = DocumentAnalyzer(
        entityReader,
        candidateExtractor,
        understandingEngine,
        NoOpDocumentTypeModelClassifier()
    )

    @Test
    fun `PL DE EN approved corpus stays inside OCR Smart regression gates`() {
        val cases = DocumentIntelligenceManifest.readApproved(javaClass)
            .filter { it.language in GATED_LANGUAGES }
        assertTrue("Corpus should include at least $MIN_GATED_CASES PL/DE/EN cases", cases.size >= MIN_GATED_CASES)

        GATED_LANGUAGES.forEach { language ->
            val languageCases = cases.filter { it.language == language }
            assertTrue("$language should have enough gated cases", languageCases.size >= MIN_CASES_PER_LANGUAGE)
        }

        val realRedactedCases = cases.filter {
            it.privacyLevel == "redacted" && it.sourceKind in REAL_SOURCE_KINDS
        }
        assertTrue(
            "Corpus should include at least $MIN_REDACTED_REAL_CASES redacted real/monitor OCR cases",
            realRedactedCases.size >= MIN_REDACTED_REAL_CASES
        )

        // One unmeasured pass first: a cold pass times HotSpot class loading and JIT tiering, which the
        // device's ART never runs, and swung main's p95 from 16 to 29 ms between runs (OCR plan, Z2).
        cases.forEach { case -> evaluate(case) }
        val rows = cases.map { case -> evaluate(case) }
        rows.forEach { row ->
            assertEquals("Type mismatch for ${row.case.caseId}", row.case.expectedType, row.result.documentType)
            assertEquals(
                "Category mismatch for ${row.case.caseId}",
                row.case.expectedCategoryKey,
                row.result.documentType.categoryKey
            )
            row.case.minConfidence?.let { min ->
                assertTrue(
                    "Confidence too low for ${row.case.caseId}: ${row.result.confidence.overall}",
                    row.result.confidence.overall >= min
                )
            }
            row.case.maxConfidence?.let { max ->
                assertTrue(
                    "Confidence too high for ${row.case.caseId}: ${row.result.confidence.overall}",
                    row.result.confidence.overall <= max
                )
            }
            assertTrue("Word count too low for ${row.case.caseId}: ${row.wordCount}", row.wordCount >= MIN_WORDS_PER_CASE)
            assertTrue("Unexpected source kind for ${row.case.caseId}: ${row.case.sourceKind}", row.case.sourceKind in ALLOWED_SOURCE_KINDS)
            if (row.case.quality != "degraded_ocr") {
                assertTrue(
                    "Quality score too low for ${row.case.caseId}: ${row.qualityScore}",
                    row.qualityScore >= MIN_NON_DEGRADED_QUALITY_SCORE
                )
            }
        }

        val entityHitRows = rows.count { it.entityCount > 0 }
        val entityHitPercent = entityHitRows.toFloat() / rows.size
        assertTrue("Entity hit coverage too low: $entityHitRows/${rows.size}", entityHitPercent >= MIN_ENTITY_HIT_PERCENT)

        val realRows = rows.filter { it.case.sourceKind in REAL_SOURCE_KINDS }
        assertTrue(
            "Real OCR quality should include meaningful text in every gated real case",
            realRows.all { it.qualityBand != OcrQualityBand.LOW || it.wordCount >= MIN_REAL_LOW_QUALITY_WORDS }
        )

        val p95Millis = rows.map { it.elapsedMillis }.p95()
        if (performanceGatesEnabled()) {
            assertTrue("Smart corpus p95 too slow: $p95Millis ms", p95Millis <= MAX_SMART_P95_MILLIS)
        } else {
            println("Smart corpus p95: $p95Millis ms (performance gate disabled)")
        }
    }

    private fun evaluate(case: DocumentIntelligenceManifestCase): CorpusRow {
        val raw = DocumentIntelligenceManifest.readFixture(javaClass, case.fileName)
        val text = textCleaner.cleanToDocumentText(raw).copy(
            quality = case.quality.toOcrTextQuality(),
            source = case.sourceKind.toOcrTextSource()
        )
        val detectedEntities = entityReader.read(text).entities
        val quality = OcrQualityScorer.scorePage(
            pageIndex = 0,
            source = case.sourceKind.toOcrExtractionSource(),
            text = raw,
            blockCount = text.lines.mapNotNull { it.blockIndex }.distinct().count().takeIf { it > 0 } ?: 1,
            lineCount = text.lines.size,
            usedPreprocessFallback = false
        )

        val started = System.nanoTime()
        val result = analyzer.analyze(
            DocumentAnalysisRequest(
                ocrText = text,
                createdAtMillis = case.createdAtMillis
            )
        )
        val elapsedMillis = (System.nanoTime() - started) / NANOS_PER_MILLI

        return CorpusRow(
            case = case,
            result = result,
            wordCount = text.extractionReady.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) },
            entityCount = detectedEntities.size,
            qualityScore = quality.score,
            qualityBand = quality.band,
            elapsedMillis = elapsedMillis
        )
    }

    private fun String.toOcrTextQuality(): OcrTextQuality =
        when (this) {
            "real_ocr" -> OcrTextQuality.REAL_OCR
            "degraded_ocr" -> OcrTextQuality.DEGRADED_OCR
            "synthetic_ocr" -> OcrTextQuality.SYNTHETIC_OCR
            else -> OcrTextQuality.UNKNOWN
        }

    private fun String.toOcrTextSource(): OcrTextSource =
        when (this) {
            "manual_fixture" -> OcrTextSource.MANUAL_FIXTURE
            else -> OcrTextSource.OCR
        }

    private fun String.toOcrExtractionSource(): OcrExtractionSource =
        if (this == "native_pdf_text") OcrExtractionSource.NATIVE_PDF_TEXT else OcrExtractionSource.OCR

    private fun List<Double>.p95(): Double {
        if (isEmpty()) return 0.0
        val sorted = sorted()
        val index = (ceil(sorted.size * 0.95).toInt() - 1).coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    private fun performanceGatesEnabled(): Boolean =
        System.getenv(PERFORMANCE_GATES_ENVIRONMENT)
            ?.toBoolean()
            ?: System.getProperty(PERFORMANCE_GATES_PROPERTY, "true").toBoolean()

    private data class CorpusRow(
        val case: DocumentIntelligenceManifestCase,
        val result: DocumentAnalysisResult,
        val wordCount: Int,
        val entityCount: Int,
        val qualityScore: Int,
        val qualityBand: OcrQualityBand,
        val elapsedMillis: Double
    )

    private companion object {
        private val GATED_LANGUAGES = setOf("pl", "de", "en")
        private val ALLOWED_SOURCE_KINDS = setOf("scan", "monitor_scan", "manual_fixture", "native_pdf_text")
        private val REAL_SOURCE_KINDS = setOf("scan", "monitor_scan")
        private const val MIN_GATED_CASES = 30
        private const val MIN_CASES_PER_LANGUAGE = 5
        private const val MIN_REDACTED_REAL_CASES = 12
        private const val MIN_WORDS_PER_CASE = 3
        private const val MIN_REAL_LOW_QUALITY_WORDS = 20
        private const val MIN_NON_DEGRADED_QUALITY_SCORE = 45
        private const val MIN_ENTITY_HIT_PERCENT = 0.75f
        private const val MAX_SMART_P95_MILLIS = 25.0
        private const val PERFORMANCE_GATES_PROPERTY = "beamdocs.performanceGatesEnabled"
        private const val PERFORMANCE_GATES_ENVIRONMENT = "BEAMDOCS_PERFORMANCE_GATES_ENABLED"
        private const val NANOS_PER_MILLI = 1_000_000.0
    }
}
