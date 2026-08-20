package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Durable cleanup policy for the retired derived-cache smart-summary artifact. */
@Singleton
class SmartSummaryCleanup @Inject constructor(
    private val records: SmartSummaryCleanupStore,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers
) {
    suspend fun runBatch(limit: Int = DEFAULT_BATCH_SIZE): SmartSummaryCleanupResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Smart-summary cleanup batch size must be positive." }
            var deleted = 0
            var failed = 0
            records.pending(limit).forEach { record ->
                try {
                    documentStore.deleteTextArtifact(record.locator)
                    if (records.removeIfUnchanged(record)) deleted++
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    failed++
                }
            }
            SmartSummaryCleanupResult(deleted = deleted, failed = failed)
        }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 24
    }
}

/** Data-layer-only access to the temporary journal; the locator never leaves this boundary. */
interface SmartSummaryCleanupStore {
    suspend fun pending(limit: Int): List<PendingSmartSummaryCleanup>
    suspend fun removeIfUnchanged(record: PendingSmartSummaryCleanup): Boolean
}

@Singleton
class RoomSmartSummaryCleanupStore @Inject constructor(
    private val escrowDao: ArtifactEscrowDao
) : SmartSummaryCleanupStore {
    override suspend fun pending(limit: Int): List<PendingSmartSummaryCleanup> =
        escrowDao.pendingSmartSummaryCleanup(limit).map { entity ->
            PendingSmartSummaryCleanup(entity.documentId, entity.locator)
        }

    override suspend fun removeIfUnchanged(record: PendingSmartSummaryCleanup): Boolean =
        escrowDao.deleteSmartSummaryCleanupIfUnchanged(record.documentId, record.locator) == 1
}

class PendingSmartSummaryCleanup(
    val documentId: Long,
    val locator: String
) {
    override fun toString(): String = "PendingSmartSummaryCleanup(redacted)"
}

data class SmartSummaryCleanupResult(
    val deleted: Int,
    val failed: Int
) {
    val needsRetry: Boolean get() = failed > 0
}
