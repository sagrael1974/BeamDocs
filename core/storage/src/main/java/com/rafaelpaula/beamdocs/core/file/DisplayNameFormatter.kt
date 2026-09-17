package com.rafaelpaula.beamdocs.core.file

object DisplayNameFormatter {
    fun fromPdfFileName(fileName: String): String {
        return FileNamingUtils.removeStoredPdfExtension(fileName)
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
