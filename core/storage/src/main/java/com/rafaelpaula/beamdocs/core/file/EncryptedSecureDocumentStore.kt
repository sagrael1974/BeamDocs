package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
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
    private val migrationJournal = PreparedMigrationJournal(context.filesDir)
    private val thumbnailCache = ReadableThumbnailCache(
        cacheDir = context.cacheDir,
        cipher = cipher,
        privacyLogger = privacyLogger,
        ttlMillis = READABLE_CACHE_TTL_MILLIS,
        cleanupThrottleMillis = READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS
    )
    private val pdfCache = ReadablePdfCache(
        cacheDir = context.cacheDir,
        cipher = cipher,
        privacyLogger = privacyLogger,
        ttlMillis = READABLE_CACHE_TTL_MILLIS,
        copyBufferBytes = READABLE_CACHE_COPY_BUFFER_BYTES,
        onCacheSwept = thumbnailCache::pruneStaleEntries
    )

    private val secureDocumentsDir: File
        get() = File(context.filesDir, SECURE_DOCUMENTS_DIR).also { it.mkdirs() }

    override fun cleanupExpiredCaches() {
        pdfCache.cleanupExpired()
        thumbnailCache.cleanupExpired()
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
            pdfCache.seedFromPlaintext(plainFile, encryptedFile)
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
        val readablePdf = pdfCache.prepare(pdfPath, purpose, forceTempCopy = false) ?: return null
        return try {
            block(readablePdf.file)
        } finally {
            if (readablePdf.deleteOnClose) readablePdf.file.delete()
        }
    }

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? {
        val readablePdf = pdfCache.prepare(pdfPath, purpose, forceTempCopy = false) ?: return null
        return try {
            block(readablePdf.file)
        } finally {
            if (readablePdf.deleteOnClose) readablePdf.file.delete()
        }
    }

    override fun openReadablePdfScope(
        pdfPath: String,
        purpose: ReadablePdfPurpose
    ): ReadablePdfScope? {
        val readableFile = pdfCache.prepareReusable(pdfPath, purpose) ?: return null
        return ReadablePdfScope(readableFile)
    }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? {
        return pdfCache.prepareReusable(pdfPath, purpose)
    }

    override fun isSecurePath(path: String): Boolean =
        cipher.isEncrypted(File(path))

    override fun formatVersion(path: String): DocumentEnvelopeFormat = cipher.formatVersion(File(path))

    override fun createSecureMigrationCopy(plainPdfPath: String): SecureDocumentMigrationCopyResult =
        createSecureUpgradeCopy(plainPdfPath, ::createSecureDocumentFile, "secure_migration_copy_failed")

    override fun createSecureThumbnailMigrationCopy(plainThumbnailPath: String): SecureDocumentMigrationCopyResult =
        createSecureUpgradeCopy(plainThumbnailPath, ::createSecureThumbnailFile, "secure_thumbnail_migration_copy_failed")

    /**
     * Produces a fresh v2-encrypted copy of [sourcePath], whether the source is plaintext or a
     * legacy v1 envelope. A v1 source is decrypted to a short-lived readable temp file (in the
     * lock-wiped readable cache dir) and re-encrypted to v2; the temp is always deleted. Already-v2
     * sources are left in place.
     */
    private fun createSecureUpgradeCopy(
        sourcePath: String,
        destinationFactory: (String) -> File,
        errorCode: String
    ): SecureDocumentMigrationCopyResult {
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists() || !sourceFile.isFile || !sourceFile.canRead()) {
            return SecureDocumentMigrationCopyResult.SourceMissing
        }
        return when (cipher.formatVersion(sourceFile)) {
            DocumentEnvelopeFormat.V2 -> SecureDocumentMigrationCopyResult.AlreadySecure
            DocumentEnvelopeFormat.UNKNOWN -> SecureDocumentMigrationCopyResult.Failed
            DocumentEnvelopeFormat.PLAINTEXT ->
                writeV2Copy(sourceFile, destinationFactory, errorCode) { dest -> cipher.encrypt(sourceFile, dest) }
            DocumentEnvelopeFormat.V1 ->
                writeV2Copy(sourceFile, destinationFactory, errorCode) { dest -> reEncryptV1ToV2(sourceFile, dest) }
        }
    }

    private fun writeV2Copy(
        sourceFile: File,
        destinationFactory: (String) -> File,
        errorCode: String,
        write: (File) -> Unit
    ): SecureDocumentMigrationCopyResult {
        val encryptedFile = destinationFactory(sourceFile.nameWithoutExtension)
        return runCatching {
            write(encryptedFile)
            SecureDocumentMigrationCopyResult.Created(
                plainPdfPath = sourceFile.absolutePath,
                securePdfPath = encryptedFile.absolutePath
            )
        }.onFailure {
            encryptedFile.delete()
            privacyLogger.error(SafeErrorCode.of(errorCode))
        }.getOrDefault(SecureDocumentMigrationCopyResult.Failed)
    }

    private fun reEncryptV1ToV2(v1File: File, destinationV2File: File) {
        val tempPlain = pdfCache.newTempFileFor(v1File)
        try {
            cipher.decrypt(v1File, tempPlain)
            cipher.encrypt(tempPlain, destinationV2File)
        } finally {
            tempPlain.delete()
        }
    }

    override fun deleteMigratedPlaintext(plainPdfPath: String): Boolean {
        val plainFile = File(plainPdfPath)
        if (!plainFile.exists()) return true
        // The migrated-away original is either plaintext or a legacy v1 envelope; both are safe to
        // remove once their v2 replacement committed. Never delete a v2 file here — it may be the
        // live secured copy.
        if (cipher.formatVersion(plainFile) == DocumentEnvelopeFormat.V2) return true
        return runCatching { plainFile.delete() }
            .onFailure { privacyLogger.error(SafeErrorCode.of("migrated_plaintext_delete_failed")) }
            .getOrDefault(false)
    }

    override fun deleteSecureMigrationCopy(securePdfPath: String) {
        deleteArtifact(securePdfPath)
    }

    override fun loadPreparedMigrations(): List<PreparedDocumentStorageMigration> =
        migrationJournal.load()

    override fun savePreparedMigration(migration: PreparedDocumentStorageMigration) {
        migrationJournal.save(migration)
    }

    override fun markMigrationCommitted(documentId: Long) {
        migrationJournal.markCommitted(documentId)
    }

    override fun clearPreparedMigration(documentId: Long) {
        migrationJournal.clear(documentId)
    }

    override fun exists(path: String): Boolean =
        File(path).exists()

    override fun artifactPath(storageKey: String, kind: ArtifactKind): String? {
        if (!STORAGE_KEY_PATTERN.matches(storageKey)) return null
        val directory = when (kind) {
            ArtifactKind.DOCUMENT_PDF, ArtifactKind.STAGED_PDF -> secureDocumentsDir
            ArtifactKind.DOCUMENT_THUMBNAIL -> File(context.filesDir, SECURE_THUMBNAILS_DIR)
            ArtifactKind.DOCUMENT_TEXT_ARTIFACT -> File(context.filesDir, SECURE_TEXT_ARTIFACTS_DIR)
        }
        val extension = when (kind) {
            ArtifactKind.DOCUMENT_PDF, ArtifactKind.STAGED_PDF -> SECURE_DOCUMENT_EXTENSION
            ArtifactKind.DOCUMENT_THUMBNAIL -> SECURE_THUMBNAIL_EXTENSION
            ArtifactKind.DOCUMENT_TEXT_ARTIFACT -> SECURE_TEXT_ARTIFACT_EXTENSION
        }
        return File(directory, "$storageKey.$extension").absolutePath
    }

    override fun copyArtifactToStorageKey(
        sourcePath: String,
        storageKey: String,
        kind: ArtifactKind
    ): SecureArtifactCopyResult {
        val source = File(sourcePath)
        if (!source.exists() || !source.isFile || !source.canRead()) {
            return SecureArtifactCopyResult.SourceMissing
        }
        val destination = artifactPath(storageKey, kind)?.let(::File)
            ?: return SecureArtifactCopyResult.Failed
        if (destination.exists()) return SecureArtifactCopyResult.AlreadyPresent

        destination.parentFile?.mkdirs()
        val temporary = File(destination.parentFile, "${destination.name}.${UUID.randomUUID()}.tmp")
        return runCatching {
            val copied = when (cipher.formatVersion(source)) {
                DocumentEnvelopeFormat.V2 -> {
                    source.copyTo(temporary, overwrite = false)
                    true
                }
                DocumentEnvelopeFormat.PLAINTEXT -> {
                    cipher.encrypt(source, temporary)
                    true
                }
                DocumentEnvelopeFormat.V1 -> {
                    reEncryptV1ToV2(source, temporary)
                    true
                }
                DocumentEnvelopeFormat.UNKNOWN -> false
            }
            if (!copied) {
                SecureArtifactCopyResult.Failed
            } else if (destination.exists()) {
                SecureArtifactCopyResult.AlreadyPresent
            } else if (temporary.renameTo(destination)) {
                SecureArtifactCopyResult.Created
            } else {
                SecureArtifactCopyResult.Failed
            }
        }.onFailure {
            privacyLogger.error(SafeErrorCode.of("artifact_materialization_copy_failed"))
        }.also {
            temporary.delete()
        }.getOrDefault(SecureArtifactCopyResult.Failed)
    }

    override fun plaintextSizeOf(path: String): Long? =
        cipher.plaintextLengthOf(File(path))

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

    override fun readableThumbnailPath(thumbnailPath: String): String =
        thumbnailCache.readablePath(thumbnailPath)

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
            if (currentFile.renameTo(newFile)) {
                pdfCache.onArtifactRenamed(currentFile, newFile)
                newFile.absolutePath
            } else {
                null
            }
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
            pdfCache.forgetDeletedArtifact(file)
            thumbnailCache.forgetDeletedArtifact(file)
        }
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

    private fun createSecureDocumentFile(baseName: String): File {
        val safePdfName = FileNamingUtils.sanitizePdfFileName(baseName)
        val safeBaseName = safePdfName.removeSuffix(".pdf").ifBlank { "document" }
        val uniqueName = FileNamingUtils.getUniqueName("$safeBaseName.$SECURE_DOCUMENT_EXTENSION") { name ->
            File(secureDocumentsDir, name).exists()
        }
        return File(secureDocumentsDir, uniqueName)
    }

    private companion object {
        val SECURE_DOCUMENTS_DIR = SecureDocumentNaming.DOCUMENTS_DIRECTORY
        val SECURE_THUMBNAILS_DIR = SecureDocumentNaming.THUMBNAILS_DIRECTORY
        val SECURE_TEXT_ARTIFACTS_DIR = SecureTextArtifactNaming.DIRECTORY
        const val SECURE_DOCUMENT_EXTENSION = "bdpdf"
        const val SECURE_THUMBNAIL_EXTENSION = "bdthumb"
        val SECURE_TEXT_ARTIFACT_EXTENSION = SecureTextArtifactNaming.EXTENSION
        const val READABLE_CACHE_TTL_MILLIS = 10 * 60 * 1000L
        const val READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS = 30 * 1000L
        const val READABLE_CACHE_COPY_BUFFER_BYTES = 256 * 1024
        val STORAGE_KEY_PATTERN = Regex("[a-z0-9-]{1,96}")
    }
}
