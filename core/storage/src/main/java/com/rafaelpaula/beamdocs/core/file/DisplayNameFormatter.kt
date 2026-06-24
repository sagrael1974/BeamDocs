package com.rafaelpaula.beamdocs.core.file

object DisplayNameFormatter {
    fun fromPdfFileName(fileName: String): String {
        return fileName
            .replace(PdfLikeExtensionRegex, "")
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val PdfLikeExtensionRegex = Regex("\\.(?:bd)?pdf$", RegexOption.IGNORE_CASE)
}
