package com.rafaelpaula.beamdocs.documents.domain.ocr

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef

interface PreSaveHeaderRecognizer {
    /**
     * Recognises the header of the artifact [ref] points at. The recogniser owns the readable copy,
     * so no caller passes a path and no caller resolves absence: an unresolvable or unreadable
     * artifact yields [PreSaveHeaderRecognitionStatus.NO_SIGNAL].
     */
    suspend fun recognize(ref: ArtifactRef, createdAtMillis: Long): PreSaveHeaderRecognitionResult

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
