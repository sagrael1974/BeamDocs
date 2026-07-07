package com.rafaelpaula.beamdocs.documents.ui.detail

object DetailSmartSuggestionPolicy {

    fun evaluate(
        suggestedName: String?,
        displayName: String,
        folderId: Long?,
        proposedFolderName: String?
    ): DetailSmartSuggestionDecision {
        val actionableName = suggestedName
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != displayName.trim() }
        val actionableFolder = proposedFolderName
            ?.trim()
            ?.takeIf { it.isNotBlank() && folderId == null }

        val variant = when {
            actionableName != null && actionableFolder != null -> DetailSmartSuggestionVariant.NameAndFolder
            actionableName != null -> DetailSmartSuggestionVariant.NameOnly
            actionableFolder != null -> DetailSmartSuggestionVariant.FolderOnly
            else -> DetailSmartSuggestionVariant.None
        }

        return DetailSmartSuggestionDecision(
            hasActionableName = actionableName != null,
            hasActionableFolder = actionableFolder != null,
            variant = variant
        )
    }
}

data class DetailSmartSuggestionDecision(
    val hasActionableName: Boolean,
    val hasActionableFolder: Boolean,
    val variant: DetailSmartSuggestionVariant
) {
    val shouldShow: Boolean
        get() = variant != DetailSmartSuggestionVariant.None
}

enum class DetailSmartSuggestionVariant {
    NameOnly,
    FolderOnly,
    NameAndFolder,
    None
}
