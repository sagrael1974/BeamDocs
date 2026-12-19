package com.rafaelpaula.beamdocs.documents.ui.list

import java.text.Normalizer

object DocumentSearchMatcher {

    /**
     * Normalizes a string by converting it to lowercase, trimming whitespace,
     * and removing diacritics (e.g., "Rachunęk" -> "rachunek").
     */
    fun normalize(text: String): String = fold(text.trim().lowercase())

    /**
     * The normalization after lower case: `ł` -> `l`, then diacritics stripped. The match owner
     * ([DocumentSearchMatchFinder]) folds each original character with it, so positions follow
     * exactly this normalization.
     */
    internal fun fold(lowercased: String): String {
        val normalized = Normalizer.normalize(
            lowercased.replace("ł", "l"),
            Normalizer.Form.NFD
        )
        return normalized.replace(CombiningDiacriticalMarks, "")
    }

    /** The query words, split as the search splits them. */
    internal fun queryTokens(query: String): List<String> =
        normalize(query).split(Regex("\\s+")).filter { it.isNotBlank() }

    private val CombiningDiacriticalMarks = "\\p{InCombiningDiacriticalMarks}+".toRegex()

    /**
     * Checks if a [DocumentUiModel] matches the given search [query].
     * Normalizes both the query and the document fields before comparison.
     */
    fun matchesSearchQuery(
        document: DocumentUiModel,
        query: String,
        translatedCategory: String?
    ): Boolean {
        if (query.isBlank()) return true

        val tokens = queryTokens(query)
        if (tokens.isEmpty()) return true

        val normalizedListTitle = normalize(document.listTitle)
        val normalizedFolderName = document.folderName?.let { normalize(it) }
        val normalizedCategory = translatedCategory?.let { normalize(it) }
        val normalizedExtractedText = document.extractedText?.let { normalize(it) }

        return tokens.all { token ->
            val inListTitle = normalizedListTitle.contains(token)
            val inFolderName = normalizedFolderName?.contains(token) == true
            val inCategory = normalizedCategory?.contains(token) == true
            val inExtractedText = normalizedExtractedText?.contains(token) == true

            inListTitle || inFolderName || inCategory || inExtractedText
        }
    }
}
