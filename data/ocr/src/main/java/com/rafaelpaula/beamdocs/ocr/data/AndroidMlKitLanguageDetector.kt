package com.rafaelpaula.beamdocs.ocr.data

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguageConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidMlKitLanguageDetector @Inject constructor(
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : DocumentLanguageDetector {

    private val languageIdentifier = LanguageIdentification.getClient(
        LanguageIdentificationOptions.Builder()
            .setConfidenceThreshold(MIN_RESULT_CONFIDENCE)
            .build()
    )

    override suspend fun detect(text: OcrDocumentText): DetectedLanguage? = withContext(dispatchers.default) {
        val sample = languageSample(text)
        if (sample.isBlank()) return@withContext null

        suspendRunCatching {
            languageIdentifier.identifyPossibleLanguages(sample).await()
                .asSequence()
                .filterNot { it.languageTag == UNDETERMINED_LANGUAGE }
                .maxByOrNull { it.confidence }
                ?.takeIf { it.confidence >= MIN_RESULT_CONFIDENCE }
                ?.let { language ->
                    DetectedLanguage(
                        code = language.languageTag.lowercase(),
                        confidenceBand = confidenceBand(language.confidence)
                    )
                }
        }.getOrElse {
            privacyLogger.debug(
                SafeErrorCode.of("language_id_unavailable"),
                PrivacyMetadata.of("source" to PrivacySafeString.safe(text.source.name))
            )
            null
        }
    }

    private fun languageSample(text: OcrDocumentText): String =
        text.rawLines
            .asSequence()
            .map(String::trim)
            .filter { it.length >= MIN_LINE_LENGTH }
            .take(MAX_SAMPLE_LINES)
            .joinToString(separator = "\n")
            .take(MAX_SAMPLE_CHARS)

    private fun confidenceBand(confidence: Float): DetectedLanguageConfidenceBand = when {
        confidence >= HIGH_CONFIDENCE -> DetectedLanguageConfidenceBand.HIGH
        confidence >= MEDIUM_CONFIDENCE -> DetectedLanguageConfidenceBand.MEDIUM
        else -> DetectedLanguageConfidenceBand.LOW
    }

    private companion object {
        private const val UNDETERMINED_LANGUAGE = "und"
        private const val MIN_RESULT_CONFIDENCE = 0.34f
        private const val MEDIUM_CONFIDENCE = 0.50f
        private const val HIGH_CONFIDENCE = 0.70f
        private const val MIN_LINE_LENGTH = 3
        private const val MAX_SAMPLE_LINES = 80
        private const val MAX_SAMPLE_CHARS = 4_000
    }
}
