package com.rafaelpaula.beamdocs.folders.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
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

    /**
     * Categories that may propose creating a new folder. Deliberately narrower than
     * [folderableCategoryKeys]: an alias lets `insurance`, `official_letter`, `car` and `work`
     * reach an existing folder, but never proposes a new one.
     */
    private val newFolderCategoryKeys = setOf(
        DocumentCategoryKeys.INVOICE,
        DocumentCategoryKeys.RECEIPT,
        DocumentCategoryKeys.CONTRACT,
        DocumentCategoryKeys.TAX,
        DocumentCategoryKeys.NOTE,
        DocumentCategoryKeys.MEDICAL,
        DocumentCategoryKeys.BANK
    )

    /**
     * Whether a category may propose creating a new folder: high confidence, no conflict and one
     * of the seven new-folder categories. Reading a proposal never creates the folder.
     */
    fun computeNewFolderProposal(
        categoryKey: String?,
        confidence: FolderSuggestionConfidence,
        hasConflicts: Boolean = false
    ): FolderSuggestion {
        val normalizedCategory = normalizedCategoryKey(categoryKey) ?: return FolderSuggestion.None
        return if (
            confidence == FolderSuggestionConfidence.HIGH &&
            !hasConflicts &&
            normalizedCategory in newFolderCategoryKeys
        ) {
            FolderSuggestion.Allowed(normalizedCategory)
        } else {
            FolderSuggestion.None
        }
    }

    fun computeFolderSuggestion(
        categoryKey: String?,
        confidence: FolderSuggestionConfidence,
        hasConflicts: Boolean = false
    ): FolderSuggestion {
        val normalizedCategory = normalizedCategoryKey(categoryKey) ?: return FolderSuggestion.None

        return if (
            confidence != FolderSuggestionConfidence.NOT_ALLOWED &&
            !hasConflicts &&
            isFolderableCategory(normalizedCategory)
        ) {
            FolderSuggestion.Allowed(normalizedCategory)
        } else {
            FolderSuggestion.None
        }
    }

    /**
     * Returns whether a stable category key can participate in Smart Organization.
     *
     * Consumers use this to fail closed when a folderable category has no
     * corresponding alias configuration.
     */
    fun isFolderableCategory(categoryKey: String?): Boolean =
        normalizedCategoryKey(categoryKey) in folderableCategoryKeys

    private fun normalizedCategoryKey(categoryKey: String?): String? =
        categoryKey
            ?.trim()
            ?.lowercase(Locale.US)
            ?.takeIf { it.isNotBlank() }
}
