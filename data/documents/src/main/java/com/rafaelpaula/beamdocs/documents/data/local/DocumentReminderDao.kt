package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentReminderDao {
    @Query("SELECT * FROM document_reminders WHERE isPending = 0 ORDER BY dueDate ASC")
    fun observeCommitted(): Flow<List<DocumentReminderEntity>>

    @Query("SELECT * FROM document_reminders WHERE isPending = 0 ORDER BY dueDate ASC")
    suspend fun getCommittedSnapshot(): List<DocumentReminderEntity>

    @Query("SELECT * FROM document_reminders WHERE documentId = :documentId ORDER BY dueDate ASC")
    fun observeByDocumentId(documentId: Long): Flow<List<DocumentReminderEntity>>

    @Query("SELECT * FROM document_reminders WHERE documentId = :documentId ORDER BY dueDate ASC")
    suspend fun getByDocumentId(documentId: Long): List<DocumentReminderEntity>

    @Query("SELECT * FROM document_reminders WHERE reminderId = :reminderId")
    suspend fun getById(reminderId: String): DocumentReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentReminderEntity)

    @Query("UPDATE document_reminders SET isPending = 0, updatedAt = :updatedAt WHERE documentId = :documentId AND isPending = 1")
    suspend fun commitPendingForDocument(documentId: Long, updatedAt: Long)

    @Query("DELETE FROM document_reminders WHERE reminderId = :reminderId")
    suspend fun deleteById(reminderId: String)
}
