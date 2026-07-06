package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import javax.inject.Inject
import java.util.Locale

/**
 * Orchestrates the Document Intelligence pipeline.
 */
class DocumentAnalyzer @Inject constructor(
    private val textCleaner: TextCleaner,
    private val entityReader: OcrTextEntityReader,
    private val candidateExtractor: DocumentCandidateExtractor,
    private val understandingEngine: DocumentUnderstandingEngine,
    private val modelClassifier: DocumentTypeModelClassifier,
    private val correctionMemoryRepository: CorrectionMemoryRepository? = null,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) : DocumentIntelligenceAnalyzer {

    override fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult {
        return analyze(ocrText, createdAtMillis, DocumentNamingMode.PRIVATE)
    }

    override fun analyze(
        ocrText: String,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode
    ): DocumentAnalysisResult {
        val text = textCleaner.cleanToDocumentText(ocrText)
        return analyze(text, createdAtMillis, namingMode)
    }

    override fun analyze(ocrText: OcrDocumentText, createdAtMillis: Long): DocumentAnalysisResult {
        return analyze(ocrText, createdAtMillis, DocumentNamingMode.PRIVATE)
    }

    override fun analyze(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode
    ): DocumentAnalysisResult {
        return analyze(ocrText, createdAtMillis, namingMode, detectedLanguage = null)
    }

    override fun analyze(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode,
        detectedLanguage: DetectedLanguage?
    ): DocumentAnalysisResult {
        val context = buildAnalysisContext(ocrText, detectedLanguage)
        val understanding = understandingEngine.understand(
            candidateSet = context.candidateSet,
            createdAtMillis = createdAtMillis,
            modelSignal = context.modelSignal,
            namingMode = namingMode
        )
        return completeAnalysis(context, understanding)
    }

    override suspend fun analyzeWithCorrectionMemory(
        ocrText: OcrDocumentText,
        createdAtMillis: Long,
        namingMode: DocumentNamingMode,
        detectedLanguage: DetectedLanguage?
    ): DocumentAnalysisResult {
        val context = buildAnalysisContext(ocrText, detectedLanguage)
        val understanding = understandingEngine.understandWithCorrectionMemory(
            candidateSet = context.candidateSet,
            createdAtMillis = createdAtMillis,
            modelSignal = context.modelSignal,
            namingMode = namingMode,
            correctionMemoryBoostProvider = ::resolveCorrectionMemoryBoost
        )
        return completeAnalysis(context, understanding)
    }

    private fun buildAnalysisContext(
        ocrText: OcrDocumentText,
        detectedLanguage: DetectedLanguage?
    ): AnalysisContext {
        val text = ocrText
        val detectedEntities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(
            text = text,
            detectedEntities = detectedEntities,
            detectedLanguage = detectedLanguage
        )
        val modelSignal = modelClassifier.classify(text, candidateSet)
        return AnalysisContext(
            detectedEntities = detectedEntities,
            candidateSet = candidateSet,
            modelSignal = modelSignal
        )
    }

    private fun completeAnalysis(
        context: AnalysisContext,
        understanding: DocumentUnderstandingResult
    ): DocumentAnalysisResult {
        val candidateSet = context.candidateSet
        val modelSignal = context.modelSignal
        val typeResult = candidateSet.classification

        privacyLogger.debug(
            SafeErrorCode.of("document_intelligence_done"),
            PrivacyMetadata.of(
                "documentType" to PrivacySafeString.safe(understanding.analysis.documentType.name),
                "score" to PrivacySafeString.safe(typeResult.score.safeScore()),
                "secondType" to PrivacySafeString.fromAllowlisted(typeResult.secondBestType?.name ?: "none"),
                "secondScore" to PrivacySafeString.safe(typeResult.secondBestScore.safeScore()),
                "confidence" to PrivacySafeString.safe(understanding.analysis.confidence.overall.safeScore()),
                "candidates" to PrivacySafeString.count(understanding.candidates.size),
                "entityTypes" to PrivacySafeString.count(context.detectedEntities.map { it.type }.distinct().size),
                "modelType" to PrivacySafeString.fromAllowlisted(modelSignal?.suggestedType?.name ?: "none"),
                "modelConfidence" to PrivacySafeString.safe((modelSignal?.confidence ?: 0f).safeScore()),
                "evidenceCount" to PrivacySafeString.count(typeResult.evidence.size)
            )
        )

        return understanding.analysis.copy(
            modelSuggestedType = modelSignal?.suggestedType,
            modelConfidence = modelSignal?.confidence ?: 0f
        )
    }

    private suspend fun resolveCorrectionMemoryBoost(
        candidateSet: DocumentCandidateSet,
        confidence: ConfidenceBreakdown,
        signalFingerprint: CorrectionMemorySignalFingerprint?
    ): CorrectionMemoryTypeBoost? {
        val repository = correctionMemoryRepository ?: return null
        val selected = candidateSet.selected
        return runCatching {
            repository.getDocumentTypeBoost(
                analysisType = selected.type.name,
                issuer = selected.entities.issuer,
                signalFingerprint = signalFingerprint,
                candidateType = selected.type,
                confidence = confidence.overall
            )
        }.getOrElse {
            privacyLogger.warn(
                SafeErrorCode.of("document_type_boost_lookup_failed"),
                PrivacyMetadata.of("documentType" to PrivacySafeString.safe(selected.type.name))
            )
            null
        }
    }

    private fun Float.safeScore(): String = String.format(Locale.US, "%.2f", this)

    private data class AnalysisContext(
        val detectedEntities: List<OcrTextEntitySpan>,
        val candidateSet: DocumentCandidateSet,
        val modelSignal: ModelUnderstandingSignal?
    )
}
