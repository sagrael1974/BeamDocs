package com.rafaelpaula.beamdocs.core.file

object DisplayNameFormatter {
    fun fromPdfFileName(fileName: String): String {
        return fileName
            .removeSuffix(".pdf")
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
