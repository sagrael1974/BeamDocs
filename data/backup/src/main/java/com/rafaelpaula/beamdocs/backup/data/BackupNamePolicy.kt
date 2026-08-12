package com.rafaelpaula.beamdocs.backup.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupNamePolicy {
    private val unsafeChars = Regex("""[\\/:*?"<>|]+""")
    private val whitespace = Regex("\\s+")

    fun sessionId(nowMillis: Long): String =
        SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(nowMillis))

    fun monthFolder(nowMillis: Long): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMillis))

    fun folderName(value: String?): String {
        val normalized = value
            ?.trim()
            ?.replace(unsafeChars, "_")
            ?.replace(whitespace, " ")
            ?.takeIf { it.isNotBlank() }
            ?: "_Unfiled"
        return normalized.take(MAX_FOLDER_NAME_LENGTH)
    }

    /**
     * Name of a Backup BeamDocs file, as the user will see it in their folder.
     *
     * A date reads back months later; the millisecond timestamp the picker used to suggest did not.
     * A second backup on the same day gets a numeric suffix rather than overwriting the first one —
     * [existingNames] are the display names already in the target folder, compared case-insensitively
     * because SAF folders on FAT/SD media are.
     */
    fun bdbakDisplayName(nowMillis: Long, existingNames: Collection<String> = emptyList()): String {
        val base = "BeamDocs-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val taken = existingNames.map { it.lowercase(Locale.US) }.toSet()
        val candidates = sequenceOf("$base$BDBAK_EXTENSION") +
            (2..MAX_SAME_DAY_BACKUPS).asSequence().map { suffix -> "$base ($suffix)$BDBAK_EXTENSION" }
        return candidates.firstOrNull { candidate -> candidate.lowercase(Locale.US) !in taken }
            ?: "$base-$nowMillis$BDBAK_EXTENSION"
    }

    fun pdfDisplayName(documentId: Long, originalFileName: String, nowMillis: Long): String {
        val base = originalFileName
            .substringBeforeLast('.', originalFileName)
            .trim()
            .replace(unsafeChars, "_")
            .replace(whitespace, " ")
            .takeIf { it.isNotBlank() }
            ?: "Document"
        val safeBase = base.take(MAX_FILE_BASE_LENGTH)
        return "${safeBase}_${nowMillis}_${documentId}"
    }

    const val BDBAK_EXTENSION = ".bdbak"

    private const val MAX_FOLDER_NAME_LENGTH = 80
    private const val MAX_FILE_BASE_LENGTH = 80
    private const val MAX_SAME_DAY_BACKUPS = 99
}
