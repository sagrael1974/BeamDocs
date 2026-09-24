package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION

/**
 * The file name a recipient sees for a shared or exported PDF, built from the title the list shows.
 *
 * Trailing `.pdf`/`.bdpdf` extensions are removed however often they repeat, the result goes
 * through [FileNamingUtils.sanitizePdfFileName] exactly once, and the name ends in exactly one
 * `.pdf`, `Scan.pdf` when nothing usable is left. The sanitizer's 120-unit cap is kept, but a cut
 * never leaves half of a surrogate pair. Nothing marks a signed copy and equal titles are not
 * numbered: the name is the title, not a unique key.
 */
object PdfExportFileNamePolicy {
    private val trailingStoredExtensions = Regex("(?:\\s*\\.(?:bd)?pdf)+$", RegexOption.IGNORE_CASE)

    fun fileName(displayName: String): String {
        val title = displayName.trim().replace(trailingStoredExtensions, "")
        val sanitizedBaseName = FileNamingUtils.sanitizePdfFileName(title).dropLast(PDF_EXTENSION.length)
        // The sanitizer blanks unsafe characters after its own extension check, so `a.pdf/` only
        // reaches `a.pdf` here; removing again only shortens and cannot bring back what it removed.
        val baseName = sanitizedBaseName
            .withoutDanglingHighSurrogate()
            .replace(trailingStoredExtensions, "")
            .trimEnd(' ', '.')
            .ifBlank { FileNamingUtils.DEFAULT_DOCUMENT_NAME }
        return baseName + PDF_EXTENSION
    }

    private fun String.withoutDanglingHighSurrogate(): String =
        if (lastOrNull()?.isHighSurrogate() == true) dropLast(1) else this
}
