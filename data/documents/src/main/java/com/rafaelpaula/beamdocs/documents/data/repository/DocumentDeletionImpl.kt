package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The [DocumentDeletion] role. It moved out of [DocumentsRepositoryImpl] so that class stays within
 * its constructor dependency limit; the bodies are unchanged. Only `DeleteDocumentUseCase` calls
 * it, and `ModuleDependencyDirectionTest` keeps this the only class that reaches [DocumentDeleter]
 * from the repository package.
 */
@Singleton
class DocumentDeletionImpl @Inject constructor(
    private val documentDeleter: DocumentDeleter,
    private val dispatchers: CoroutineDispatchers
) : DocumentDeletion {

    /**
     * Both deletion entries now go through `DocumentDeletionCoordinator`, which removes the row and
     * the record of the outstanding file work in one transaction and sweeps the files afterwards.
     * The previous order — files, then row — could not survive a process death between the two, and
     * left nothing behind that said a file was missing.
     */
    override suspend fun deleteDocument(id: Long) = withContext(dispatchers.io) {
        documentDeleter.delete(id)
    }

    /**
     * A multi-select is one call, not a loop over [deleteDocument]: the coordinator commits the
     * whole selection in a single transaction, so a failure leaves every selected document in place
     * instead of half of them gone.
     */
    override suspend fun deleteDocuments(ids: Collection<Long>) = withContext(dispatchers.io) {
        documentDeleter.delete(ids)
    }

    /**
     * The eligibility is re-checked inside the deletion transaction, not here: a Save can land
     * between `getExpiredPendingDraftIds` and this call, and a check outside the transaction would
     * still lose to one that lands after it.
     */
    override suspend fun deleteExpiredPendingDraft(id: Long, cutoffMillis: Long): Boolean =
        withContext(dispatchers.io) {
            documentDeleter.deleteExpiredDraft(id, cutoffMillis)
        }
}
