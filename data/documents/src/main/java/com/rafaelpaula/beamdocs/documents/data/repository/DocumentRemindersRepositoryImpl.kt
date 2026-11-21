package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.toDomain
import com.rafaelpaula.beamdocs.documents.data.local.toEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class DocumentRemindersRepositoryImpl @Inject constructor(
    private val dao: DocumentReminderDao,
    private val clock: Clock
) : DocumentRemindersRepository {

    override fun observeCommittedReminders(): Flow<List<DocumentReminder>> =
        dao.observeCommitted().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getCommittedReminders(): List<DocumentReminder> =
        dao.getCommittedSnapshot().map { it.toDomain() }

    override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> =
        dao.observeByDocumentId(documentId).map { entities -> entities.map { it.toDomain() } }

    override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> =
        dao.getByDocumentId(documentId).map { it.toDomain() }

    override suspend fun getReminder(reminderId: String): DocumentReminder? =
        dao.getById(reminderId)?.toDomain()

    override suspend fun upsertReminder(reminder: DocumentReminder): List<String> =
        dao.replaceForDocument(reminder.toEntity())

    override suspend fun commitPendingReminders(documentId: Long) {
        dao.commitPendingForDocument(documentId, clock.millis())
    }

    override suspend fun deleteReminder(reminderId: String) {
        dao.deleteById(reminderId)
    }
}
