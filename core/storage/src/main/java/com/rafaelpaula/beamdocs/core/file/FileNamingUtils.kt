package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.common.Constants.FREE_FILE_NAME_PATTERN
import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import com.rafaelpaula.beamdocs.core.common.Constants.PRO_FILE_NAME_PATTERN
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin utility for file naming logic.
 * No Android dependencies to allow fast unit testing.
 */
object FileNamingUtils {
    internal const val MAX_PDF_FILE_NAME_LENGTH = 120
    internal const val DEFAULT_DOCUMENT_NAME = "Scan"

    private val unsafeFileNameChars = Regex("[\\\\/\\p{Cntrl}]+")
    private val repeatedDots = Regex("\\.{2,}")
    private val whitespace = Regex("\\s+")
    private val storedPdfExtension = Regex("\\.(?:bd)?pdf$", RegexOption.IGNORE_CASE)

    /**
     * Generates a timestamp-based filename.
     */
    fun generateFileName(isPro: Boolean = false, date: Date = Date()): String {
        val pattern = if (isPro) PRO_FILE_NAME_PATTERN else FREE_FILE_NAME_PATTERN
        val formatter = SimpleDateFormat(pattern, Locale.getDefault())
        return formatter.format(date) + PDF_EXTENSION
    }

    /**
     * Keeps user-visible PDF names as local file names only.
     */
    fun sanitizePdfFileName(fileName: String): String {
        val withoutExtension = fileName
            .trim()
            .removePdfExtension()
            .replace(unsafeFileNameChars, " ")
            .replace(repeatedDots, ".")
            .replace(whitespace, " ")
            .trim(' ', '.')

        val safeBaseName = withoutExtension
            .ifBlank { DEFAULT_DOCUMENT_NAME }
            .take(MAX_PDF_FILE_NAME_LENGTH - PDF_EXTENSION.length)
            .trim(' ', '.')
            .ifBlank { DEFAULT_DOCUMENT_NAME }

        return safeBaseName + PDF_EXTENSION
    }

    /**
     * Returns [fileName] without one trailing `.pdf` or `.bdpdf` (any case). Nothing else changes:
     * a stored name keeps its underscores, spacing and casing.
     */
    fun removeStoredPdfExtension(fileName: String): String =
        fileName.replace(storedPdfExtension, "")

    /**
     * Resolves file name collisions by appending a suffix (e.g. " (1)").
     *
     * @param fileName The desired file name.
     * @param exists A function that returns true if a file with the given name already exists.
     * @return A unique file name.
     */
    fun getUniqueName(fileName: String, exists: (String) -> Boolean): String {
        if (!exists(fileName)) return fileName

        val extension = if (fileName.contains(".")) {
            fileName.substringAfterLast(".")
        } else {
            ""
        }
        val nameWithoutExtension = if (extension.isNotEmpty()) {
            fileName.removeSuffix(".$extension")
        } else {
            fileName
        }
        val extensionWithDot = if (extension.isNotEmpty()) ".$extension" else ""

        var count = 1
        var newName: String
        do {
            newName = "$nameWithoutExtension ($count)$extensionWithDot"
            count++
        } while (exists(newName))

        return newName
    }

    private fun String.removePdfExtension(): String {
        return if (endsWith(PDF_EXTENSION, ignoreCase = true)) {
            dropLast(PDF_EXTENSION.length)
        } else {
            this
        }
    }
}
