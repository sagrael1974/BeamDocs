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
 * Filter options for the document list.
 */
sealed class FolderFilter {
    object All : FolderFilter()
    object Unfiled : FolderFilter()
    object PendingSignature : FolderFilter()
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
