package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.folders.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Folders and documents held together, so a folder command changes both as the database does:
 * deleting a folder keeping its documents removes the folder and leaves its documents unfiled, and
 * the count lookup counts the folder's committed documents. Every write is recorded in [writes];
 * a failure set on a command makes that command throw before anything changes. Synthetic names
 * only; nothing is logged.
 */
internal class FolderLibraryFake(
    initialFolders: List<FolderItem>,
    initialDocuments: List<DocumentItem>
) : FoldersRepository {
    val documents = FakeDocumentsRepository(initialDocuments)
    val folders = MutableStateFlow(initialFolders)

    /** Every folder write in order, e.g. `delete-keeping:7`; reads are not recorded. */
    val writes = mutableListOf<String>()

    /** Thrown by the count lookup, as a failing read would. */
    var countFailure: Throwable? = null

    /** Thrown by [createFolder]: a [com.rafaelpaula.beamdocs.folders.domain.model.FolderException] rejects, anything else fails. */
    var createFailure: Throwable? = null

    /** Thrown by [deleteFolderKeepingDocuments]; folder and assignments stay as they were. */
    var deleteFailure: Throwable? = null

    /** While true a created folder is stored and readable by id but not yet in [folders]. */
    var holdCreatedFolders = false
    private val heldFolders = mutableListOf<FolderItem>()
    private var nextId = (initialFolders.maxOfOrNull { it.id } ?: 0L) + 1L

    init {
        documents.folderCountSource = { folderId ->
            countFailure?.let { throw it }
            documents.documents.value.count { it.folderId == folderId && !it.isPending }
        }
    }

    /** Publishes the folders [holdCreatedFolders] kept back. */
    fun releaseHeldFolders() {
        folders.value = folders.value + heldFolders
        heldFolders.clear()
    }

    override fun getFolders(): Flow<List<FolderItem>> = folders

    override suspend fun createFolder(name: String): Long {
        writes += "create"
        createFailure?.let { throw it }
        val folder = FolderItem(id = nextId++, name = name, createdAt = CREATED_AT + nextId)
        if (holdCreatedFolders) heldFolders += folder else folders.value = folders.value + folder
        return folder.id
    }

    override suspend fun deleteFolder(id: Long) = unsupported("deleteFolder")

    override suspend fun deleteFolderKeepingDocuments(id: Long) {
        writes += "delete-keeping:$id"
        deleteFailure?.let { throw it }
        documents.documents.value = documents.documents.value.map { document ->
            if (document.folderId == id) document.copy(folderId = null) else document
        }
        folders.value = folders.value.filterNot { it.id == id }
    }

    override suspend fun renameFolder(id: Long, newName: String) {
        writes += "rename:$id"
        folders.value = folders.value.map { if (it.id == id) it.copy(name = newName) else it }
    }

    override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) {
        writes += "pin:$folderId:$pinned"
        folders.value = folders.value.map { if (it.id == folderId) it.copy(isPinned = pinned) else it }
    }

    override suspend fun getFolderById(id: Long): FolderItem? =
        (folders.value + heldFolders).firstOrNull { it.id == id }

    override suspend fun recordFolderPreference(category: String?, folderId: Long?) {
        writes += "preference:$folderId"
    }

    override suspend fun getPreferredFolderForCategory(category: String): FolderItem? =
        unsupported("getPreferredFolderForCategory")

    private fun unsupported(name: String): Nothing =
        throw UnsupportedOperationException("FolderLibraryFake does not support $name")

    private companion object {
        const val CREATED_AT = 1_000L
    }
}
