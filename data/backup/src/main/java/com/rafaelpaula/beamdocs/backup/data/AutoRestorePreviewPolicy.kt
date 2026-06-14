package com.rafaelpaula.beamdocs.backup.data

import android.net.Uri

internal object AutoRestorePreviewPolicy {
    fun buildPreviewEntries(
        sourceLabel: String,
        expectedAutoMonth: String?,
        entries: List<BackupManifestDocument>,
        resolvePdfUri: (String) -> Uri?
    ): AutoRestorePreviewEntries {
        val seenPaths = mutableSetOf<String>()
        val validEntries = mutableListOf<AutoRestoreValidEntry>()
        var missingCount = 0
        var invalidCount = 0
        var conflictCount = 0

        entries.forEach { entry ->
            val safePath = entry.relativePath.normalizedRelativePath()
            when {
                expectedAutoMonth != null && sourceLabel != expectedAutoMonth -> invalidCount += 1
                entry.mimeType != BACKUP_MIME_TYPE_PDF -> invalidCount += 1
                safePath == null -> invalidCount += 1
                !seenPaths.add(safePath) -> conflictCount += 1
                else -> {
                    val pdfUri = resolvePdfUri(safePath)
                    if (pdfUri == null) {
                        missingCount += 1
                    } else {
                        validEntries += AutoRestoreValidEntry(entry, pdfUri)
                    }
                }
            }
        }

        return AutoRestorePreviewEntries(
            validEntries = validEntries,
            missingCount = missingCount,
            invalidCount = invalidCount,
            conflictCount = conflictCount
        )
    }

    fun normalizeRelativePath(relativePath: String): String? =
        relativePath.normalizedRelativePath()

    private fun String.normalizedRelativePath(): String? {
        val normalized = replace('\\', '/').trim()
        if (normalized.isBlank() || normalized.startsWith("/") || normalized.contains("//")) return null
        val segments = normalized.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) return null
        if (!segments.last().endsWith(".pdf", ignoreCase = true)) return null
        return segments.joinToString("/")
    }
}

internal data class AutoRestorePreviewEntries(
    val validEntries: List<AutoRestoreValidEntry>,
    val missingCount: Int,
    val invalidCount: Int,
    val conflictCount: Int
)
