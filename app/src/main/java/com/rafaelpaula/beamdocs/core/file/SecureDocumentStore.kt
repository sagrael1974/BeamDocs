package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.io.File

interface SecureDocumentStore {
    fun savePdf(sourceUri: OperationalUri, fileName: String): String?

    fun securePdf(plainPdfPath: String): String?

    fun materializePdf(pdfPath: String): File?

    fun isSecurePath(path: String): Boolean

    fun exists(path: String): Boolean

    fun validatePdf(pdfPath: String): PdfValidationResult

    fun generateThumbnail(pdfPath: String): String?

    fun renamePdf(currentPath: String, newName: String): String?

    fun createDocumentFile(fileName: String): File

    fun deleteArtifact(path: String)
}
