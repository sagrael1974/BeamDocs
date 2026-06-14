package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedSecureDocumentStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfFileManager: PdfFileManager,
    private val cipher: DocumentEnvelopeCipher
) : SecureDocumentStore, SecureDocumentMigrationStore {
    private val secureDocumentsDir: File
        get() = File(context.filesDir, SECURE_DOCUMENTS_DIR).also { it.mkdirs() }

    private val readableCacheDir: File
        get() = File(context.cacheDir, READABLE_CACHE_DIR).also { it.mkdirs() }

    override fun savePdf(sourceUri: OperationalUri, fileName: String): String? =
        pdfFileManager.savePdf(sourceUri.unwrapForOperation(), fileName)

    override fun securePdf(plainPdfPath: String): String? {
        val plainFile = File(plainPdfPath)
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) return null
        if (cipher.isEncrypted(plainFile)) return plainFile.absolutePath

        val encryptedFile = createSecureDocumentFile(plainFile.nameWithoutExtension)
        return runCatching {
            cipher.encrypt(plainFile, encryptedFile)
            if (!plainFile.delete()) {
                encryptedFile.delete()
                return null
            }
            encryptedFile.absolutePath
        }.onFailure {
            encryptedFile.delete()
            Timber.e(it, "Failed to secure local document artifact")
        }.getOrNull()
    }

    override fun materializePdf(pdfPath: String): File? {
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) return null
        if (!cipher.isEncrypted(storedFile)) return storedFile

        val readableFile = File(readableCacheDir, "${storedFile.nameWithoutExtension}.pdf")
        return runCatching {
            cipher.decrypt(storedFile, readableFile)
            readableFile
        }.onFailure {
            readableFile.delete()
            Timber.e(it, "Failed to materialize secure document")
        }.getOrNull()
    }

    override fun isSecurePath(path: String): Boolean =
        cipher.isEncrypted(File(path))

    override fun createSecureMigrationCopy(plainPdfPath: String): SecureDocumentMigrationCopyResult {
        val plainFile = File(plainPdfPath)
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) {
            return SecureDocumentMigrationCopyResult.SourceMissing
        }
        if (cipher.isEncrypted(plainFile)) return SecureDocumentMigrationCopyResult.AlreadySecure

        val encryptedFile = createSecureDocumentFile(plainFile.nameWithoutExtension)
        return runCatching {
            cipher.encrypt(plainFile, encryptedFile)
            SecureDocumentMigrationCopyResult.Created(
                plainPdfPath = plainFile.absolutePath,
                securePdfPath = encryptedFile.absolutePath
            )
        }.onFailure {
            encryptedFile.delete()
            Timber.e(it, "Failed to create secure migration copy")
        }.getOrDefault(SecureDocumentMigrationCopyResult.Failed)
    }

    override fun deleteMigratedPlaintext(plainPdfPath: String): Boolean {
        val plainFile = File(plainPdfPath)
        if (!plainFile.exists()) return true
        if (cipher.isEncrypted(plainFile)) return true
        return runCatching { plainFile.delete() }
            .onFailure { Timber.e(it, "Failed to delete migrated plaintext document") }
            .getOrDefault(false)
    }

    override fun deleteSecureMigrationCopy(securePdfPath: String) {
        deleteArtifact(securePdfPath)
    }

    override fun exists(path: String): Boolean =
        File(path).exists()

    override fun validatePdf(pdfPath: String): PdfValidationResult {
        val readable = materializePdf(pdfPath)
            ?: return PdfValidationResult.Invalid(PdfValidationError.FileMissing)
        return pdfFileManager.validatePdfFile(readable.absolutePath)
    }

    override fun generateThumbnail(pdfPath: String): String? =
        materializePdf(pdfPath)?.let { pdfFileManager.generateThumbnail(it.absolutePath) }

    override fun renamePdf(currentPath: String, newName: String): String? {
        val currentFile = File(currentPath)
        if (!cipher.isEncrypted(currentFile)) return pdfFileManager.renameFile(currentPath, newName)

        val newFile = createSecureDocumentFile(newName.removeSuffix(".pdf"))
        return runCatching {
            if (currentFile.renameTo(newFile)) newFile.absolutePath else null
        }.getOrNull()
    }

    override fun createDocumentFile(fileName: String): File =
        pdfFileManager.createDocumentFile(fileName)

    override fun deleteArtifact(path: String) {
        val file = File(path)
        val wasSecure = cipher.isEncrypted(file)
        runCatching { file.takeIf { it.exists() }?.delete() }
            .onFailure { Timber.e(it, "Failed to delete secure document artifact") }
        if (wasSecure) {
            File(readableCacheDir, "${file.nameWithoutExtension}.pdf")
                .takeIf { it.exists() }
                ?.delete()
        }
    }

    private fun createSecureDocumentFile(baseName: String): File {
        val safePdfName = FileNamingUtils.sanitizePdfFileName(baseName)
        val safeBaseName = safePdfName.removeSuffix(".pdf").ifBlank { "document" }
        val uniqueName = FileNamingUtils.getUniqueName("$safeBaseName.$SECURE_DOCUMENT_EXTENSION") { name ->
            File(secureDocumentsDir, name).exists()
        }
        return File(secureDocumentsDir, uniqueName)
    }

    private companion object {
        const val SECURE_DOCUMENTS_DIR = "SecureDocuments"
        const val READABLE_CACHE_DIR = "SecureDocumentRead"
        const val SECURE_DOCUMENT_EXTENSION = "bdpdf"
    }
}
