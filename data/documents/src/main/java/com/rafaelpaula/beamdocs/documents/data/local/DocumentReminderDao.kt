package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("SELECT reminderId FROM document_reminders WHERE documentId = :documentId")
    suspend fun getReminderIdsForDocument(documentId: Long): List<String>

    /**
     * Writes [entity] as the document's only reminder and returns the ids it displaced.
     *
     * The unique `documentId` index means the insert itself already replaces a sibling row, but
     * `REPLACE` reports nothing about what it removed. The ids are read inside the same
     * transaction so the caller can cancel the scheduled work that no longer has a record.
     */
    @Transaction
    suspend fun replaceForDocument(entity: DocumentReminderEntity): List<String> {
        val displaced = getReminderIdsForDocument(entity.documentId)
            .filterNot { it == entity.reminderId }
        upsert(entity)
        return displaced
    }

    @Query("UPDATE document_reminders SET isPending = 0, updatedAt = :updatedAt WHERE documentId = :documentId AND isPending = 1")
    suspend fun commitPendingForDocument(documentId: Long, updatedAt: Long)

    @Query("DELETE FROM document_reminders WHERE reminderId = :reminderId")
    suspend fun deleteById(reminderId: String)
}
