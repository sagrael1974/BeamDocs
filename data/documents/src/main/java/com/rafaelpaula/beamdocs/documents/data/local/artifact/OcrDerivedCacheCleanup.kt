package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.RetiredOcrCacheArtifactStore
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Retires the files of the derived OCR cache (D1b) in bounded batches. Its table went with
 * `MIGRATION_33_34`; the `.bdtxt` files it named can still be on disk, and nothing writes new ones.
 *
 * The files are chosen by name alone ([RetiredOcrCacheArtifactStore]): nothing reads their values.
 *
 * Another run is asked for only after progress: a batch that removed something and saw more
 * candidates than it tried. A batch whose deletions all fail asks for nothing, and the random order
 * keeps such a file from hiding the others for good.
 */
@Singleton
class OcrDerivedCacheCleanup internal constructor(
    private val files: RetiredOcrCacheArtifactStore,
    private val dispatchers: CoroutineDispatchers,
    private val random: Random
) {

    @Inject
    constructor(
        files: RetiredOcrCacheArtifactStore,
        dispatchers: CoroutineDispatchers
    ) : this(files, dispatchers, Random.Default)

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
            OcrDerivedCacheCleanupResult(
                filesRemoved = filesRemoved,
                filesFailed = tried.size - filesRemoved,
                needsRetry = filesRemoved > 0 && candidates.size > tried.size
            )
        }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 64
    }
}

/** Counts only: a derived-cache file name carries a document id and a kind. */
data class OcrDerivedCacheCleanupResult(
    val filesRemoved: Int,
    val filesFailed: Int,
    val needsRetry: Boolean
)
