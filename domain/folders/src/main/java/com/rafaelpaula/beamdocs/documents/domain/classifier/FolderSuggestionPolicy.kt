package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import java.util.Locale

enum class FolderSuggestionConfidence {
    HIGH,
    NOT_HIGH;

    companion object {
        fun from(strength: SuggestionStrength?): FolderSuggestionConfidence =
            if (strength == SuggestionStrength.HIGH) HIGH else NOT_HIGH

        fun fromHighConfidence(isHighConfidence: Boolean): FolderSuggestionConfidence =
            if (isHighConfidence) HIGH else NOT_HIGH

        fun fromAnalysisConfidence(confidence: Float?): FolderSuggestionConfidence =
            if (confidence != null && RecognitionThresholds.isDetected(confidence)) HIGH else NOT_HIGH
    }
}

sealed interface FolderSuggestion {
    data class Allowed(val categoryKey: String) : FolderSuggestion
    data object None : FolderSuggestion
}

object FolderSuggestionPolicy {
    private val folderableCategoryKeys = setOf(
        DocumentClassifier.KEY_INVOICE,
        DocumentClassifier.KEY_RECEIPT,
        DocumentClassifier.KEY_CONTRACT,
        DocumentClassifier.KEY_TAX,
        DocumentClassifier.KEY_NOTE,
        DocumentClassifier.KEY_MEDICAL,
        DocumentClassifier.KEY_BANK
    )

    fun computeFolderSuggestion(
        categoryKey: String?,
        confidence: FolderSuggestionConfidence,
        hasConflicts: Boolean = false
    ): FolderSuggestion {
        val normalizedCategory = categoryKey
            ?.trim()
            ?.lowercase(Locale.US)
            ?.takeIf { it.isNotBlank() }
            ?: return FolderSuggestion.None

        return if (
            confidence == FolderSuggestionConfidence.HIGH &&
            !hasConflicts &&
            normalizedCategory in folderableCategoryKeys
        ) {
            FolderSuggestion.Allowed(normalizedCategory)
        } else {
            FolderSuggestion.None
        }
    }
}
