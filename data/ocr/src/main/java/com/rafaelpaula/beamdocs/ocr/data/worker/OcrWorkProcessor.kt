package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NoOpDocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrDerivedEntityCacheBuilder
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrStructuralSegmenter
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class OcrWorkProcessor @Inject constructor(
    private val repository: DocumentsRepository,
    private val ocrTextExtractor: OcrTextExtractor,
    private val documentStore: SecureDocumentStore,
    private val analyzer: DocumentIntelligenceAnalyzer,
    private val settingsRepository: SettingsRepository,
    private val textCleaner: TextCleaner,
    private val flowObserver: OcrFlowObserver,
    private val privacyLogger: PrivacyLogger,
    private val smartNamingShadowStatsRecorder: SmartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder(),
    private val derivedEntityCacheBuilder: OcrDerivedEntityCacheBuilder = OcrDerivedEntityCacheBuilder.default(),
    private val structuralSegmenter: OcrStructuralSegmenter = OcrStructuralSegmenter(),
    private val languageDetector: DocumentLanguageDetector = NoOpDocumentLanguageDetector
) {

    suspend fun process(documentId: Long, runAttemptCount: Int): OcrWorkOutcome {
        privacyLogger.debug(
            SafeErrorCode.of("ocr_work_started"),
            ocrMetadata(documentId, "attempt" to PrivacySafeString.count(runAttemptCount))
        )
        flowObserver.record(
            documentId = documentId,
            event = OcrFlowEvent.WORK_STARTED,
            metadata = mapOf("attempt" to runAttemptCount.toString())
        )

        return try {
            val document = repository.getDocument(documentId)
            if (document == null) {
                flowObserver.record(documentId, OcrFlowEvent.DOCUMENT_LOAD_FAILED)
                return OcrWorkOutcome.FAILURE
            }

            repository.updateOcrStatus(documentId, null, OcrStatus.PROCESSING)
            flowObserver.record(documentId, OcrFlowEvent.STATUS_PROCESSING_WRITTEN)

            flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_STARTED)
            // No resolved path means the data layer could not locate the PDF; there is nothing to
            // extract, which is the same outcome as an extraction that produced nothing.
            val extraction = document.pdfPath?.let { pdfPath ->
                documentStore.withReadablePdfSuspending(pdfPath, ReadablePdfPurpose.OCR) { readablePdf ->
                    ocrTextExtractor.extract(
                        pdfPath = readablePdf.absolutePath,
                        observer = OcrFlowExtractionObserver(documentId, flowObserver)
                    )
                }
            }
            val text = extraction?.text

            if (extraction == null) {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(documentId, OcrFlowEvent.EXTRACTION_FAILED)
                privacyLogger.debug(SafeErrorCode.of("ocr_extraction_failed"), ocrMetadata(documentId))
                return OcrWorkOutcome.SUCCESS
            }

            if (text != null && extraction.hasText) {
                val normalizedText = text.replace(Regex("[\\s\\n\\r]+"), " ").trim()
                if (normalizedText.isBlank()) {
                    repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                    flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                    privacyLogger.debug(SafeErrorCode.of("ocr_no_readable_text"), ocrMetadata(documentId))
                    return OcrWorkOutcome.SUCCESS
                }

                if (extraction.failedPages > 0) {
                    // Some pages failed to OCR, but the pages that succeeded produced
                    // usable text. Persist that text as a normal success instead of
                    // discarding the whole document as FAILED; record the partial
                    // failure for observability and fall through to the success path.
                    flowObserver.record(
                        documentId = documentId,
                        event = OcrFlowEvent.PARTIAL_FAILURE,
                        metadata = mapOf(
                            "pageCount" to extraction.pageCount.toString(),
                            "successfulPages" to extraction.successfulPages.toString(),
                            "failedPages" to extraction.failedPages.toString()
                        )
                    )
                    privacyLogger.warn(
                        SafeErrorCode.of("ocr_partial_page_failure"),
                        ocrMetadata(
                            documentId,
                            "pageCount" to PrivacySafeString.count(extraction.pageCount),
                            "successfulPages" to PrivacySafeString.count(extraction.successfulPages),
                            "failedPages" to PrivacySafeString.count(extraction.failedPages)
                        )
                    )
                }

                val layout = CanonicalOcrLayoutBuilder.fromExtraction(extraction)
                val documentText = textCleaner.cleanToDocumentText(extraction).copy(
                    structuralSegments = structuralSegmenter.analyze(layout).segments
                )
                val analysis = try {
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_STARTED)
                    val namingMode = settingsRepository.documentNamingModeFlow.first()
                    val detectedLanguage = runCatching { languageDetector.detect(documentText) }
                        .getOrElse {
                            privacyLogger.debug(SafeErrorCode.of("language_id_detection_failed"), ocrMetadata(documentId))
                            null
                        }
                    analyzer.analyzeWithCorrectionMemory(
                        ocrText = documentText,
                        createdAtMillis = document.createdAt,
                        namingMode = namingMode,
                        detectedLanguage = detectedLanguage
                    )
                } catch (e: Exception) {
                    privacyLogger.error(SafeErrorCode.of("document_analysis_failed"), ocrMetadata(documentId))
                    repository.updateOcrStatus(documentId, normalizedText, OcrStatus.FAILED)
                    flowObserver.record(documentId, OcrFlowEvent.ANALYSIS_FAILED)
                    return OcrWorkOutcome.SUCCESS
                }
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.ANALYSIS_DONE,
                    metadata = mapOf(
                        "documentType" to analysis.documentType.name,
                        "confidenceBand" to confidenceBand(analysis.confidence.overall)
                    )
                )

                val artifactWrite = extraction.toReadyArtifact(layout)
                val derivedCache = artifactWrite.layoutHash?.let { layoutHash ->
                    artifactWrite.extractedTextSnapshot?.let { snapshot ->
                        derivedEntityCacheBuilder.build(
                            extractedTextSnapshot = snapshot,
                            sourceLayoutHash = layoutHash,
                            layout = layout
                        )
                    }
                }
                val userFacingType = analysis.recognitionSuggestedType.takeIf {
                    analysis.recognitionStatus == RecognitionSuggestionStatus.SUGGESTION &&
                        analysis.recognitionStrength != SuggestionStrength.LOW
                }
                val hasUserFacingSuggestion = userFacingType != null
                if (hasUserFacingSuggestion) {
                    smartNamingShadowStatsRecorder.recordEvent(SmartNamingShadowEvent.SHOWN)
                }

                repository.updateOcrSuccessWithArtifact(
                    id = documentId,
                    text = normalizedText,
                    category = userFacingType?.categoryKey,
                    suggestedName = analysis.suggestedName.takeIf { hasUserFacingSuggestion },
                    analysisType = userFacingType?.name,
                    analysisIssuer = analysis.entities.issuer.takeIf { hasUserFacingSuggestion },
                    analysisDate = analysis.entities.date.takeIf { hasUserFacingSuggestion },
                    analysisConfidence = analysis.confidence.overall.takeIf { hasUserFacingSuggestion },
                    analysisSignalFingerprint = analysis.analysisSignalFingerprint.takeIf { hasUserFacingSuggestion },
                    namingFinalPrivacyBand = analysis.nameDecision.suppression.finalPrivacyBand,
                    namingSuppressedFieldCount = analysis.nameDecision.suppression.suppressedFieldCount(),
                    artifact = artifactWrite,
                    derivedCache = derivedCache
                )
                flowObserver.record(documentId, OcrFlowEvent.SUCCESS_WRITTEN)

                privacyLogger.debug(
                    SafeErrorCode.of("document_analysis_done"),
                    ocrMetadata(
                        documentId,
                        "documentType" to PrivacySafeString.safe(analysis.documentType.categoryKey)
                    )
                )
                OcrWorkOutcome.SUCCESS
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.NO_TEXT)
                flowObserver.record(documentId, OcrFlowEvent.NO_TEXT)
                privacyLogger.debug(SafeErrorCode.of("ocr_no_readable_text"), ocrMetadata(documentId))
                OcrWorkOutcome.SUCCESS
            }
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("ocr_processor_failed"), ocrMetadata(documentId))
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.RETRY_SCHEDULED,
                    metadata = mapOf("attempt" to runAttemptCount.toString())
                )
                OcrWorkOutcome.RETRY
            } else {
                repository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
                flowObserver.record(
                    documentId = documentId,
                    event = OcrFlowEvent.FINAL_FAILURE_WRITTEN,
                    metadata = mapOf("attempt" to runAttemptCount.toString())
                )
                OcrWorkOutcome.SUCCESS
            }
        }
    }

    private fun confidenceBand(confidence: Float): String = when {
        confidence >= 0.7f -> "HIGH"
        confidence >= 0.4f -> "MEDIUM"
        else -> "LOW"
    }

    private fun com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult.suppressedFieldCount(): Int =
        suppressedForPrivacy.size + suppressedForLowValidity.size + suppressedForPolicy.size

    private fun ocrMetadata(
        documentId: Long,
        vararg values: Pair<String, PrivacySafeString>
    ): PrivacyMetadata =
        PrivacyMetadata.of(
            "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
            *values
        )

    private fun OcrExtractionResult.toReadyArtifact(layout: CanonicalOcrLayout): OcrArtifactWrite {
        val layoutJson = CanonicalOcrLayoutCodec.encode(layout)
        val extractedSnapshot = layout.extractedTextSnapshot
        return OcrArtifactWrite(
            status = DocumentOcrArtifactStatus.READY,
            errorCode = null,
            needsReprocess = false,
            lastProcessedAt = System.currentTimeMillis(),
            sourceKind = source.name,
            engine = source.engineName(),
            engineVersion = source.engineVersion(),
            artifactVersion = ARTIFACT_VERSION,
            layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            derivedTextVersion = CanonicalOcrLayoutContract.DERIVED_TEXT_VERSION,
            layoutHash = CanonicalOcrLayoutCodec.layoutHash(layout),
            extractedTextHash = CanonicalOcrLayoutCodec.extractedTextHash(extractedSnapshot),
            qualitySummaryJson = OcrQualityScorer.encode(qualitySummary),
            layoutJson = layoutJson,
            extractedTextSnapshot = extractedSnapshot
        )
    }

    private fun OcrExtractionSource.engineName(): String = when (this) {
        OcrExtractionSource.OCR -> ENGINE_ML_KIT_LATIN
        OcrExtractionSource.NATIVE_PDF_TEXT -> ENGINE_ANDROID_NATIVE_PDF_TEXT
    }

    private fun OcrExtractionSource.engineVersion(): String = when (this) {
        OcrExtractionSource.OCR -> ENGINE_VERSION_ML_KIT_BUNDLED_LATIN
        OcrExtractionSource.NATIVE_PDF_TEXT -> ENGINE_VERSION_ANDROID_PLATFORM
    }

    private companion object {
        private const val MAX_RETRY_ATTEMPTS = 2
        private const val ARTIFACT_VERSION = 1
        private const val ENGINE_ML_KIT_LATIN = "ML_KIT_TEXT_RECOGNITION_LATIN"
        private const val ENGINE_ANDROID_NATIVE_PDF_TEXT = "ANDROID_NATIVE_PDF_TEXT"
        private const val ENGINE_VERSION_ML_KIT_BUNDLED_LATIN = "bundled-latin-v1"
        private const val ENGINE_VERSION_ANDROID_PLATFORM = "android-platform"
    }
}

enum class OcrWorkOutcome {
    SUCCESS,
    RETRY,
    FAILURE
}
