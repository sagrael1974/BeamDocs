package com.rafaelpaula.beamdocs.documents.ui.list

import java.text.Normalizer

object DocumentSearchMatcher {

    /**
     * Normalizes a string by converting it to lowercase, trimming whitespace,
     * and removing diacritics (e.g., "Rachunęk" -> "rachunek").
     */
    fun normalize(text: String): String {
        val trimmedLowercase = text.trim().lowercase()
        val normalized = Normalizer.normalize(
            trimmedLowercase.replace("ł", "l"),
            Normalizer.Form.NFD
        )
        return normalized.replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    }

    /**
     * Checks if a [DocumentUiModel] matches the given search [query].
     * Normalizes both the query and the document fields before comparison.
     */
    fun matchesSearchQuery(
        document: DocumentUiModel,
        query: String,
        isPro: Boolean,
        translatedCategory: String?
    ): Boolean {
        if (query.isBlank()) return true

        val tokens = normalize(query).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true

        val normalizedDisplayName = normalize(document.displayName)
        val normalizedSuggestedName = document.suggestedName?.let { normalize(it) }
        val normalizedFolderName = document.folderName?.let { normalize(it) }
        val normalizedCategory = translatedCategory?.let { normalize(it) }
        val normalizedExtractedText = if (isPro) document.extractedText?.let { normalize(it) } else null

        return tokens.all { token ->
            val inDisplayName = normalizedDisplayName.contains(token)
            val inSuggestedName = normalizedSuggestedName?.contains(token) == true
            val inFolderName = normalizedFolderName?.contains(token) == true
            val inCategory = normalizedCategory?.contains(token) == true
            val inExtractedText = normalizedExtractedText?.contains(token) == true

            inDisplayName || inSuggestedName || inFolderName || inCategory || inExtractedText
        }
    }
}
