package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Key-addressed thumbnails that may have been left behind by earlier builds (SEC2b).
 *
 * The thumbnail directory holds two name shapes. An adopted artifact is `<storageKey>.bdthumb`,
 * and a thumbnail's key is `dthumb-<artifactId>`; a render source from `generateThumbnail` is
 * `<sanitized base name>.bdthumb`, and an interrupted copy leaves `<key>.bdthumb.<uuid>.tmp`.
 * Only the first shape names an artifact the registry can speak about, so only it is ever a
 * candidate. The other two are counted and left alone: a render source's name can derive from a
 * document title, and neither carries an identity a sweep could check.
 *
 * Whether a candidate is an orphan is the caller's decision, made against the registry, the owner
 * columns and the commit journal. This store only lists and deletes.
 *
 * The rules it may never break:
 * - only regular files, and only in the thumbnail directory itself
 * - only names that parse exactly to `dthumb-<canonical uuid>.bdthumb`
 * - the whole directory is listed, never the first N files: a library with more live thumbnails
 *   than one batch would otherwise never reach its orphans
 * - deletion goes through [SecureDocumentStore.deleteArtifact], so the readable-cache entry is
 *   forgotten too, and is confirmed by looking again
 * - never a path or a name in a log, an exception or a `toString`
 */
interface OrphanThumbnailStore {
    /**
     * Every key-shaped thumbnail written before [writtenBefore], and counts of everything else.
     *
     * The caller must read this *before* it asks the database, so a thumbnail adopted in between
     * is a young file or a live row, never an orphan in the caller's eyes.
     */
    fun list(writtenBefore: Long): OrphanThumbnailListing

    /** Deletes [candidate]. Returns whether the file is gone afterwards. */
    fun delete(candidate: OrphanThumbnailCandidate): Boolean
}

/** One listing pass: the candidates, plus counts of the files that can never be one. */
class OrphanThumbnailListing(
    val candidates: List<OrphanThumbnailCandidate>,
    /** Key-shaped, but written at or after the cutoff, or of an age that cannot be read. */
    val young: Int,
    /** A render source or any other name that is not exactly `dthumb-<uuid>.bdthumb`. */
    val notKeyShaped: Int,
    /** A `*.tmp` left by an interrupted copy. */
    val temporary: Int
) {
    override fun toString(): String =
        "OrphanThumbnailListing(candidates=${candidates.size}, young=$young, " +
            "notKeyShaped=$notKeyShaped, temporary=$temporary)"
}

/**
 * A key-shaped thumbnail file. [storageKey] is the file name without its extension, read from the
 * disk and not derived, so the caller can compare it with the key the registry persisted. The path
 * stays internal and is redacted from [toString].
 */
class OrphanThumbnailCandidate(
    val artifactId: ArtifactId,
    val storageKey: String,
    internal val path: String
) {
    override fun toString(): String = "OrphanThumbnailCandidate(redacted)"
}

@Singleton
class FileSystemOrphanThumbnailStore internal constructor(
    private val thumbnailDir: () -> File,
    private val deleteArtifact: (String) -> Unit,
    private val exists: (String) -> Boolean
) : OrphanThumbnailStore {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        secureDocumentStore: SecureDocumentStore
    ) : this(
        thumbnailDir = { File(context.filesDir, SecureDocumentNaming.THUMBNAILS_DIRECTORY) },
        deleteArtifact = secureDocumentStore::deleteArtifact,
        exists = secureDocumentStore::exists
    )

    override fun list(writtenBefore: Long): OrphanThumbnailListing {
        val files = runCatching { thumbnailDir().listFiles() }.getOrNull().orEmpty()
        val candidates = mutableListOf<OrphanThumbnailCandidate>()
        var young = 0
        var notKeyShaped = 0
        var temporary = 0
        files.forEach { file ->
            if (!runCatching { file.isFile }.getOrDefault(false)) return@forEach
            val name = file.name
            if (name.endsWith(TEMPORARY_SUFFIX)) {
                temporary++
                return@forEach
            }
            val artifactId = artifactIdOf(name)
            if (artifactId == null) {
                notKeyShaped++
                return@forEach
            }
            // A file whose age cannot be read is left alone: an unknown age is not an old one.
            val lastModified = runCatching { file.lastModified() }.getOrDefault(0L)
            if (lastModified == 0L || lastModified >= writtenBefore) {
                young++
                return@forEach
            }
            candidates += OrphanThumbnailCandidate(
                artifactId = artifactId,
                storageKey = name.removeSuffix(KEY_SUFFIX),
                path = file.absolutePath
            )
        }
        return OrphanThumbnailListing(candidates, young = young, notKeyShaped = notKeyShaped, temporary = temporary)
    }

    override fun delete(candidate: OrphanThumbnailCandidate): Boolean =
        runCatching {
            deleteArtifact(candidate.path)
            !exists(candidate.path)
        }.getOrDefault(false)

    private companion object {
        val KEY_PREFIX = "${ArtifactKind.DOCUMENT_THUMBNAIL.token}-"
        val KEY_SUFFIX = ".${SecureDocumentNaming.THUMBNAIL_EXTENSION}"
        const val TEMPORARY_SUFFIX = ".tmp"

        /** The artifact a key-shaped name was written for, or `null` for any other name. */
        fun artifactIdOf(name: String): ArtifactId? {
            if (!name.startsWith(KEY_PREFIX) || !name.endsWith(KEY_SUFFIX)) return null
            return ArtifactId.parseOrNull(name.substring(KEY_PREFIX.length, name.length - KEY_SUFFIX.length))
        }
    }
}
