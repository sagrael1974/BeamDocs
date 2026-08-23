package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import java.util.Locale

enum class FolderSuggestionConfidence {
    HIGH,
    MEDIUM,
    NOT_ALLOWED;

    companion object {
        fun from(strength: SuggestionStrength?): FolderSuggestionConfidence = when (strength) {
            SuggestionStrength.HIGH -> HIGH
            SuggestionStrength.MEDIUM -> MEDIUM
            else -> NOT_ALLOWED
        }

        fun fromHighConfidence(isHighConfidence: Boolean): FolderSuggestionConfidence =
            if (isHighConfidence) HIGH else NOT_ALLOWED

        fun fromAnalysisConfidence(confidence: Float?): FolderSuggestionConfidence = when {
            RecognitionThresholds.isDetected(confidence) -> HIGH
            RecognitionThresholds.isVisible(confidence) -> MEDIUM
            else -> NOT_ALLOWED
        }
    }
}

sealed interface FolderSuggestion {
    data class Allowed(val categoryKey: String) : FolderSuggestion
    data object None : FolderSuggestion
}

object FolderSuggestionPolicy {
    private val folderableCategoryKeys = setOf(
        DocumentCategoryKeys.INVOICE,
        DocumentCategoryKeys.RECEIPT,
        DocumentCategoryKeys.CONTRACT,
        DocumentCategoryKeys.TAX,
        DocumentCategoryKeys.NOTE,
        DocumentCategoryKeys.MEDICAL,
        DocumentCategoryKeys.BANK,
        DocumentCategoryKeys.INSURANCE,
        DocumentCategoryKeys.OFFICIAL_LETTER,
        DocumentCategoryKeys.CAR,
        DocumentCategoryKeys.WORK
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
            confidence != FolderSuggestionConfidence.NOT_ALLOWED &&
            !hasConflicts &&
            normalizedCategory in folderableCategoryKeys
        ) {
            FolderSuggestion.Allowed(normalizedCategory)
        } else {
            FolderSuggestion.None
        }
    }
}
