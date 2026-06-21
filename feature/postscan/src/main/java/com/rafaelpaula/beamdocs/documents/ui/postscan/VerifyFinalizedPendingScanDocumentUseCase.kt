package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject

interface FinalizedPendingScanDocumentVerifier {
    suspend fun exists(documentId: Long): Boolean
}

class VerifyFinalizedPendingScanDocumentUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository
) : FinalizedPendingScanDocumentVerifier {
    override suspend fun exists(documentId: Long): Boolean =
        documentsRepository.getDocument(documentId) != null
}
