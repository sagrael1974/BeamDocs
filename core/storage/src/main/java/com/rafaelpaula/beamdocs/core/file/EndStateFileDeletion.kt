package com.rafaelpaula.beamdocs.core.file

import java.io.File

/**
 * The one end-state delete of the store (SEC2c, shared with SEC2j): delete [file] if it exists and
 * answer whether it is gone afterwards. `delete()` also says false when another cleaner won the
 * race, and a throw may come after the file went, so only the end state counts; an end state that
 * cannot be read is not gone. Callers log their own safe code on `false`.
 */
internal object EndStateFileDeletion {
    fun delete(file: File, deleteFile: (File) -> Boolean, fileExists: (File) -> Boolean): Boolean {
        runCatching { if (fileExists(file)) deleteFile(file) }
        return runCatching { !fileExists(file) }.getOrDefault(false)
    }
}