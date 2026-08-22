package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Resolves the current entitlement and performs the non-atomic creation preflight.
 *
 * The repository's limited creation methods still enforce the same limit in their
 * transaction, because this preflight cannot protect concurrent commits.
 */
class CheckDocumentCreationCapacityUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val proAccessManager: ProAccessManager
) {
    val isProUnlockedFlow: Flow<Boolean>
        get() = proAccessManager.isProUnlockedFlow

    suspend operator fun invoke(): DocumentCreationCapacity {
        val limit = resolveLimit()
        val hasCapacity = DocumentCreationPolicy.allowsCreation(
            committedDocumentCount = documentsRepository.getDocumentCount().first(),
            limit = limit
        )
        return DocumentCreationCapacity(limit = limit, hasCapacity = hasCapacity)
    }

    suspend fun resolveLimit(): DocumentCreationLimit =
        if (proAccessManager.isProUnlockedFlow.first()) {
            DocumentCreationLimit.Unlimited
        } else {
            DocumentCreationLimit.Free()
        }
}

data class DocumentCreationCapacity(
    val limit: DocumentCreationLimit,
    val hasCapacity: Boolean
)
