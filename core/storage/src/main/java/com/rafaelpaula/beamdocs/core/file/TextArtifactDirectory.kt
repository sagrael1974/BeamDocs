package com.rafaelpaula.beamdocs.core.file

import java.io.File

/**
 * Listing and deleting inside the text-artifact directory, shared by the sweeps that read owners
 * out of file names. Which of these files a sweep may touch is that sweep's own rule: the orphan
 * sweep and the D1b derived-cache retirement qualify files differently, and neither borrows the
 * other's.
 */
internal object TextArtifactDirectory {

    /** Regular files directly in the directory; nothing at all when it cannot be listed. */
    fun regularFiles(layout: LegacyDeletionStorageLayout): Sequence<File> {
        val files = runCatching { layout.textArtifactDir().listFiles() }.getOrNull() ?: return emptySequence()
        return files.asSequence().filter { file -> runCatching { file.isFile }.getOrDefault(false) }
    }

    /** Deletes [file]. Returns whether it is gone afterwards. */
    fun delete(file: File): Boolean =
        runCatching { file.delete() || !file.exists() }.getOrDefault(false)
}
