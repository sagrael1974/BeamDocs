package com.rafaelpaula.beamdocs.backup.domain

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class EnqueueAutoBackupCatchUpUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val autoBackupScheduler: AutoBackupScheduler
) {
    suspend operator fun invoke(): Int {
        val documents = documentsRepository.getDocuments().first()
            .filterNot { it.isPending }
        return enqueueForIds(documents.map { it.id })
    }

    /** Enqueues only the documents committed by a restore, not a full-library sweep. */
    suspend fun forDocuments(documentIds: List<Long>): Int =
        enqueueForIds(documentIds)

    private fun enqueueForIds(documentIds: List<Long>): Int {
        val uniqueIds = documentIds.distinct()
        uniqueIds.forEach(autoBackupScheduler::enqueueNewPdf)
        return uniqueIds.size
    }
}
