package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import kotlinx.coroutines.flow.Flow

interface FoldersRepository {
    fun getFolders(): Flow<List<FolderItem>>
    suspend fun createFolder(name: String): Long
    suspend fun deleteFolder(id: Long)
    suspend fun deleteFolderKeepingDocuments(id: Long)
    suspend fun renameFolder(id: Long, newName: String)
    suspend fun setFolderPinned(folderId: Long, pinned: Boolean)
    suspend fun getFolderById(id: Long): FolderItem?
    suspend fun recordFolderPreference(category: String?, folderId: Long?)
    suspend fun getPreferredFolderForCategory(category: String): FolderItem?
}
