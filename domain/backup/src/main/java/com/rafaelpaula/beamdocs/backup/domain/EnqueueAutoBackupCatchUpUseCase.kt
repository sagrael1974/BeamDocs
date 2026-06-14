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
        documents.forEach { document ->
            autoBackupScheduler.enqueueNewPdf(document.id)
        }
        return documents.size
    }
}
