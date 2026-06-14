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

    private const val MAX_FOLDER_NAME_LENGTH = 80
    private const val MAX_FILE_BASE_LENGTH = 80
}
