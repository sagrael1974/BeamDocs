package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Domain model for a folder.
 */
data class FolderItem(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val isPinned: Boolean = false
)

/**
 * The existing folder a proposed name points to. A proposal and a folder are the
 * same target when their trimmed names match ignoring case, so a proposal never
 * becomes a second folder of the same name.
 */
fun List<FolderItem>.findByProposedName(name: String?): FolderItem? {
    val proposal = name?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return firstOrNull { it.name.equals(proposal, ignoreCase = true) }
}

/**
 * Filter options for the document list.
 */
sealed class FolderFilter {
    object All : FolderFilter()
    object Unfiled : FolderFilter()
    data class Folder(val id: Long, val name: String) : FolderFilter()
}

/**
 * Folder-specific exceptions.
 */
sealed class FolderException(message: String) : Exception(message) {
    class FolderAlreadyExists(name: String) : FolderException("Folder with name '$name' already exists.")
    class FolderNameTooLong(max: Int) : FolderException("Folder name exceeds maximum length of $max characters.")
    class FolderNameEmpty : FolderException("Folder name cannot be empty.")
}

const val MAX_FOLDER_NAME_LENGTH = 32
