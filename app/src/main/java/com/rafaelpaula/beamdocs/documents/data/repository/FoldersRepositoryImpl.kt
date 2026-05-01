package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FoldersRepositoryImpl @Inject constructor(
    private val folderDao: FolderDao,
    private val documentsDao: DocumentsDao,
    private val database: AppDatabase
) : FoldersRepository {

    override fun getFolders(): Flow<List<FolderItem>> = 
        folderDao.getAllFolders().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun createFolder(name: String): Long {
        val normalizedName = name.trim().replace(Regex("\\s+"), " ")
        
        if (normalizedName.isEmpty()) {
            throw FolderException.FolderNameEmpty()
        }
        
        if (normalizedName.length > MAX_FOLDER_NAME_LENGTH) {
            throw FolderException.FolderNameTooLong(MAX_FOLDER_NAME_LENGTH)
        }

        return try {
            folderDao.insertFolder(FolderEntity(name = normalizedName))
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }
    }

    override suspend fun deleteFolder(id: Long) {
        // Full deletion (if we ever need it, but currently we use deleteFolderKeepingDocuments)
        database.withTransaction {
            documentsDao.updateDocumentsFolderByFolderId(id, null)
            folderDao.deleteFolder(id)
        }
    }

    override suspend fun deleteFolderKeepingDocuments(id: Long) {
        database.withTransaction {
            documentsDao.updateDocumentsFolderByFolderId(id, null)
            folderDao.deleteFolder(id)
        }
    }

    override suspend fun renameFolder(id: Long, newName: String) {
        val normalizedName = newName.trim().replace(Regex("\\s+"), " ")
        
        if (normalizedName.isEmpty()) {
            throw FolderException.FolderNameEmpty()
        }
        
        if (normalizedName.length > MAX_FOLDER_NAME_LENGTH) {
            throw FolderException.FolderNameTooLong(MAX_FOLDER_NAME_LENGTH)
        }

        val folder = folderDao.getFolderById(id) ?: return
        try {
            folderDao.updateFolder(folder.copy(name = normalizedName))
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }
    }

    override suspend fun getFolderById(id: Long): FolderItem? =
        folderDao.getFolderById(id)?.toDomain()

    private fun FolderEntity.toDomain() = FolderItem(
        id = id,
        name = name,
        createdAt = createdAt
    )
}
