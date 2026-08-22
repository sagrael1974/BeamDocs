package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LegacySecureDocumentStore @Inject constructor(
    private val pdfFileManager: PdfFileManager
) : SecureDocumentStore {
    override fun savePdf(sourceUri: OperationalUri, fileName: String): String? =
        pdfFileManager.savePdf(sourceUri.unwrapForOperation(), fileName)

    override fun securePdf(plainPdfPath: String): String? =
        plainPdfPath.takeIf { File(it).exists() }

    override fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T? =
        File(pdfPath)
            .takeIf { it.exists() && it.isFile && it.canRead() }
            ?.let(block)

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? {
        val file = File(pdfPath).takeIf { it.exists() && it.isFile && it.canRead() } ?: return null
        return block(file)
    }

    override fun openReadablePdfScope(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): ReadablePdfScope? =
        File(pdfPath)
            .takeIf { it.exists() && it.isFile && it.canRead() }
            ?.let { ReadablePdfScope(it) }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? =
        File(pdfPath).takeIf { it.exists() && it.isFile && it.canRead() }

    override fun isSecurePath(path: String): Boolean = false

    override fun exists(path: String): Boolean =
        File(path).exists()

    override fun validatePdf(pdfPath: String): PdfValidationResult =
        pdfFileManager.validatePdfFile(pdfPath)

    override fun generateThumbnail(pdfPath: String): String? =
        pdfFileManager.generateThumbnail(pdfPath)

    override fun renamePdf(currentPath: String, newName: String): String? =
        pdfFileManager.renameFile(currentPath, newName)

    override fun createDocumentFile(fileName: String): File =
        pdfFileManager.createDocumentFile(fileName)

    override fun deleteArtifact(path: String) {
        pdfFileManager.deleteFile(path)
    }
}
