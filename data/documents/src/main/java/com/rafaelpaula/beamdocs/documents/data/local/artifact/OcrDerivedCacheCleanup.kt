package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifactStore
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Retires the derived OCR cache on version 33 (D1b): its `.bdtxt` files and its rows go, in two
 * bounded and independent steps, so that `MIGRATION_33_34` drops an empty table.
 *
 * The files are chosen by name alone ([RetiredOcrCacheArtifactStore]); a row that still names one
 * does not protect it, because nothing reads the values. The rows go in their own batch, so a pass
 * interrupted between the two leaves only work the next pass finishes.
 *
 * Another run is asked for only after progress: a file step that removed something and saw more
 * candidates than it tried, or a row step that deleted a full batch. A batch whose deletions all
 * fail asks for nothing, and the random order keeps such a file from hiding the others for good.
 */
@Singleton
class OcrDerivedCacheCleanup internal constructor(
    private val rows: OcrDerivedCacheRows,
    private val files: RetiredOcrCacheArtifactStore,
    private val dispatchers: CoroutineDispatchers,
    private val random: Random
) {

    @Inject
    constructor(
        rows: OcrDerivedCacheRows,
        files: RetiredOcrCacheArtifactStore,
        dispatchers: CoroutineDispatchers
    ) : this(rows, files, dispatchers, Random.Default)

    suspend fun runBatch(limit: Int = DEFAULT_BATCH_SIZE): OcrDerivedCacheCleanupResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Derived-cache cleanup batch size must be positive." }
            val candidates = files.candidates()
            val tried = candidates.shuffled(random).take(limit)
            var filesRemoved = 0
            tried.forEach { file ->
                currentCoroutineContext().ensureActive()
                if (files.delete(file)) filesRemoved++
            }
            val rowsDeleted = deleteRows(limit)
            OcrDerivedCacheCleanupResult(
                filesRemoved = filesRemoved,
                filesFailed = tried.size - filesRemoved,
                rowsDeleted = rowsDeleted,
                needsRetry = (filesRemoved > 0 && candidates.size > tried.size) || rowsDeleted == limit
            )
        }

    /** A failed delete is housekeeping, not a reason to come back: it reads as no progress. */
    private suspend fun deleteRows(limit: Int): Int = try {
        rows.deleteBatch(limit)
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        0
    }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 64
    }
}

/** The rows of `document_ocr_derived_caches`, as far as their retirement needs them. */
interface OcrDerivedCacheRows {
    /** Deletes at most [limit] rows and returns how many went. */
    suspend fun deleteBatch(limit: Int): Int
}

@Singleton
class RoomOcrDerivedCacheRows @Inject constructor(
    private val dao: DocumentsDao
) : OcrDerivedCacheRows {
    override suspend fun deleteBatch(limit: Int): Int = dao.deleteOcrDerivedCacheBatch(limit)
}

/** Counts only: a derived-cache file name carries a document id and a kind. */
data class OcrDerivedCacheCleanupResult(
    val filesRemoved: Int,
    val filesFailed: Int,
    val rowsDeleted: Int,
    val needsRetry: Boolean
)
