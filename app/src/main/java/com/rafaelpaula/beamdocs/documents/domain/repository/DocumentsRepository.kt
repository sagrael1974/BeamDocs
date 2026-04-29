package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import kotlinx.coroutines.flow.Flow

interface DocumentsRepository {
    fun getDocuments(): Flow<List<DocumentItem>>
    suspend fun getDocument(id: Long): DocumentItem?
    suspend fun saveDocument(
        fileName: String,
        fileUri: String,
        thumbnailUri: String?,
        pageCount: Int
    ): Long
    suspend fun renameDocument(id: Long, newName: String)
    suspend fun deleteDocument(id: Long)
}
