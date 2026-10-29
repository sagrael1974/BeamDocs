package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult

import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguageConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisRequest
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextSource
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class OcrWorkProcessorTest {

    @Test
    fun `name generation and OCR suggestion persist into the shared shadow stats recorder`() = runTest {
        val recorder = SmartNamingShadowStatsRecorder()
        val generator = DocumentNameGenerator(PrivacySafetyEvaluator(), recorder)
        val repository = FakeDocumentsRepository()

        generator.generate(
            type = DocumentType.INVOICE,
            entities = DocumentEntities(issuer = "Acme", date = "2026-05-26"),
            confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0.9f, 0f, 0f),
        )
        processor(
            repository = repository,
            extractor = FakeOcrTextExtractor(),
            analyzer = FakeAnalyzer(result = analysisResult(type = DocumentType.INVOICE)),
            smartNamingShadowStatsRecorder = recorder
        ).process(DOCUMENT_ID, runAttemptCount = 0)

        val snapshot = recorder.snapshot()
        assertEquals(1, snapshot.decisionCount)
        assertEquals(1, snapshot.eventCounts[SmartNamingShadowEvent.SHOWN])
    }

    @Test
    fun `process stores atomic success with the extracted lines kept and analysis`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice\n\nTotal 123 PLN",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.INVOICE,
                suggestedName = "Acme Invoice 2026-05-26"
            )
        )

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING), repository.statusUpdates.single())
        assertEquals(
            SuccessUpdate(
                id = DOCUMENT_ID,
                text = "Invoice\n\nTotal 123 PLN",
                category = "invoice",
                suggestedName = "Acme Invoice 2026-05-26",
                analysisType = "INVOICE",
                analysisIssuer = "Acme",
                analysisDate = "2026-05-26",
                analysisConfidence = 0.82f,
                analysisSignalFingerprint = "fingerprint-v1",
                namingFinalPrivacyBand = PrivacySafetyBand.HIGH,
                namingSuppressedFieldCount = 0,
                suggestedNameBasis = SuggestedNameBasis.ISSUER,
                artifact = repository.successUpdate?.artifact,
                derivedCache = repository.successUpdate?.derivedCache
            ),
            repository.successUpdate
        )
        val artifact = repository.successUpdate?.artifact
        requireNotNull(artifact)
        assertEquals(DocumentOcrArtifactStatus.READY, artifact.status)
        assertEquals("OCR", artifact.sourceKind)
        assertEquals("ML_KIT_TEXT_RECOGNITION_LATIN", artifact.engine)
        assertEquals(1, artifact.artifactVersion)
        assertEquals(2, artifact.layoutVersion)
        assertEquals(1, artifact.readingOrderVersion)
        assertEquals(1, artifact.derivedTextVersion)
        assertEquals("Invoice\n\nTotal 123 PLN", artifact.extractedTextSnapshot)
        assertEquals(
            CanonicalOcrLayoutCodec.extractedTextHash("Invoice\n\nTotal 123 PLN"),
            artifact.extractedTextHash
        )
        assertEquals(
            "Invoice\n\nTotal 123 PLN",
            CanonicalOcrLayoutCodec.decode(requireNotNull(artifact.layoutJson)).extractedTextSnapshot
        )
        assertEquals(true, artifact.qualitySummaryJson?.contains("\"overallBand\""))
        val derivedCache = repository.successUpdate?.derivedCache
        requireNotNull(derivedCache)
        assertEquals(artifact.layoutHash, derivedCache.sourceLayoutHash)
        assertEquals(1, derivedCache.entityExtractorVersion)
        assertEquals(0, derivedCache.intelligenceVersion)
        assertNull(derivedCache.smartSummaryJson)
        assertEquals(true, derivedCache.entitiesJson?.contains("\"containsRawValues\":false"))
        assertEquals(false, derivedCache.entitiesJson?.contains("Invoice") == true)
        assertEquals(false, derivedCache.entitiesJson?.contains("123 PLN") == true)
        assertEquals(1, derivedCache.segmenterVersion)
        assertEquals(true, derivedCache.segmentsJson?.contains("\"containsRawValues\":false"))
        assertEquals(true, derivedCache.segmentsJson?.contains("\"type\":\"BODY\""))
        assertEquals(false, derivedCache.segmentsJson?.contains("Invoice") == true)
        assertEquals(false, derivedCache.segmentsJson?.contains("123 PLN") == true)
        assertEquals("Invoice\n\nTotal 123 PLN", analyzer.receivedText)
        assertEquals(
            listOf(
                OcrFlowEvent.WORK_STARTED,
                OcrFlowEvent.STATUS_PROCESSING_WRITTEN,
                OcrFlowEvent.EXTRACTION_STARTED,
                OcrFlowEvent.EXTRACTION_DONE,
                OcrFlowEvent.ANALYSIS_STARTED,
                OcrFlowEvent.ANALYSIS_DONE,
                OcrFlowEvent.SUCCESS_WRITTEN
            ),
            repository.flowObserver.events.map { it.event }
        )
        assertEquals(
            mapOf("documentType" to "INVOICE", "confidenceBand" to "HIGH"),
            repository.flowObserver.events.first { it.event == OcrFlowEvent.ANALYSIS_DONE }.metadata
        )
    }

    @Test
    fun `process stores OCR success without smart metadata when recognition has no strong suggestion`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Loose note with no reliable document type",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.OTHER,
                suggestedName = "Suggested name"
            )
        )

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        val update = requireNotNull(repository.successUpdate)
        assertEquals("Loose note with no reliable document type", update.text)
        assertNull(update.category)
        assertNull(update.suggestedName)
        assertNull(update.analysisType)
        assertNull(update.analysisIssuer)
        assertEquals("2026-05-26", update.analysisDate)
        assertNull(update.analysisConfidence)
        assertNull(update.analysisSignalFingerprint)
        assertEquals(DocumentOcrArtifactStatus.READY, update.artifact?.status)
    }

    @Test
    fun `a qualified title without a type is stored alone with its origin`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.OTHER,
                suggestedName = "Świadectwo pracy",
                basis = SuggestedNameBasis.CONCRETE_TITLE
            )
        )

        processor(repository, FakeOcrTextExtractor(), analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        val update = requireNotNull(repository.successUpdate)
        assertEquals("Świadectwo pracy", update.suggestedName)
        assertEquals(SuggestedNameBasis.CONCRETE_TITLE, update.suggestedNameBasis)
        // Nothing that would feed a folder, a category or learning comes with it.
        assertNull(update.category)
        assertNull(update.analysisType)
        assertNull(update.analysisIssuer)
        assertNull(update.analysisConfidence)
        assertNull(update.analysisSignalFingerprint)
    }

    @Test
    fun `an anchored issuer without a type is stored alone and never as the stored issuer`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.OTHER,
                suggestedName = "Brightmoor GmbH",
                source = SemanticConfidenceScore(
                    value = 0.75f,
                    band = SemanticConfidenceBand.MEDIUM,
                    components = mapOf(SemanticConfidenceComponent.ANCHOR_STRENGTH to 0.9f)
                )
            )
        )

        processor(repository, FakeOcrTextExtractor(), analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        val update = requireNotNull(repository.successUpdate)
        assertEquals("Brightmoor GmbH", update.suggestedName)
        assertEquals(SuggestedNameBasis.ISSUER, update.suggestedNameBasis)
        assertNull(update.category)
        assertNull(update.analysisType)
        assertNull(update.analysisIssuer)
        assertNull(update.analysisConfidence)
        assertNull(update.analysisSignalFingerprint)
    }

    @Test
    fun `an issuer without a type and without a confirmed role is not stored`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer(result = analysisResult(type = DocumentType.OTHER, suggestedName = "Brightmoor"))

        processor(repository, FakeOcrTextExtractor(), analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        val update = requireNotNull(repository.successUpdate)
        assertNull(update.suggestedName)
        assertNull(update.suggestedNameBasis)
    }

    @Test
    fun `a title without a type is not stored when its privacy is not high`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer(
            result = analysisResult(
                type = DocumentType.OTHER,
                suggestedName = "Świadectwo pracy",
                basis = SuggestedNameBasis.CONCRETE_TITLE,
                finalPrivacyBand = PrivacySafetyBand.LOW
            )
        )

        processor(repository, FakeOcrTextExtractor(), analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        val update = requireNotNull(repository.successUpdate)
        assertNull(update.suggestedName)
        assertNull(update.suggestedNameBasis)
    }

    @Test
    fun `a typed suggestion stores the origin of its name`() = runTest {
        val repository = FakeDocumentsRepository()

        processor(repository, FakeOcrTextExtractor(), FakeAnalyzer(result = analysisResult()))
            .process(DOCUMENT_ID, runAttemptCount = 0)

        val update = requireNotNull(repository.successUpdate)
        assertEquals("Suggested name", update.suggestedName)
        assertEquals(SuggestedNameBasis.ISSUER, update.suggestedNameBasis)
    }

    @Test
    fun `process stores CRLF text with its lines and one blank line between paragraphs`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Rechnung Nr. 2026-17\r\nKundennummer 4711  \r\n\r\n \r\nBetrag 12,50 EUR\r\n",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )

        val outcome = processor(repository, extractor, FakeAnalyzer()).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            "Rechnung Nr. 2026-17\nKundennummer 4711\n\nBetrag 12,50 EUR",
            requireNotNull(repository.successUpdate).text
        )
    }

    @Test
    fun `process marks no text when extraction is blank`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(text = "   ", coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_NO_TEXT))
        )

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.NO_TEXT)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
        assertEquals(
            listOf(
                OcrFlowEvent.WORK_STARTED,
                OcrFlowEvent.STATUS_PROCESSING_WRITTEN,
                OcrFlowEvent.EXTRACTION_STARTED,
                OcrFlowEvent.EXTRACTION_DONE,
                OcrFlowEvent.NO_TEXT
            ),
            repository.flowObserver.events.map { it.event }
        )
    }

    @Test
    fun `process extracts from the resolved path whatever the stored column holds`() = runTest {
        val legacy = FakeDocumentsRepository()
        val registered = FakeDocumentsRepository(
            storedFileUri = "pdf:11111111-1111-4111-8111-111111111111",
            pdfPath = "path/to/scan.pdf"
        )
        val legacyExtractor = FakeOcrTextExtractor()
        val registeredExtractor = FakeOcrTextExtractor()

        processor(legacy, legacyExtractor).process(DOCUMENT_ID, runAttemptCount = 0)
        processor(registered, registeredExtractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(File("path/to/scan.pdf").absolutePath, legacyExtractor.receivedPdfPath)
        assertEquals(legacyExtractor.receivedPdfPath, registeredExtractor.receivedPdfPath)
        assertEquals(legacy.statusUpdates, registered.statusUpdates)
    }

    @Test
    fun `process marks failed when the document has no resolved path`() = runTest {
        val repository = FakeDocumentsRepository(
            storedFileUri = "pdf:11111111-1111-4111-8111-111111111111",
            pdfPath = null
        )
        val extractor = FakeOcrTextExtractor()

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertNull(extractor.receivedPdfPath)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertEquals(OcrFlowEvent.EXTRACTION_FAILED, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process marks failed when extraction returns null`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(result = null)

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertEquals(OcrFlowEvent.EXTRACTION_FAILED, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process persists the pages that produced text and records their coverage`() = runTest {
        val repository = FakeDocumentsRepository()
        val coverage = OcrExtractionCoverage(
            totalPages = 4,
            pages = listOf(
                OcrPageCoverage(0, OcrPageOutcome.NATIVE_TEXT),
                OcrPageCoverage(1, OcrPageOutcome.OCR_FAILED),
                OcrPageCoverage(2, OcrPageOutcome.OCR_TEXT),
                OcrPageCoverage(3, OcrPageOutcome.SKIPPED_BY_BUDGET)
            )
        )
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Page one text\n\nPage three text",
                coverage = coverage,
                blocks = listOf(
                    textBlock(pageIndex = 0, text = "Page one text"),
                    textBlock(pageIndex = 2, text = "Page three text")
                )
            )
        )
        val analyzer = FakeAnalyzer()

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        // Only PROCESSING is written; the document holds readable text from the pages that produced it.
        assertEquals(
            StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
            repository.statusUpdates.single()
        )
        val update = requireNotNull(repository.successUpdate)
        assertEquals("Page one text\n\nPage three text", update.text)
        val artifact = requireNotNull(update.artifact)
        assertEquals(DocumentOcrArtifactStatus.READY, artifact.status)
        assertEquals("MIXED", artifact.sourceKind)
        assertEquals("ANDROID_NATIVE_PDF_TEXT+ML_KIT_TEXT_RECOGNITION_LATIN", artifact.engine)
        assertEquals("Page one text\n\nPage three text", artifact.extractedTextSnapshot)
        val layout = CanonicalOcrLayoutCodec.decode(requireNotNull(artifact.layoutJson))
        assertEquals(coverage, layout.coverage)
        assertEquals(listOf(0, 1, 2), layout.pages.map { it.pageIndex })
        assertEquals(listOf("NATIVE_PDF_TEXT", "OCR", "OCR"), layout.pages.map { it.source })
        assertEquals(OcrTextSource.MIXED, analyzer.receivedDocumentText?.source)
        val incomplete = repository.flowObserver.events.first { it.event == OcrFlowEvent.INCOMPLETE_COVERAGE }
        assertEquals(
            mapOf("pageCount" to "4", "failedPages" to "1", "skippedPages" to "1"),
            incomplete.metadata
        )
        assertEquals(OcrFlowEvent.SUCCESS_WRITTEN, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process marks failed, not no text, when a page failed and no page produced text`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "",
                coverage = OcrExtractionCoverage(
                    totalPages = 2,
                    pages = listOf(
                        OcrPageCoverage(0, OcrPageOutcome.OCR_NO_TEXT),
                        OcrPageCoverage(1, OcrPageOutcome.OCR_FAILED)
                    )
                )
            )
        )

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
        val last = repository.flowObserver.events.last()
        assertEquals(OcrFlowEvent.EXTRACTION_FAILED, last.event)
        assertEquals(mapOf("pageCount" to "2", "failedPages" to "1", "skippedPages" to "0"), last.metadata)
    }

    @Test
    fun `process keeps readable text but marks failed when analysis throws`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Readable text",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer(error = IllegalStateException("analysis failed"))

        val outcome = processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, "Readable text", OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertNull(repository.successUpdate)
        assertEquals(OcrFlowEvent.ANALYSIS_FAILED, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process retries transient crashes before final attempt`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = IllegalStateException("temporary"))

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.RETRY, outcome)
        assertEquals(listOf(StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING)), repository.statusUpdates)
        assertEquals(OcrFlowEvent.RETRY_SCHEDULED, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process marks failed on final crash attempt`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = IllegalStateException("final"))

        val outcome = processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 2)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertEquals(
            listOf(
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING),
                StatusUpdate(DOCUMENT_ID, null, OcrStatus.FAILED)
            ),
            repository.statusUpdates
        )
        assertEquals(OcrFlowEvent.FINAL_FAILURE_WRITTEN, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process forwards extraction page observation into flow events`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice text",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            ),
            extractionEvents = listOf(
                OcrExtractionEvent(
                    stage = OcrExtractionStage.SOURCE_TRIAGE_DONE,
                    pageCount = 1,
                    selectedSource = OcrExtractionSource.OCR.name,
                    fallbackReason = "NATIVE_TEXT_UNAVAILABLE",
                    nativeTextAttempted = false,
                    nativeTextPages = 0,
                    ocrPages = 1
                ),
                OcrExtractionEvent(
                    stage = OcrExtractionStage.PAGE_RENDER_STARTED,
                    pageIndex = 0,
                    pageCount = 1,
                    width = 1350,
                    height = 1800
                ),
                OcrExtractionEvent(
                    stage = OcrExtractionStage.PAGE_PREPROCESS_DONE,
                    pageIndex = 0,
                    pageCount = 1
                ),
                OcrExtractionEvent(
                    stage = OcrExtractionStage.PAGE_RECOGNITION_DONE,
                    pageIndex = 0,
                    pageCount = 1
                )
            )
        )

        processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0)

        val events = repository.flowObserver.events
        assertEquals(true, events.any { it.event == OcrFlowEvent.PAGE_RENDER_STARTED })
        assertEquals(true, events.any { it.event == OcrFlowEvent.SOURCE_TRIAGE_DONE })
        assertEquals(true, events.any { it.event == OcrFlowEvent.PAGE_PREPROCESS_DONE })
        assertEquals(true, events.any { it.event == OcrFlowEvent.PAGE_RECOGNITION_DONE })
        assertEquals(
            mapOf("pageIndex" to "0", "pageCount" to "1", "width" to "1350", "height" to "1800"),
            events.first { it.event == OcrFlowEvent.PAGE_RENDER_STARTED }.metadata
        )
        assertEquals(
            mapOf(
                "pageCount" to "1",
                "selectedSource" to "OCR",
                "fallbackReason" to "NATIVE_TEXT_UNAVAILABLE",
                "nativeTextAttempted" to "false",
                "nativeTextPages" to "0",
                "ocrPages" to "1"
            ),
            events.first { it.event == OcrFlowEvent.SOURCE_TRIAGE_DONE }.metadata
        )
    }

    @Test
    fun `process passes structured OCR layout to analyzer`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice\nTotal 123 PLN",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT),
                blocks = listOf(
                    OcrExtractedTextBlock(
                        pageIndex = 0,
                        blockIndex = 2,
                        lines = listOf(
                            OcrExtractedTextLine("Invoice", pageIndex = 0, blockIndex = 2, lineIndex = 0),
                            OcrExtractedTextLine("Total 123 PLN", pageIndex = 0, blockIndex = 2, lineIndex = 1)
                        )
                    )
                )
            )
        )
        val analyzer = FakeAnalyzer()

        processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(listOf("Invoice", "Total 123 PLN"), analyzer.receivedDocumentText?.rawLines)
        assertEquals(0, analyzer.receivedDocumentText?.lines?.get(0)?.pageIndex)
        assertEquals(2, analyzer.receivedDocumentText?.lines?.get(0)?.blockIndex)
        assertEquals(
            "Invoice\nTotal 123 PLN",
            repository.successUpdate?.artifact?.extractedTextSnapshot
        )
    }

    @Test
    fun `process passes detailed naming mode from settings to analyzer`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice FV/123/2026\nSeller ACME Energy GmbH",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer()
        val settingsRepository = FakeSettingsRepository(DocumentNamingMode.DETAILED)

        processor(repository, extractor, analyzer, settingsRepository).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(DocumentNamingMode.DETAILED, analyzer.receivedNamingMode)
    }

    @Test
    fun `process passes detected language to analyzer without persisting it as smart metadata`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Rechnung\nVersicherung\nFinanzamt",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer()
        val language = DetectedLanguage("de", DetectedLanguageConfidenceBand.HIGH)
        val languageDetector = FakeLanguageDetector(result = language)

        processor(
            repository = repository,
            extractor = extractor,
            analyzer = analyzer,
            languageDetector = languageDetector
        ).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(language, analyzer.receivedDetectedLanguage)
        assertEquals("Rechnung\nVersicherung\nFinanzamt", languageDetector.receivedText?.rawText)
        assertNull(repository.successUpdate?.analysisType)
        assertNull(repository.successUpdate?.analysisIssuer)
        assertNull(repository.successUpdate?.analysisDate)
    }

    @Test
    fun `process passes the configured UI language separately from detected document language`() = runTest {
        val analyzer = FakeAnalyzer()
        val documentLanguage = DetectedLanguage("de", DetectedLanguageConfidenceBand.HIGH)

        processor(
            repository = FakeDocumentsRepository(),
            extractor = FakeOcrTextExtractor(),
            analyzer = analyzer,
            settingsRepository = FakeSettingsRepository(language = "pl"),
            languageDetector = FakeLanguageDetector(result = documentLanguage)
        ).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals("pl", analyzer.receivedNameLanguage)
        assertEquals(documentLanguage, analyzer.receivedDetectedLanguage)
    }

    @Test
    fun `process falls back when language detector fails`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Readable text",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
            )
        )
        val analyzer = FakeAnalyzer()

        val outcome = processor(
            repository = repository,
            extractor = extractor,
            analyzer = analyzer,
            languageDetector = FakeLanguageDetector(error = IllegalStateException("unavailable"))
        ).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertNull(analyzer.receivedDetectedLanguage)
        assertEquals(OcrFlowEvent.SUCCESS_WRITTEN, repository.flowObserver.events.last().event)
    }

    @Test
    fun `process preserves native PDF text source for analyzer`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(
            result = OcrExtractionResult(
                text = "Invoice FV/123/2026\nSeller ACME Energy GmbH\nTotal due 123,45 EUR",
                coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.NATIVE_TEXT)
            )
        )
        val analyzer = FakeAnalyzer()

        processor(repository, extractor, analyzer).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrTextSource.NATIVE_PDF_TEXT, analyzer.receivedDocumentText?.source)
        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT.name, repository.successUpdate?.artifact?.sourceKind)
        assertEquals("ANDROID_NATIVE_PDF_TEXT", repository.successUpdate?.artifact?.engine)
    }

    // Cancellation is traced through the whole OCR flow (design plan §3, Slice 16c): a stopped
    // worker writes neither success nor FAILED and asks for no retry.

    @Test
    fun `cancellation during extraction propagates without a retry`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = CancellationException("worker stopped"))

        assertCancelled { processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 0) }

        assertStoppedWithoutOutcome(repository)
    }

    @Test
    fun `cancellation during extraction on the last attempt does not write FAILED`() = runTest {
        val repository = FakeDocumentsRepository()
        val extractor = FakeOcrTextExtractor(error = CancellationException("worker stopped"))

        assertCancelled { processor(repository, extractor).process(DOCUMENT_ID, runAttemptCount = 2) }

        assertStoppedWithoutOutcome(repository)
    }

    @Test
    fun `cancellation during analysis does not write FAILED with the extracted text`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer(error = CancellationException("worker stopped"))

        assertCancelled {
            processor(repository, FakeOcrTextExtractor(), analyzer).process(DOCUMENT_ID, runAttemptCount = 0)
        }

        assertStoppedWithoutOutcome(repository)
    }

    @Test
    fun `cancellation during language detection is not treated as an unavailable detector`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer()
        lateinit var worker: Job

        worker = launch {
            processor(
                repository = repository,
                extractor = FakeOcrTextExtractor(),
                analyzer = analyzer,
                languageDetector = FakeLanguageDetector(
                    error = CancellationException("worker stopped"),
                    beforeDetect = { worker.cancel() }
                )
            ).process(DOCUMENT_ID, runAttemptCount = 0)
        }
        worker.join()

        assertTrue(worker.isCancelled)
        assertStoppedWithoutOutcome(repository)
        assertNull(analyzer.receivedDocumentText)
    }

    /** The worker was stopped while the detector failed for its own reason: no fallback, no outcome. */
    @Test
    fun `a detector failure after the worker was stopped is not an unavailable detector`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer()
        lateinit var worker: Job

        worker = launch {
            processor(
                repository = repository,
                extractor = FakeOcrTextExtractor(),
                analyzer = analyzer,
                languageDetector = FakeLanguageDetector(
                    error = IllegalStateException("unavailable"),
                    beforeDetect = { worker.cancel() }
                )
            ).process(DOCUMENT_ID, runAttemptCount = 0)
        }
        worker.join()

        assertTrue(worker.isCancelled)
        assertStoppedWithoutOutcome(repository)
        assertNull(analyzer.receivedDocumentText)
    }

    /** A cancellation that is not the worker's own, such as a detector task cancelled elsewhere. */
    @Test
    fun `a foreign cancellation while the worker runs is an unavailable detector`() = runTest {
        val repository = FakeDocumentsRepository()
        val analyzer = FakeAnalyzer()

        val outcome = processor(
            repository = repository,
            extractor = FakeOcrTextExtractor(),
            analyzer = analyzer,
            languageDetector = FakeLanguageDetector(error = CancellationException("detector task cancelled"))
        ).process(DOCUMENT_ID, runAttemptCount = 0)

        assertEquals(OcrWorkOutcome.SUCCESS, outcome)
        assertNull(analyzer.receivedDetectedLanguage)
        assertEquals(OcrFlowEvent.SUCCESS_WRITTEN, repository.flowObserver.events.last().event)
    }

    private suspend fun assertCancelled(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected the cancellation to propagate")
        } catch (_: CancellationException) {
        }
    }

    private fun assertStoppedWithoutOutcome(repository: FakeDocumentsRepository) {
        assertEquals(listOf(StatusUpdate(DOCUMENT_ID, null, OcrStatus.PROCESSING)), repository.statusUpdates)
        assertNull(repository.successUpdate)
        val outcomeEvents = setOf(
            OcrFlowEvent.RETRY_SCHEDULED,
            OcrFlowEvent.FINAL_FAILURE_WRITTEN,
            OcrFlowEvent.ANALYSIS_FAILED,
            OcrFlowEvent.EXTRACTION_FAILED,
            OcrFlowEvent.NO_TEXT,
            OcrFlowEvent.SUCCESS_WRITTEN
        )
        assertTrue(repository.flowObserver.events.none { it.event in outcomeEvents })
    }

    private fun textBlock(pageIndex: Int, text: String) = OcrExtractedTextBlock(
        pageIndex = pageIndex,
        blockIndex = 0,
        lines = listOf(OcrExtractedTextLine(text, pageIndex = pageIndex, blockIndex = 0, lineIndex = 0))
    )

    private fun processor(
        repository: FakeDocumentsRepository,
        extractor: FakeOcrTextExtractor,
        analyzer: FakeAnalyzer = FakeAnalyzer(),
        settingsRepository: SettingsRepository = FakeSettingsRepository(),
        languageDetector: DocumentLanguageDetector = FakeLanguageDetector(),
        smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder()
    ) = OcrWorkProcessor(
        repository = repository,
        extraction = OcrDocumentExtraction(object : DocumentPdfAccess {
            override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose) = error("not used")
            override suspend fun revisionSnapshot(documentId: Long) = null
            override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = null
            override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T): DocumentPdfReadResult<T> {
                assertEquals(DocumentPdfPurpose.OCR, purpose)
                val path = repository.getDocument(documentId)?.currentPdfPath
                    ?: return DocumentPdfReadResult.Unavailable
                return DocumentPdfReadResult.Read(block(File(path)))
            }
        }, extractor),
        analysis = OcrDocumentAnalysis(
            analyzer = analyzer,
            settingsRepository = settingsRepository,
            textCleaner = TextCleaner(),
            languageDetector = languageDetector
        ),
        artifactPersistence = OcrArtifactPersistence(repository, smartNamingShadowStatsRecorder),
        flowObserver = repository.flowObserver,
        privacyLogger = PrivacyLogger()
    )

    private fun analysisResult(
        type: DocumentType = DocumentType.INVOICE,
        suggestedName: String = "Suggested name",
        analysisSignalFingerprint: String? = "fingerprint-v1",
        basis: SuggestedNameBasis = SuggestedNameBasis.ISSUER,
        finalPrivacyBand: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        source: SemanticConfidenceScore? = null
    ) = DocumentAnalysisResult(
        suggestedName = suggestedName,
        nameDecision = nameDecision(suggestedName, finalPrivacyBand, basis, source),
        documentType = type,
        entities = DocumentEntities(
            issuer = "Acme",
            date = "2026-05-26"
        ),
        confidence = ConfidenceBreakdown(
            overall = 0.82f,
            type = 0.9f,
            issuer = 0.8f,
            date = 0.7f,
            number = 0.0f,
            amount = 0.0f
        ),
        analysisSignalFingerprint = analysisSignalFingerprint
    )

    private fun nameDecision(
        suggestedName: String,
        finalPrivacyBand: PrivacySafetyBand = PrivacySafetyBand.HIGH,
        basis: SuggestedNameBasis = SuggestedNameBasis.ISSUER,
        source: SemanticConfidenceScore? = null
    ) = DocumentNameDecision(
        mode = DocumentNamingMode.PRIVATE,
        suggestedName = suggestedName,
        privacySafety = PrivacySafetyScore(1f, finalPrivacyBand),
        semanticConfidence = SemanticConfidenceScore(0.82f, SemanticConfidenceBand.HIGH),
        suppression = SuppressionPolicyResult(finalPrivacyBand = finalPrivacyBand),
        basis = basis,
        sourceConfidence = source
    )

    private class FakeOcrTextExtractor(
        private val result: OcrExtractionResult? = OcrExtractionResult(
            text = "Readable text",
            coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT)
        ),
        private val error: Exception? = null,
        private val extractionEvents: List<OcrExtractionEvent> = listOf(
            OcrExtractionEvent(
                stage = OcrExtractionStage.EXTRACTION_DONE,
                pageCount = result?.coverage?.totalPages,
                failedPages = result?.coverage?.failedPageIndices?.size
            )
        )
    ) : OcrTextExtractor {
        var receivedPdfPath: String? = null
            private set

        override suspend fun extract(pdfPath: String, observer: OcrExtractionObserver): OcrExtractionResult? {
            receivedPdfPath = pdfPath
            error?.let { throw it }
            extractionEvents.forEach(observer::record)
            return result
        }
    }

    private object FakeSecureDocumentStore : SecureDocumentStore {
        override fun savePdf(sourceUri: com.rafaelpaula.beamdocs.core.privacy.OperationalUri, fileName: String): String? =
            unsupported()

        override fun securePdf(plainPdfPath: String): String? = plainPdfPath

        override fun <T> withReadablePdf(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: (File) -> T
        ): T? = File(pdfPath).let(block)

        override suspend fun <T> withReadablePdfSuspending(
            pdfPath: String,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): T? = block(File(pdfPath))

        override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = File(pdfPath)

        override fun isSecurePath(path: String): Boolean = false

        override fun exists(path: String): Boolean = true

        override fun validatePdf(pdfPath: String): PdfValidationResult =
            unsupported()

        override fun generateThumbnail(pdfPath: String): String? =
            unsupported()

        override fun renamePdf(currentPath: String, newName: String): String? =
            unsupported()

        override fun createDocumentFile(fileName: String): File =
            unsupported()

        override fun deleteArtifact(path: String) = Unit

        private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used in this test")
    }

    private class FakeAnalyzer(
        private val result: DocumentAnalysisResult = DocumentAnalysisResult(
            suggestedName = "Suggested name",
            documentType = DocumentType.OTHER,
            entities = DocumentEntities(),
            confidence = ConfidenceBreakdown.zero()
        ),
        private val error: Exception? = null
    ) : DocumentIntelligenceAnalyzer {
        var receivedText: String? = null
            private set
        var receivedDocumentText: OcrDocumentText? = null
            private set
        var receivedNamingMode: DocumentNamingMode? = null
            private set
        var receivedDetectedLanguage: DetectedLanguage? = null
            private set
        var receivedNameLanguage: String? = null
            private set

        override fun analyze(request: DocumentAnalysisRequest): DocumentAnalysisResult {
            error?.let { throw it }
            receivedText = request.ocrText.rawText
            receivedDocumentText = request.ocrText
            receivedNamingMode = request.namingMode
            receivedDetectedLanguage = request.detectedLanguage
            receivedNameLanguage = request.nameLanguage
            return result
        }
    }

    private class FakeLanguageDetector(
        private val result: DetectedLanguage? = null,
        private val error: Exception? = null,
        private val beforeDetect: () -> Unit = {}
    ) : DocumentLanguageDetector {
        var receivedText: OcrDocumentText? = null
            private set

        override suspend fun detect(text: OcrDocumentText): DetectedLanguage? {
            receivedText = text
            beforeDetect()
            error?.let { throw it }
            return result
        }
    }

    private class FakeSettingsRepository(
        initialNamingMode: DocumentNamingMode = DocumentNamingMode.PRIVATE,
        language: String = "system"
    ) : SettingsRepository {
        override val languageFlow: Flow<String> = MutableStateFlow(language)
        override val isProUnlockedFlow: Flow<Boolean> = MutableStateFlow(false)
        override val themeModeFlow: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)
        override val documentNamingModeFlow: Flow<DocumentNamingMode> = MutableStateFlow(initialNamingMode)
        override val appLockEnabledFlow: Flow<Boolean> = MutableStateFlow(false)
        override val hasSeenWelcomeValueFlow: Flow<Boolean> = MutableStateFlow(true)
        override val backupSettingsFlow: Flow<BackupSettings> = MutableStateFlow(BackupSettings())
        override val analyticsEnabledFlow: Flow<Boolean> = MutableStateFlow(false)
        override val reminderPermissionPromptedFlow: Flow<Boolean> = MutableStateFlow(false)
        override val screenshotsAllowedFlow: Flow<Boolean> = MutableStateFlow(false)

        override suspend fun setLanguage(language: String) = Unit
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setDocumentNamingMode(mode: DocumentNamingMode) = Unit
        override suspend fun setAppLockEnabled(enabled: Boolean) = Unit
        override suspend fun markWelcomeValueSeen() = Unit
        override suspend fun saveBackupFolder(
            uri: OperationalUri,
            persistableFlags: Int,
            folderDisplayName: String?,
            releasePreviousPermission: Boolean
        ) = Unit
        override suspend fun setAutoBackupEnabled(enabled: Boolean) = Unit
        override suspend fun updateBackupFolderAccessState(
            state: com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
        ) = Unit
        override suspend fun updateBackupOutcome(
            outcome: com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState,
            exportedCount: Int,
            skippedCount: Int,
            failedCount: Int,
            errorType: String?,
            initialFullBackupCompleted: Boolean
        ) = Unit
        override suspend fun updateEncryptedBackupOutcome(
            outcome: com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState,
            exportedCount: Int,
            skippedCount: Int,
            errorType: String?
        ) = Unit
        override suspend fun setAnalyticsEnabled(enabled: Boolean) = Unit
        override suspend fun markReminderPermissionPrompted() = Unit
        override suspend fun setScreenshotsAllowed(enabled: Boolean) = Unit
    }

    private class FakeDocumentsRepository(
        private val storedFileUri: String = "path/to/scan.pdf",
        private val pdfPath: String? = "path/to/scan.pdf"
    ) : DocumentsRepository {
        val statusUpdates = mutableListOf<StatusUpdate>()
        val flowObserver = FakeOcrFlowObserver()
        var successUpdate: SuccessUpdate? = null

        override fun getDocuments(): Flow<List<DocumentItem>> = emptyFlow()

        override suspend fun getDocument(id: Long): DocumentItem? = DocumentItem(
            id = id,
            fileName = "scan.pdf",
            fileUri = storedFileUri,
            pdfPath = pdfPath,
            thumbnailUri = null,
            createdAt = 123L,
            pageCount = 1
        )

        override fun getDocumentFlow(id: Long): Flow<DocumentItem?> = unsupported()
        override suspend fun getReadyOcrLayoutJson(id: Long): String? = null
        override suspend fun repairThumbnails(): Int = unsupported()

        override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) {
            statusUpdates += StatusUpdate(id, text, status)
        }

        override suspend fun updateOcrSuccessWithAnalysis(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?
        ) {
            successUpdate = SuccessUpdate(
                id = id,
                text = text,
                category = category,
                suggestedName = suggestedName,
                analysisType = analysisType,
                analysisIssuer = analysisIssuer,
                analysisDate = analysisDate,
                analysisConfidence = analysisConfidence,
                analysisSignalFingerprint = analysisSignalFingerprint
            )
        }

        override suspend fun updateOcrSuccessWithArtifact(
            id: Long,
            text: String,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int,
            suggestedNameBasis: SuggestedNameBasis?,
            artifact: OcrArtifactWrite,
            derivedCache: OcrDerivedCacheWrite?
        ) {
            successUpdate = SuccessUpdate(
                id = id,
                text = text,
                category = category,
                suggestedName = suggestedName,
                analysisType = analysisType,
                analysisIssuer = analysisIssuer,
                analysisDate = analysisDate,
                analysisConfidence = analysisConfidence,
                analysisSignalFingerprint = analysisSignalFingerprint,
                namingFinalPrivacyBand = namingFinalPrivacyBand,
                namingSuppressedFieldCount = namingSuppressedFieldCount,
                suggestedNameBasis = suggestedNameBasis,
                artifact = artifact,
                derivedCache = derivedCache
            )
        }

        override suspend fun saveDocument(
            fileName: String,
            fileUri: String,
            thumbnailUri: String?,
            pageCount: Int,
            fileSizeBytes: Long?,
            requiresSignature: Boolean,
            sourceType: String,
            isPending: Boolean
        ): Long = unsupported()

        override suspend fun saveRestoredDocumentsAtomically(documents: List<RestoredDocumentWrite>): List<Long> =
            unsupported()

        override suspend fun renameDocument(id: Long, newName: String): Unit = unsupported()
        override suspend fun renameDocumentWithNameSource(
            id: Long,
            newName: String,
            nameSource: DocumentNameSource
        ): Unit = unsupported()
        override suspend fun updateDocumentNameSource(id: Long, nameSource: DocumentNameSource): Unit = unsupported()
        override suspend fun deleteDocument(id: Long): Unit = unsupported()
        override suspend fun deleteDocuments(ids: Collection<Long>): Unit = unsupported()
        override suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long> = unsupported()
        override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean = unsupported()
        override suspend fun cleanupExpiredCaches(): Unit = unsupported()
        override suspend fun commitPendingDocument(id: Long): Unit = unsupported()
        override suspend fun moveDocumentsToFolder(ids: List<Long>, folderId: Long?): Unit = unsupported()
        override suspend fun updateRequiresSignature(id: Long, requiresSignature: Boolean): Unit = unsupported()
        override suspend fun updateFavorite(id: Long, isFavorite: Boolean): Unit = unsupported()
        override suspend fun updateDocumentStorage(id: Long, fileUri: String, thumbnailUri: String?): Unit =
            unsupported()
        override fun getDocumentsByFolder(folderId: Long?): Flow<List<DocumentItem>> = unsupported()
        override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()
        override suspend fun updateSmartMetadata(id: Long, category: String?, suggestedName: String?): Unit = unsupported()
        override suspend fun updateDocumentAnalysis(
            id: Long,
            category: String?,
            suggestedName: String?,
            analysisType: String?,
            analysisIssuer: String?,
            analysisDate: String?,
            analysisConfidence: Float?,
            analysisSignalFingerprint: String?,
            namingFinalPrivacyBand: PrivacySafetyBand?,
            namingSuppressedFieldCount: Int
        ): Unit = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("Not used in this test")
    }

    private data class StatusUpdate(
        val id: Long,
        val text: String?,
        val status: OcrStatus
    )

    private data class SuccessUpdate(
        val id: Long,
        val text: String,
        val category: String?,
        val suggestedName: String?,
        val analysisType: String?,
        val analysisIssuer: String?,
        val analysisDate: String?,
        val analysisConfidence: Float?,
        val analysisSignalFingerprint: String? = null,
        val namingFinalPrivacyBand: PrivacySafetyBand? = null,
        val namingSuppressedFieldCount: Int = 0,
        val suggestedNameBasis: SuggestedNameBasis? = null,
        val artifact: OcrArtifactWrite? = null,
        val derivedCache: OcrDerivedCacheWrite? = null
    )

    private class FakeOcrFlowObserver : OcrFlowObserver {
        val events = mutableListOf<FlowRecord>()

        override fun record(documentId: Long, event: OcrFlowEvent, metadata: Map<String, String>) {
            events += FlowRecord(documentId, event, metadata)
        }
    }

    private data class FlowRecord(
        val documentId: Long,
        val event: OcrFlowEvent,
        val metadata: Map<String, String>
    )

    private companion object {
        private const val DOCUMENT_ID = 42L
    }
}
