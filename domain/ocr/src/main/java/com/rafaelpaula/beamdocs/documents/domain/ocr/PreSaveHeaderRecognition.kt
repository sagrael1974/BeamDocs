package com.rafaelpaula.beamdocs.documents.domain.ocr

interface PreSaveHeaderRecognizer {
    suspend fun recognize(readablePdfPath: String, createdAtMillis: Long): PreSaveHeaderRecognitionResult

    suspend fun prewarm() = Unit
}

data class PreSaveHeaderRecognitionResult(
    val status: PreSaveHeaderRecognitionStatus,
    val documentType: String? = null,
    val categoryKey: String? = null,
    val safeSuggestedName: String? = null,
    val safeProposedFolderName: String? = null,
    val safeDate: String? = null,
    val confidenceBand: PreSaveHeaderConfidenceBand = PreSaveHeaderConfidenceBand.NONE
) {
    val hasSuggestion: Boolean
        get() = status == PreSaveHeaderRecognitionStatus.READY &&
            (!safeSuggestedName.isNullOrBlank() || !safeProposedFolderName.isNullOrBlank())
}

enum class PreSaveHeaderRecognitionStatus {
    IDLE,
    RUNNING,
    READY,
    NO_SIGNAL,
    FAILED
}

enum class PreSaveHeaderConfidenceBand {
    NONE,
    LOW,
    MEDIUM,
    HIGH
}
