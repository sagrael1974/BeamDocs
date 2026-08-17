package com.rafaelpaula.beamdocs.ocr.data.worker

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrDerivedEntityCacheBuilder
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowEvent
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrArtifactWrite
import javax.inject.Inject

class OcrArtifactPersistence @Inject constructor(
    private val repository: DocumentsRepository
) {
    private val smartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder()
    private val derivedEntityCacheBuilder = OcrDerivedEntityCacheBuilder.default()

    suspend fun persistSuccess(
        documentId: Long,
        normalizedText: String,
        extraction: OcrExtractionResult,
        payload: OcrAnalysisPayload
    ) {
        val analysis = payload.analysis
        val artifactWrite = extraction.toReadyArtifact(payload.layout)
        val derivedCache = artifactWrite.layoutHash?.let { layoutHash ->
            artifactWrite.extractedTextSnapshot?.let { snapshot ->
                derivedEntityCacheBuilder.build(
                    extractedTextSnapshot = snapshot,
                    sourceLayoutHash = layoutHash,
                    layout = payload.layout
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
    }

    private fun com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult.suppressedFieldCount(): Int =
        suppressedForPrivacy.size + suppressedForLowValidity.size + suppressedForPolicy.size

    private fun OcrExtractionResult.toReadyArtifact(
        layout: CanonicalOcrLayout
    ): OcrArtifactWrite {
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
            layoutJson = CanonicalOcrLayoutCodec.encode(layout),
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
        const val ARTIFACT_VERSION = 1
        const val ENGINE_ML_KIT_LATIN = "ML_KIT_TEXT_RECOGNITION_LATIN"
        const val ENGINE_ANDROID_NATIVE_PDF_TEXT = "ANDROID_NATIVE_PDF_TEXT"
        const val ENGINE_VERSION_ML_KIT_BUNDLED_LATIN = "bundled-latin-v1"
        const val ENGINE_VERSION_ANDROID_PLATFORM = "android-platform"
    }
}
