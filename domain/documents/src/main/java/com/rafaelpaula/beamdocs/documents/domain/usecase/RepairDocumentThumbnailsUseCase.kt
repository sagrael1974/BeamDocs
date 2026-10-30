package com.rafaelpaula.beamdocs.documents.domain.usecase

import javax.inject.Inject

class RepairDocumentThumbnailsUseCase @Inject constructor(
    private val repairer: DocumentThumbnailRepairer
) {
    suspend operator fun invoke(): Int = repairer.repairAll()
}
