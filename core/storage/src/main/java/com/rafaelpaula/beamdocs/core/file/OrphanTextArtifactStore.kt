package com.rafaelpaula.beamdocs.core.file

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The encrypted OCR text files of documents that no longer exist.
 *
 * These are the one artifact class a deletion cannot hand to recovery. A typed artifact is covered
 * by `artifact_commit_journal`, but the five OCR columns hold either an inline value or a locator
 * and are journalled nowhere -- so a process death
 * between the deleting transaction and the tail that removes them leaves their files behind with
 * nothing naming them. The row they belonged to is gone, and so is the CASCADE'd OCR row.
 *
 * What is left is the file name. Every text artifact is written as `document_<id>_<kind>.bdtxt`
 * into one directory, so the owner can be read back from the name and checked against the database.
 * That makes a sweep possible without a second journal, and it closes the gap for every cause, not
 * only for a crash in the tail.
 *
 * The same name also serves a living document (SEC2j, superseding "a missing ref is never
 * evidence"): an OCR result written but never committed, or a previous result a failed delete left,
 * is a file of a living document that none of its three OCR columns names. The caller decides
 * that from the database and the live-write registry; this store only lists and deletes.
 *
 * The rules it may never break:
 * - only regular files, and only in the text-artifact directory itself
 * - only names whose document id parses exactly, by [SecureTextArtifactNaming.documentIdOf]
 * - never a path in a log or an exception
 *
 * The listing is not bounded: the caller bounds its deletion attempts, so files still in use can
 * never hide an orphan behind a batch limit.
 */
interface OrphanTextArtifactStore {
    /**
     * Every text artifact older than [writtenBefore].
     *
     * The caller decides which of these are orphans, so this must be read *before* the database is
     * asked -- an artifact written for a row created in between is then simply absent from this list
     * rather than an orphan in the caller's eyes.
     */
    fun candidates(writtenBefore: Long): List<OrphanTextArtifact>

    /** Deletes [artifact]. Returns whether the file is gone afterwards. */
    fun delete(artifact: OrphanTextArtifact): Boolean
}

/**
 * One candidate file, addressed by the document it was written for.
 *
 * The path stays internal and is redacted from [toString]: a text artifact's name carries a
 * document id and its kind, which is exactly what may not reach a log.
 */
class OrphanTextArtifact internal constructor(
    val documentId: Long,
    internal val file: File,
    private val listedLastModified: Long
) {
    /**
     * Whether this file holds a layout, text snapshot or quality summary
     * ([SecureTextArtifactNaming.isOcrResult]), the only kinds a living document's columns name.
     */
    val isOcrResult: Boolean get() = SecureTextArtifactNaming.isOcrResult(file.name)

    /**
     * Whether any of [storedValues] resolves to this very file, compared by canonical path. The
     * columns store absolute paths, so a value that is not one (inline text of an old row) names no
     * file. An absolute value whose canonical form cannot be read counts as naming it: an unknown
     * answer keeps the file.
     */
    fun isNamedByAny(storedValues: Collection<String>): Boolean {
        val own = runCatching { file.canonicalPath }.getOrNull() ?: return true
        return storedValues.any { value ->
            val stored = File(value)
            stored.isAbsolute && runCatching { stored.canonicalPath == own }.getOrDefault(true)
        }
    }

    /**
     * Whether the file on disk is still the one that was listed. A name freed by a delete may be
     * written again (FileNamingUtils.getUniqueName reuses it), and a file written after the listing
     * carries a newer modification time, so a changed or unreadable time means it is not the listed
     * file and must not be deleted on the listing's evidence.
     */
    fun isUnchangedSinceListing(): Boolean =
        runCatching { file.lastModified() }.getOrDefault(0L).let { it != 0L && it == listedLastModified }

    override fun toString(): String = "OrphanTextArtifact(documentId=$documentId)"
}

@Singleton
class FileSystemOrphanTextArtifactStore @Inject constructor(
    private val layout: TextArtifactStorageLayout
) : OrphanTextArtifactStore {

    override fun candidates(writtenBefore: Long): List<OrphanTextArtifact> =
        TextArtifactDirectory.regularFiles(layout)
            .mapNotNull { file ->
                val documentId = SecureTextArtifactNaming.documentIdOf(file.name) ?: return@mapNotNull null
                // A file whose age cannot be read is left alone: an unknown age is not an old one.
                val lastModified = runCatching { file.lastModified() }.getOrDefault(0L)
                if (lastModified == 0L || lastModified >= writtenBefore) return@mapNotNull null
                OrphanTextArtifact(documentId = documentId, file = file, listedLastModified = lastModified)
            }
            .toList()

    override fun delete(artifact: OrphanTextArtifact): Boolean =
        TextArtifactDirectory.delete(artifact.file)
}
