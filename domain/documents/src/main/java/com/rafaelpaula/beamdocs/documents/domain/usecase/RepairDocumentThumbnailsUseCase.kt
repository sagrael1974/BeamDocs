package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject

class RepairDocumentThumbnailsUseCase @Inject constructor(
    private val repository: DocumentsRepository
) {
    suspend operator fun invoke(): Int = repository.repairThumbnails()
}
