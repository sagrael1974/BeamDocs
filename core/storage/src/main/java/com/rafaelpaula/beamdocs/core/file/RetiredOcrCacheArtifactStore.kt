package com.rafaelpaula.beamdocs.core.file

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The encrypted files of the retired derived OCR cache (D1b).
 *
 * Nothing writes these kinds any more and nothing ever read their values back, so every one of
 * them is garbage, a living document's included. That is the one difference from the orphan sweep,
 * and it is why this is a store of its own rather than a mode of that one:
 * - only regular files, and only in the text-artifact directory itself
 * - only names [SecureTextArtifactNaming.isOcrDerivedCache] accepts, so the canonical OCR kinds of
 *   a living document are never candidates
 * - no grace window, because no write of these kinds can be in flight
 * - never a path in a log or an exception
 */
interface RetiredOcrCacheArtifactStore {
    /**
     * Every derived-cache file on disk. The rule is applied before any limit, so a caller that
     * takes a batch from this list cannot have it filled by files it may not touch.
     */
    fun candidates(): List<RetiredOcrCacheArtifact>

    /** Deletes [artifact]. Returns whether the file is gone afterwards. */
    fun delete(artifact: RetiredOcrCacheArtifact): Boolean
}

/**
 * One derived-cache file, addressed by the document it was written for. Its name carries that id
 * and a kind, so [toString] shows neither.
 */
class RetiredOcrCacheArtifact internal constructor(
    val documentId: Long,
    internal val file: File
) {
    override fun toString(): String = "RetiredOcrCacheArtifact(redacted)"
}

@Singleton
class FileSystemRetiredOcrCacheArtifactStore @Inject constructor(
    private val layout: LegacyDeletionStorageLayout
) : RetiredOcrCacheArtifactStore {

    override fun candidates(): List<RetiredOcrCacheArtifact> =
        TextArtifactDirectory.regularFiles(layout)
            .filter { file -> SecureTextArtifactNaming.isOcrDerivedCache(file.name) }
            .mapNotNull { file ->
                SecureTextArtifactNaming.documentIdOf(file.name)?.let { RetiredOcrCacheArtifact(it, file) }
            }
            .toList()

    override fun delete(artifact: RetiredOcrCacheArtifact): Boolean =
        TextArtifactDirectory.delete(artifact.file)
}
