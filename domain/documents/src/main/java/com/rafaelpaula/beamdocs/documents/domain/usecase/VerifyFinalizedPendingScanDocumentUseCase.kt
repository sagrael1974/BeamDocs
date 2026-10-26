package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject

/**
 * Whether the document a pending scan session names still has its row.
 *
 * The one check behind both PostScan recovery and the finalize worker: a session that names a
 * document whose row is gone can never be finalized again, so neither may offer a retry or report
 * the session as finalized. It asks for the row only; a row whose PDF is unavailable still exists
 * and is not answered here.
 */
interface FinalizedPendingScanDocumentVerifier {
    suspend fun exists(documentId: Long): Boolean
}

class VerifyFinalizedPendingScanDocumentUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository
) : FinalizedPendingScanDocumentVerifier {
    override suspend fun exists(documentId: Long): Boolean =
        documentsRepository.getDocument(documentId) != null
}
