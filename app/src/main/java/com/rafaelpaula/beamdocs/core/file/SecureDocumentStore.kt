package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.io.File

interface SecureDocumentStore {
    fun savePdf(sourceUri: OperationalUri, fileName: String): String?

    fun securePdf(plainPdfPath: String): String?

    fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T?

    suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T?

    fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File?

    fun isSecurePath(path: String): Boolean

    fun exists(path: String): Boolean

    fun validatePdf(pdfPath: String): PdfValidationResult

    fun generateThumbnail(pdfPath: String): String?

    fun renamePdf(currentPath: String, newName: String): String?

    fun createDocumentFile(fileName: String): File

    fun deleteArtifact(path: String)
}

enum class ReadablePdfPurpose {
    BACKUP,
    OCR,
    PREVIEW_RENDER,
    SIGNING,
    SHARE,
    EXPORT,
    VIEW,
    PRINT,
    VALIDATION,
    THUMBNAIL
}
