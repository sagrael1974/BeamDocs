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

    /**
     * Generates a timestamp-based filename.
     */
    fun generateFileName(isPro: Boolean = false, date: Date = Date()): String {
        val pattern = if (isPro) PRO_FILE_NAME_PATTERN else FREE_FILE_NAME_PATTERN
        val formatter = SimpleDateFormat(pattern, Locale.getDefault())
        return formatter.format(date) + PDF_EXTENSION
    }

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
}
