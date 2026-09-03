package com.rafaelpaula.beamdocs.core.file

import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The encrypted OCR text files of documents that no longer exist.
 *
 * These are the one artifact class a deletion cannot hand to recovery. A typed artifact is covered
 * by `artifact_commit_journal` and a pre-registry one by its deletion intent, but the five OCR
 * columns hold either an inline value or a locator and are journalled nowhere -- so a process death
 * between the deleting transaction and the tail that removes them leaves their files behind with
 * nothing naming them. The row they belonged to is gone, and so is the CASCADE'd OCR row.
 *
 * What is left is the file name. Every text artifact is written as `document_<id>_<kind>.bdtxt`
 * into one directory, so the owner can be read back from the name and checked against the database.
 * That makes a sweep possible without a second journal, and it closes the gap for every cause, not
 * only for a crash in the tail.
 *
 * The rules it may never break:
 * - only regular files, and only in the text-artifact directory itself
 * - only names whose document id parses exactly, by [SecureTextArtifactNaming.documentIdOf]
 * - only ids the database no longer has a row for
 * - bounded per pass, and never a path in a log or an exception
 *
 * The absence of a *ref* is not evidence of anything. A live document may hold its OCR text inline,
 * or in a file no column currently points at; if the row exists, the file is out of this sweep's
 * scope entirely.
 */
interface OrphanTextArtifactStore {
    /**
     * Text artifacts older than [writtenBefore], at most [limit] of them.
     *
     * The caller decides which of these have no document left, so this must be read *before* the
     * database is asked -- an artifact written for a row created in between is then simply absent
     * from this list rather than an orphan in the caller's eyes.
     */
    fun candidates(writtenBefore: Long, limit: Int): List<OrphanTextArtifact>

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
    internal val file: File
) {
    override fun toString(): String = "OrphanTextArtifact(documentId=$documentId)"
}

@Singleton
class FileSystemOrphanTextArtifactStore @Inject constructor(
    private val layout: LegacyDeletionStorageLayout
) : OrphanTextArtifactStore {

    override fun candidates(writtenBefore: Long, limit: Int): List<OrphanTextArtifact> {
        if (limit <= 0) return emptyList()
        val files = runCatching { layout.textArtifactDir().listFiles() }.getOrNull() ?: return emptyList()
        return files.asSequence()
            .filter { file -> runCatching { file.isFile }.getOrDefault(false) }
            .mapNotNull { file ->
                val documentId = SecureTextArtifactNaming.documentIdOf(file.name) ?: return@mapNotNull null
                // A file whose age cannot be read is left alone: an unknown age is not an old one.
                val lastModified = runCatching { file.lastModified() }.getOrDefault(0L)
                if (lastModified == 0L || lastModified >= writtenBefore) return@mapNotNull null
                OrphanTextArtifact(documentId = documentId, file = file)
            }
            .take(limit)
            .toList()
    }

    override fun delete(artifact: OrphanTextArtifact): Boolean =
        runCatching { artifact.file.delete() || !artifact.file.exists() }.getOrDefault(false)
}
