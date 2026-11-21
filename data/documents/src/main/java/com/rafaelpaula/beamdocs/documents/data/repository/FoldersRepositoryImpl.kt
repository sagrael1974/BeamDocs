package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderPreferenceEntity
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.MAX_FOLDER_NAME_LENGTH
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FoldersRepositoryImpl @Inject constructor(
    private val folderDao: FolderDao,
    private val folderPreferenceDao: FolderPreferenceDao,
    private val documentsDao: DocumentsDao,
    private val database: AppDatabase,
    private val clock: Clock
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
        if (folderDao.countByNameIgnoreCase(normalizedName) > 0) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }

        return try {
            folderDao.insertFolder(FolderEntity(name = normalizedName, createdAt = clock.millis()))
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }
    }

    override suspend fun deleteFolder(id: Long) {
        // Full deletion (if we ever need it, but currently we use deleteFolderKeepingDocuments)
        database.withTransaction {
            documentsDao.updateDocumentsFolderByFolderId(id, null)
            folderPreferenceDao.deletePreferencesForFolder(id)
            folderDao.deleteFolder(id)
        }
    }

    override suspend fun deleteFolderKeepingDocuments(id: Long) {
        database.withTransaction {
            documentsDao.updateDocumentsFolderByFolderId(id, null)
            folderPreferenceDao.deletePreferencesForFolder(id)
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

        val folder = folderDao.findFolderById(id) ?: return
        if (folderDao.countByNameIgnoreCaseExcludingId(normalizedName, id) > 0) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }
        try {
            folderDao.updateFolder(folder.copy(name = normalizedName))
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            throw FolderException.FolderAlreadyExists(normalizedName)
        }
    }

    override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) {
        folderDao.updatePinned(folderId, pinned)
    }

    override suspend fun getFolderById(id: Long): FolderItem? =
        folderDao.findFolderById(id)?.toDomain()

    override suspend fun recordFolderPreference(category: String?, folderId: Long?) {
        val normalizedCategory = category?.trim()?.takeIf { it.isNotBlank() } ?: return
        val targetFolderId = folderId ?: return
        val now = clock.millis()
        val current = folderPreferenceDao.getPreference(normalizedCategory, targetFolderId)

        folderPreferenceDao.upsertPreference(
            current?.copy(
                count = current.count + 1,
                lastUsedAt = now
            ) ?: FolderPreferenceEntity(
                category = normalizedCategory,
                folderId = targetFolderId,
                count = 1,
                lastUsedAt = now
            )
        )
    }

    override suspend fun getPreferredFolderForCategory(category: String): FolderItem? {
        val minLastUsedAt = clock.millis() - PREFERENCE_MAX_AGE_MS
        val preference = folderPreferenceDao.getBestPreference(
            category = category,
            minCount = PREFERENCE_MIN_COUNT,
            minLastUsedAt = minLastUsedAt
        ) ?: return null

        return folderDao.findFolderById(preference.folderId)?.toDomain()
    }


    private companion object {
        const val PREFERENCE_MIN_COUNT = 1
        const val PREFERENCE_MAX_AGE_MS = 365L * 24L * 60L * 60L * 1000L
    }
}
