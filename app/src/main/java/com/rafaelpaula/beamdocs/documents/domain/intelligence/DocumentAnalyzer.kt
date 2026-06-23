package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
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
        val text = ocrText
        val detectedEntities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(
            text = text,
            detectedEntities = detectedEntities,
            detectedLanguage = detectedLanguage
        )
        val modelSignal = modelClassifier.classify(text, candidateSet)
        val understanding = understandingEngine.understand(
            candidateSet = candidateSet,
            createdAtMillis = createdAtMillis,
            modelSignal = modelSignal,
            namingMode = namingMode
        )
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
                "entityTypes" to PrivacySafeString.count(detectedEntities.map { it.type }.distinct().size),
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

    private fun Float.safeScore(): String = String.format(Locale.US, "%.2f", this)
}
