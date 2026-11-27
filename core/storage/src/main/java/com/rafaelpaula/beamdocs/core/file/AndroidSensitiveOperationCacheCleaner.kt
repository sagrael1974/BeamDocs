package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleanupResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The cache-side half of the plaintext boundary: [clearReadableCaches] wipes every readable cache
 * when the app backgrounds into App Lock, and [sweep] removes, once per process, the plaintext temps
 * a killed earlier process left behind. For the sweep it only coordinates: each
 * [ProcessLeftoverOwner] names its own temps and each [LiveRunLeftoverOwner] sweeps its dead runs;
 * one owner's ordinary failure is counted without stopping the others. The first-page preview
 * cache's legacy plaintext files (`fpv-*`, SEC2p) are purged by name, whatever the boundary. Each
 * The derived editing base ([EditingBaseStore], page tools R3a) is wiped with the readable caches.
 * [ExternalScannerCache]
 * (the ML Kit directory, contributed by `:core:scanner`) is wiped too, unless a scanner is active.
 * Restore staging (a
 * [LiveRunLeftoverOwner]) is deliberately not in [clearReadableCaches]: a restore keeps running
 * while the app is in the background (SEC2e2, App Lock decision A).
 */
@Singleton
class AndroidSensitiveOperationCacheCleaner internal constructor(
    private val context: Context,
    private val firstPagePreviewCache: PdfFirstPagePreviewCache,
    private val editingBaseStore: EditingBaseStore,
    private val leftoverOwners: Set<ProcessLeftoverOwner>,
    private val liveRunOwners: Set<LiveRunLeftoverOwner>,
    private val externalScannerCaches: Set<ExternalScannerCache>,
    private val dispatchers: CoroutineDispatchers,
    deleteFile: (File) -> Boolean
) : SensitiveOperationCacheCleaner, ProcessLeftoverSweep {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        firstPagePreviewCache: PdfFirstPagePreviewCache,
        editingBaseStore: EditingBaseStore,
        leftoverOwners: Set<@JvmSuppressWildcards ProcessLeftoverOwner>,
        liveRunOwners: Set<@JvmSuppressWildcards LiveRunLeftoverOwner>,
        externalScannerCaches: Set<@JvmSuppressWildcards ExternalScannerCache>,
        dispatchers: CoroutineDispatchers
    ) : this(context, firstPagePreviewCache, editingBaseStore, leftoverOwners, liveRunOwners, externalScannerCaches, dispatchers, File::delete)

    private val directorySweep = ProcessLeftoverDirectorySweep(deleteFile)

    override suspend fun sweep(processStartMillis: Long?): ProcessLeftoverSweepResult =
        withContext(dispatchers.io) {
            val timed: List<() -> ProcessLeftoverSweepResult> = if (processStartMillis == null) {
                emptyList()
            } else {
                leftoverOwners.map { owner ->
                    { directorySweep.sweep(owner, context.cacheDir, context.filesDir, processStartMillis) }
                }
            }
            val live: List<() -> ProcessLeftoverSweepResult> =
                liveRunOwners.map { owner -> { owner.sweepDeadRuns(context.cacheDir) } }
            val legacy: List<() -> ProcessLeftoverSweepResult> = listOf { firstPagePreviewCache.purgeLegacyFiles() }
            (timed + live + legacy).fold(ProcessLeftoverSweepResult.NONE) { total, sweepOwner ->
                ensureActive()
                total + try {
                    sweepOwner()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ProcessLeftoverSweepResult(removed = 0, kept = 0, failed = 1)
                }
            }
        }

    override fun clearReadableCaches(includeExternalScannerCache: Boolean): SensitiveOperationCacheCleanupResult {
        var deleted = 0
        var failed = 0

        firstPagePreviewCache.clearMemoryNow()

        sensitiveCacheDirs(includeExternalScannerCache).forEach { dir ->
            val result = dir.deleteContentsSafely()
            deleted += result.deletedFiles
            failed += result.failedDeletes
        }

        // The derived editing base: its own wipe also stops a build in flight from publishing.
        editingBaseStore.wipe().also { result ->
            deleted += result.deletedFiles
            failed += result.failedDeletes
        }

        context.cacheDir.listFiles()
            ?.filter(File::isFile)
            ?.filter { file -> file.isSensitiveTextArtifactTemp() }
            ?.forEach { file ->
                if (file.delete()) {
                    deleted += 1
                } else {
                    failed += 1
                }
            }

        return SensitiveOperationCacheCleanupResult(
            deletedFiles = deleted,
            failedDeletes = failed
        )
    }

    private fun sensitiveCacheDirs(includeExternalScannerCache: Boolean): List<File> =
        buildList {
            add(File(context.cacheDir, READABLE_DOCUMENT_CACHE_DIR))
            add(File(context.cacheDir, READABLE_THUMBNAIL_CACHE_DIR))
            add(File(context.cacheDir, FIRST_PAGE_PREVIEW_CACHE_DIR))
            if (includeExternalScannerCache) {
                externalScannerCaches.forEach { cache -> add(cache.directoryIn(context.cacheDir)) }
            }
        }

    private fun File.deleteContentsSafely(): SensitiveOperationCacheCleanupResult {
        if (!exists() || !isDirectory) return SensitiveOperationCacheCleanupResult(0, 0)
        val root = canonicalFile
        var deleted = 0
        var failed = 0

        walkBottomUp()
            .filter { file -> file != this }
            .forEach { file ->
                if (!file.isInside(root)) {
                    failed += 1
                    return@forEach
                }
                val wasFile = file.isFile
                if (file.delete()) {
                    if (wasFile) deleted += 1
                } else {
                    failed += 1
                }
            }

        return SensitiveOperationCacheCleanupResult(deleted, failed)
    }

    private fun File.isInside(root: File): Boolean {
        val rootPath = root.path
        val filePath = canonicalFile.path
        return filePath == rootPath || filePath.startsWith(rootPath + File.separator)
    }

    private fun File.isSensitiveTextArtifactTemp(): Boolean =
        name.endsWith(".bdtxt.plain", ignoreCase = true) ||
            (name.contains(".bdtxt-", ignoreCase = true) && name.endsWith(".txt", ignoreCase = true))

    private companion object {
        const val READABLE_DOCUMENT_CACHE_DIR = "SecureDocumentRead"
        const val READABLE_THUMBNAIL_CACHE_DIR = "SecureThumbnailRead"
        const val FIRST_PAGE_PREVIEW_CACHE_DIR = "FirstPagePreviewCache"
    }
}
