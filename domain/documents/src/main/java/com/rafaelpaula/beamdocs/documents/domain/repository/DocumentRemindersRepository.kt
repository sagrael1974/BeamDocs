package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import kotlinx.coroutines.flow.Flow

interface DocumentRemindersRepository {
    fun observeCommittedReminders(): Flow<List<DocumentReminder>>

    /** Every committed reminder, once. Used by the reschedule sweep, which is not a UI reader. */
    suspend fun getCommittedReminders(): List<DocumentReminder>
    fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>>
    suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder>
    suspend fun getReminder(reminderId: String): DocumentReminder?
    /**
     * Writes [reminder] as its document's only reminder and returns the ids it displaced.
     *
     * A document owns exactly one local reminder, so any sibling row is removed by the same write.
     * The returned ids let the caller cancel work that no longer has a record behind it.
     */
    suspend fun upsertReminder(reminder: DocumentReminder): List<String>
    suspend fun commitPendingReminders(documentId: Long)
    suspend fun deleteReminder(reminderId: String)
}
