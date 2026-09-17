package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.FileNamingUtils

/**
 * The stored name of a new signed copy: the original's persisted name, spelled exactly as the user
 * has it, with a single `.pdf` extension. No signing suffix is added; the signed status is carried
 * by `signatureSourceDocumentId`. The physical file name is not a title and never feeds this.
 */
internal object SignedCopyNaming {
    fun storedName(sourceFileName: String): String =
        FileNamingUtils.removeStoredPdfExtension(sourceFileName) + PDF_EXTENSION

    private const val PDF_EXTENSION = ".pdf"
}
