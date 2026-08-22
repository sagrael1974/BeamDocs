package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH

object FolderHubCreateFromQueryPolicy {
    fun candidate(
        query: String,
        existingFolders: List<FolderItem>
    ): String? {
        val normalizedName = normalizeFolderName(query)
        if (normalizedName.isBlank()) return null
        if (normalizedName.length > MAX_FOLDER_NAME_LENGTH) return null
        if (normalizedName.none { it.isLetterOrDigit() }) return null
        if (existingFolders.any { it.name.equals(normalizedName, ignoreCase = true) }) return null
        return normalizedName
    }

    fun normalizeFolderName(value: String): String =
        value.trim().replace(WhitespaceRegex, " ")

    private val WhitespaceRegex = Regex("\\s+")
}
