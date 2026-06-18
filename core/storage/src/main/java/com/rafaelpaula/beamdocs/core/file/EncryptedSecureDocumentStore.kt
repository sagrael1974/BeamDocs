package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedSecureDocumentStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfFileManager: PdfFileManager,
    private val cipher: DocumentEnvelopeCipher,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) : SecureDocumentStore, SecureDocumentMigrationStore {
    private val thumbnailCacheLock = Any()
    private val readableThumbnailCacheBySecurePath = mutableMapOf<String, File>()

    private val secureDocumentsDir: File
        get() = File(context.filesDir, SECURE_DOCUMENTS_DIR).also { it.mkdirs() }

    private val readableCacheDir: File
        get() = File(context.cacheDir, READABLE_CACHE_DIR).also { it.mkdirs() }

    private val readableThumbnailCacheDir: File
        get() = File(context.cacheDir, READABLE_THUMBNAIL_CACHE_DIR).also { it.mkdirs() }

    init {
        cleanupReadableCache(expiredOnly = true)
        cleanupReadableThumbnailCache(expiredOnly = true)
    }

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
            privacyLogger.error(SafeErrorCode.of("secure_document_encrypt_failed"))
        }.getOrNull()
    }

    override fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T? {
        val readableFile = prepareReadablePdf(pdfPath, forceTempCopy = false) ?: return null
        val shouldDelete = readableFile.parentFile?.canonicalFile == readableCacheDir.canonicalFile
        return try {
            block(readableFile)
        } finally {
            if (shouldDelete) readableFile.delete()
        }
    }

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? {
        val readableFile = prepareReadablePdf(pdfPath, forceTempCopy = false) ?: return null
        val shouldDelete = readableFile.parentFile?.canonicalFile == readableCacheDir.canonicalFile
        return try {
            block(readableFile)
        } finally {
            if (shouldDelete) readableFile.delete()
        }
    }

    override fun openReadablePdfScope(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): ReadablePdfScope? {
        val readableFile = prepareReadablePdf(pdfPath, forceTempCopy = false) ?: return null
        val shouldDelete = readableFile.parentFile?.canonicalFile == readableCacheDir.canonicalFile
        return ReadablePdfScope(readableFile) {
            if (shouldDelete) readableFile.delete()
        }
    }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? {
        cleanupReadableCache(expiredOnly = true)
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) return null
        val readableFile = createReadableTempFile(storedFile)
        return runCatching {
            if (cipher.isEncrypted(storedFile)) {
                cipher.decrypt(storedFile, readableFile)
            } else {
                storedFile.copyTo(readableFile, overwrite = true)
            }
            readableFile
        }.onFailure {
            readableFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_document_share_copy_failed"))
        }.getOrNull()
    }

    private fun prepareReadablePdf(pdfPath: String, forceTempCopy: Boolean): File? {
        cleanupReadableCache(expiredOnly = false)
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) return null
        if (!forceTempCopy && !cipher.isEncrypted(storedFile)) return storedFile

        val readableFile = createReadableTempFile(storedFile)
        return runCatching {
            if (cipher.isEncrypted(storedFile)) {
                cipher.decrypt(storedFile, readableFile)
            } else {
                storedFile.copyTo(readableFile, overwrite = true)
            }
            readableFile
        }.onFailure {
            readableFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_document_materialize_failed"))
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
            privacyLogger.error(SafeErrorCode.of("secure_migration_copy_failed"))
        }.getOrDefault(SecureDocumentMigrationCopyResult.Failed)
    }

    override fun createSecureThumbnailMigrationCopy(plainThumbnailPath: String): SecureDocumentMigrationCopyResult {
        val plainFile = File(plainThumbnailPath)
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) {
            return SecureDocumentMigrationCopyResult.SourceMissing
        }
        if (cipher.isEncrypted(plainFile)) return SecureDocumentMigrationCopyResult.AlreadySecure

        val encryptedFile = createSecureThumbnailFile(plainFile.nameWithoutExtension)
        return runCatching {
            cipher.encrypt(plainFile, encryptedFile)
            SecureDocumentMigrationCopyResult.Created(
                plainPdfPath = plainFile.absolutePath,
                securePdfPath = encryptedFile.absolutePath
            )
        }.onFailure {
            encryptedFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_thumbnail_migration_copy_failed"))
        }.getOrDefault(SecureDocumentMigrationCopyResult.Failed)
    }

    override fun deleteMigratedPlaintext(plainPdfPath: String): Boolean {
        val plainFile = File(plainPdfPath)
        if (!plainFile.exists()) return true
        if (cipher.isEncrypted(plainFile)) return true
        return runCatching { plainFile.delete() }
            .onFailure { privacyLogger.error(SafeErrorCode.of("migrated_plaintext_delete_failed")) }
            .getOrDefault(false)
    }

    override fun deleteSecureMigrationCopy(securePdfPath: String) {
        deleteArtifact(securePdfPath)
    }

    override fun loadPreparedMigrations(): List<PreparedDocumentStorageMigration> =
        migrationJournalFile
            .takeIf { it.exists() && it.isFile }
            ?.readLines()
            ?.mapNotNull(::decodePreparedMigration)
            .orEmpty()

    override fun savePreparedMigration(migration: PreparedDocumentStorageMigration) {
        val current = loadPreparedMigrations()
            .filterNot { it.documentId == migration.documentId }
            .plus(migration)
        writePreparedMigrations(current)
    }

    override fun markMigrationCommitted(documentId: Long) {
        val current = loadPreparedMigrations().map { migration ->
            if (migration.documentId == documentId) migration.copy(committed = true) else migration
        }
        writePreparedMigrations(current)
    }

    override fun clearPreparedMigration(documentId: Long) {
        writePreparedMigrations(loadPreparedMigrations().filterNot { it.documentId == documentId })
    }

    override fun exists(path: String): Boolean =
        File(path).exists()

    override fun validatePdf(pdfPath: String): PdfValidationResult {
        return withReadablePdf(pdfPath, ReadablePdfPurpose.VALIDATION) { readable ->
            pdfFileManager.validatePdfFile(readable.absolutePath)
        } ?: PdfValidationResult.Invalid(PdfValidationError.FileMissing)
    }

    override fun generateThumbnail(pdfPath: String): String? =
        withReadablePdf(pdfPath, ReadablePdfPurpose.THUMBNAIL) { readable ->
            val plainThumbnail = pdfFileManager.generateThumbnail(readable.absolutePath)
                ?: return@withReadablePdf null
            secureGeneratedThumbnail(plainThumbnail)
        }

    override fun readableThumbnailPath(thumbnailPath: String): String {
        val thumbnailFile = File(thumbnailPath)
        if (!cipher.isEncrypted(thumbnailFile)) return thumbnailPath
        cleanupReadableThumbnailCache(expiredOnly = true)
        reusableReadableThumbnail(thumbnailFile)?.let { readableFile ->
            return readableFile.absolutePath
        }
        val readableFile = createReadableThumbnailCacheFile(thumbnailFile)
        return runCatching {
            cipher.decrypt(thumbnailFile, readableFile)
            readableFile.setLastModified(System.currentTimeMillis())
            synchronized(thumbnailCacheLock) {
                readableThumbnailCacheBySecurePath[thumbnailFile.absolutePath] = readableFile
            }
            readableFile.absolutePath
        }.onFailure {
            readableFile.delete()
            synchronized(thumbnailCacheLock) {
                readableThumbnailCacheBySecurePath.remove(thumbnailFile.absolutePath)
            }
            privacyLogger.error(SafeErrorCode.of("secure_thumbnail_materialize_failed"))
        }.getOrDefault(thumbnailPath)
    }

    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? {
        if (text.isBlank()) return null
        val secureFile = createSecureTextArtifactFile(documentId, kind)
        val plainTemp = File(context.cacheDir, "${secureFile.name}.plain")
        return runCatching {
            plainTemp.writeText(text, Charsets.UTF_8)
            cipher.encrypt(plainTemp, secureFile)
            secureFile.absolutePath
        }.onFailure {
            secureFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_text_artifact_write_failed"))
        }.also {
            plainTemp.delete()
        }.getOrNull()
    }

    override fun readTextArtifact(ref: String?): String? {
        if (ref.isNullOrBlank()) return null
        val artifactFile = File(ref)
        if (!cipher.isEncrypted(artifactFile)) return ref
        val plainTemp = File(context.cacheDir, "${artifactFile.name}-${UUID.randomUUID()}.txt")
        return runCatching {
            cipher.decrypt(artifactFile, plainTemp)
            plainTemp.readText(Charsets.UTF_8)
        }.onFailure {
            privacyLogger.error(SafeErrorCode.of("secure_text_artifact_read_failed"))
        }.also {
            plainTemp.delete()
        }.getOrNull()
    }

    override fun deleteTextArtifact(ref: String?) {
        if (ref.isNullOrBlank()) return
        val artifactFile = File(ref)
        if (cipher.isEncrypted(artifactFile)) {
            runCatching { artifactFile.delete() }
                .onFailure { privacyLogger.error(SafeErrorCode.of("secure_text_artifact_delete_failed")) }
        }
    }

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
            .onFailure { privacyLogger.error(SafeErrorCode.of("secure_document_delete_failed")) }
        if (wasSecure) {
            cleanupReadableCache(expiredOnly = false)
            cleanupReadableThumbnailCache(expiredOnly = false)
        }
    }

    private fun createReadableTempFile(source: File): File {
        val safeBase = FileNamingUtils.sanitizePdfFileName(source.nameWithoutExtension)
            .removeSuffix(".pdf")
            .ifBlank { "document" }
        return File(readableCacheDir, "$safeBase-${UUID.randomUUID()}.pdf")
    }

    private fun createReadableThumbnailCacheFile(source: File): File {
        val safeBase = FileNamingUtils.sanitizePdfFileName(source.nameWithoutExtension)
            .removeSuffix(".pdf")
            .ifBlank { "thumbnail" }
        return File(readableThumbnailCacheDir, "$safeBase-${source.absolutePath.stableCacheKey()}.jpg")
    }

    private fun reusableReadableThumbnail(source: File): File? {
        val cutoff = System.currentTimeMillis() - READABLE_CACHE_TTL_MILLIS
        val cached = synchronized(thumbnailCacheLock) {
            readableThumbnailCacheBySecurePath[source.absolutePath]
                ?.takeIf { file -> file.exists() && file.isFile && file.canRead() && file.lastModified() >= cutoff }
                ?: createReadableThumbnailCacheFile(source)
                    .takeIf { file -> file.exists() && file.isFile && file.canRead() && file.lastModified() >= cutoff }
                    ?.also { file -> readableThumbnailCacheBySecurePath[source.absolutePath] = file }
        } ?: return null
        cached.setLastModified(System.currentTimeMillis())
        return cached
    }

    private fun secureGeneratedThumbnail(plainThumbnailPath: String): String? {
        val plainFile = File(plainThumbnailPath)
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) return null
        val encryptedFile = createSecureThumbnailFile(plainFile.nameWithoutExtension)
        return runCatching {
            cipher.encrypt(plainFile, encryptedFile)
            if (!plainFile.delete()) {
                encryptedFile.delete()
                return null
            }
            encryptedFile.absolutePath
        }.onFailure {
            encryptedFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_thumbnail_encrypt_failed"))
        }.getOrNull()
    }

    private fun createSecureThumbnailFile(baseName: String): File {
        val dir = File(context.filesDir, SECURE_THUMBNAILS_DIR).also { it.mkdirs() }
        val safeBaseName = FileNamingUtils.sanitizePdfFileName(baseName)
            .removeSuffix(".pdf")
            .ifBlank { "thumbnail" }
        val uniqueName = FileNamingUtils.getUniqueName("$safeBaseName.$SECURE_THUMBNAIL_EXTENSION") { name ->
            File(dir, name).exists()
        }
        return File(dir, uniqueName)
    }

    private fun createSecureTextArtifactFile(documentId: Long, kind: SecureTextArtifactKind): File {
        val dir = File(context.filesDir, SECURE_TEXT_ARTIFACTS_DIR).also { it.mkdirs() }
        val safeKind = kind.name.lowercase()
        val uniqueName = FileNamingUtils.getUniqueName(
            "document_${documentId}_$safeKind.$SECURE_TEXT_ARTIFACT_EXTENSION"
        ) { name ->
            File(dir, name).exists()
        }
        return File(dir, uniqueName)
    }

    private fun cleanupReadableCache(expiredOnly: Boolean) {
        val cutoff = System.currentTimeMillis() - READABLE_CACHE_TTL_MILLIS
        readableCacheDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("pdf", ignoreCase = true) &&
                    (!expiredOnly || file.lastModified() < cutoff)
            }
            ?.forEach { file -> runCatching { file.delete() } }
        synchronized(thumbnailCacheLock) {
            readableThumbnailCacheBySecurePath.entries.removeAll { (_, file) -> !file.exists() }
        }
    }

    private fun cleanupReadableThumbnailCache(expiredOnly: Boolean) {
        val cutoff = System.currentTimeMillis() - READABLE_CACHE_TTL_MILLIS
        readableThumbnailCacheDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("jpg", ignoreCase = true) &&
                    (!expiredOnly || file.lastModified() < cutoff)
            }
            ?.forEach { file -> runCatching { file.delete() } }
    }

    private fun createSecureDocumentFile(baseName: String): File {
        val safePdfName = FileNamingUtils.sanitizePdfFileName(baseName)
        val safeBaseName = safePdfName.removeSuffix(".pdf").ifBlank { "document" }
        val uniqueName = FileNamingUtils.getUniqueName("$safeBaseName.$SECURE_DOCUMENT_EXTENSION") { name ->
            File(secureDocumentsDir, name).exists()
        }
        return File(secureDocumentsDir, uniqueName)
    }

    private val migrationJournalFile: File
        get() = File(context.filesDir, MIGRATION_JOURNAL_DIR)
            .also { it.mkdirs() }
            .resolve(MIGRATION_JOURNAL_FILE)

    private fun writePreparedMigrations(migrations: List<PreparedDocumentStorageMigration>) {
        val file = migrationJournalFile
        if (migrations.isEmpty()) {
            file.delete()
            return
        }
        file.writeText(
            migrations.joinToString(separator = "\n") { migration -> encodePreparedMigration(migration) },
            Charsets.UTF_8
        )
    }

    private fun encodePreparedMigration(migration: PreparedDocumentStorageMigration): String =
        listOf(
            migration.documentId.toString(),
            migration.committed.toString(),
            migration.plainPdfPath,
            migration.securePdfPath,
            migration.plainThumbnailPath.orEmpty(),
            migration.secureThumbnailPath.orEmpty()
        ).joinToString(separator = "\t", transform = ::escapeJournalField)

    private fun decodePreparedMigration(line: String): PreparedDocumentStorageMigration? {
        val fields = splitJournalLine(line)
        if (fields.size != 6) return null
        return PreparedDocumentStorageMigration(
            documentId = fields[0].toLongOrNull() ?: return null,
            committed = fields[1].toBooleanStrictOrNull() ?: return null,
            plainPdfPath = fields[2],
            securePdfPath = fields[3],
            plainThumbnailPath = fields[4].takeIf { it.isNotBlank() },
            secureThumbnailPath = fields[5].takeIf { it.isNotBlank() }
        )
    }

    private fun escapeJournalField(value: String): String =
        buildString {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '\t' -> append("\\t")
                    '\n' -> append("\\n")
                    else -> append(char)
                }
            }
        }

    private fun splitJournalLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        line.forEach { char ->
            if (escaping) {
                current.append(
                    when (char) {
                        't' -> '\t'
                        'n' -> '\n'
                        '\\' -> '\\'
                        else -> char
                    }
                )
                escaping = false
            } else {
                when (char) {
                    '\\' -> escaping = true
                    '\t' -> {
                        fields += current.toString()
                        current.clear()
                    }
                    else -> current.append(char)
                }
            }
        }
        fields += current.toString()
        return fields
    }

    private companion object {
        const val SECURE_DOCUMENTS_DIR = "SecureDocuments"
        const val SECURE_THUMBNAILS_DIR = "SecureThumbnails"
        const val SECURE_TEXT_ARTIFACTS_DIR = "SecureTextArtifacts"
        const val READABLE_CACHE_DIR = "SecureDocumentRead"
        const val READABLE_THUMBNAIL_CACHE_DIR = "SecureThumbnailRead"
        const val SECURE_DOCUMENT_EXTENSION = "bdpdf"
        const val SECURE_THUMBNAIL_EXTENSION = "bdthumb"
        const val SECURE_TEXT_ARTIFACT_EXTENSION = "bdtxt"
        const val READABLE_CACHE_TTL_MILLIS = 10 * 60 * 1000L
        const val MIGRATION_JOURNAL_DIR = "StorageMigrationJournal"
        const val MIGRATION_JOURNAL_FILE = "prepared.tsv"
    }
}

private fun String.stableCacheKey(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.take(12).joinToString(separator = "") { byte -> "%02x".format(byte) }
}
