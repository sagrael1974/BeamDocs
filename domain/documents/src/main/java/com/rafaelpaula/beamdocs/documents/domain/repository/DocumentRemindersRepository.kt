package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import kotlinx.coroutines.flow.Flow

interface DocumentRemindersRepository {
    fun observeCommittedReminders(): Flow<List<DocumentReminder>>
    fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>>
    suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder>
    suspend fun getReminder(reminderId: String): DocumentReminder?
    suspend fun upsertReminder(reminder: DocumentReminder)
    suspend fun commitPendingReminders(documentId: Long)
    suspend fun deleteReminder(reminderId: String)
}
