package com.rafaelpaula.beamdocs.documents.domain.intelligence

data class DetectedLanguage(
    val code: String,
    val confidenceBand: DetectedLanguageConfidenceBand
) {
    init {
        require(code.matches(LANGUAGE_CODE_REGEX)) { "Language code must be BCP-47-like and log-safe." }
    }

    companion object {
        private val LANGUAGE_CODE_REGEX = Regex("[a-z]{2,3}(?:-[A-Za-z0-9]{2,8})*")
    }
}

enum class DetectedLanguageConfidenceBand {
    HIGH,
    MEDIUM,
    LOW
}

interface DocumentLanguageDetector {
    suspend fun detect(text: OcrDocumentText): DetectedLanguage?
}

object NoOpDocumentLanguageDetector : DocumentLanguageDetector {
    override suspend fun detect(text: OcrDocumentText): DetectedLanguage? = null
}
