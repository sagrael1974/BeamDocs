package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.os.Trace
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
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
    private val readableThumbnailLocksBySecurePath = mutableMapOf<String, Any>()
    private var lastReadableThumbnailCacheCleanupAtMillis = 0L
    private val readablePdfCacheLock = Any()
    private val readablePdfCacheBySecurePath = mutableMapOf<String, ReadablePdfCacheEntry>()
    private val readablePdfInflightBySecurePath = mutableMapOf<String, ReadablePdfInflight>()

    private val secureDocumentsDir: File
        get() = File(context.filesDir, SECURE_DOCUMENTS_DIR).also { it.mkdirs() }

    private val readableCacheDir: File
        get() = File(context.cacheDir, READABLE_CACHE_DIR).also { it.mkdirs() }

    private val readableThumbnailCacheDir: File
        get() = File(context.cacheDir, READABLE_THUMBNAIL_CACHE_DIR).also { it.mkdirs() }

    override fun cleanupExpiredCaches() {
        cleanupReadableCache(expiredOnly = true)
        cleanupReadableThumbnailCache(expiredOnly = true)
        synchronized(thumbnailCacheLock) {
            lastReadableThumbnailCacheCleanupAtMillis = System.currentTimeMillis()
        }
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
            seedReadablePdfCacheFromPlaintext(plainFile, encryptedFile)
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
        val readablePdf = prepareReadablePdf(pdfPath, purpose, forceTempCopy = false) ?: return null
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
        val readablePdf = prepareReadablePdf(pdfPath, purpose, forceTempCopy = false) ?: return null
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
        val readableFile = prepareReusableReadablePdf(pdfPath, purpose) ?: return null
        return ReadablePdfScope(readableFile)
    }

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? {
        return prepareReusableReadablePdf(pdfPath, purpose)
    }

    private fun prepareReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        forceTempCopy: Boolean
    ): PreparedReadablePdf? {
        val startedAt = System.currentTimeMillis()
        cleanupReadableCache(expiredOnly = true)
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) {
            logPdfMaterializeTiming(
                startedAt = startedAt,
                purpose = purpose,
                status = "source_unavailable",
                encrypted = false,
                fileSizeBytes = null
            )
            return null
        }
        val encrypted = cipher.isEncrypted(storedFile)
        if (!forceTempCopy) {
            if (!encrypted) {
                logPdfMaterializeTiming(
                    startedAt = startedAt,
                    purpose = purpose,
                    status = "cache_hit",
                    encrypted = false,
                    fileSizeBytes = storedFile.length()
                )
                return PreparedReadablePdf(storedFile, deleteOnClose = false)
            }
            return prepareReusableReadablePdf(pdfPath, purpose)
                ?.let { readableFile -> PreparedReadablePdf(readableFile, deleteOnClose = false) }
        }

        val readableFile = createReadableTempFile(storedFile)
        return runCatching {
            if (encrypted) {
                cipher.decrypt(storedFile, readableFile)
            } else {
                storedFile.copyTo(readableFile, overwrite = true)
            }
            logPdfMaterializeTiming(
                startedAt,
                purpose,
                status = if (encrypted) "decrypted" else "cache_hit",
                encrypted = encrypted,
                fileSizeBytes = storedFile.length()
            )
            PreparedReadablePdf(readableFile, deleteOnClose = true)
        }.onFailure {
            readableFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_document_materialize_failed"))
            logPdfMaterializeTiming(startedAt, purpose, status = "failed", encrypted = encrypted, fileSizeBytes = storedFile.length())
        }.getOrNull()
    }

    private fun prepareReusableReadablePdf(pdfPath: String, purpose: ReadablePdfPurpose): File? {
        val startedAt = System.currentTimeMillis()
        cleanupReadableCache(expiredOnly = true)
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) {
            logPdfMaterializeTiming(startedAt, purpose, status = "source_unavailable", encrypted = false, fileSizeBytes = null)
            return null
        }
        val encrypted = cipher.isEncrypted(storedFile)
        if (!encrypted) {
            logPdfMaterializeTiming(startedAt, purpose, status = "cache_hit", encrypted = false, fileSizeBytes = storedFile.length())
            return storedFile
        }
        val fingerprint = storedFile.readablePdfFingerprint(secure = true)
        val cacheFile = createReusableReadablePdfCacheFile(storedFile)
        val inFlight = synchronized(readablePdfCacheLock) {
            traceStorageSection("PdfCache.Read.IO") {
                reusableReadablePdfLocked(storedFile, fingerprint, cacheFile)
            }?.let { readableFile ->
                logPdfMaterializeTiming(startedAt, purpose, status = "cache_hit", encrypted = true, fileSizeBytes = storedFile.length())
                return readableFile
            }

            readablePdfInflightBySecurePath[storedFile.absolutePath]
                ?.takeIf { entry -> entry.fingerprint == fingerprint }
                ?: ReadablePdfInflight(fingerprint).also { entry ->
                    readablePdfInflightBySecurePath[storedFile.absolutePath] = entry
                }
        }
        if (inFlight.ownerThread() != Thread.currentThread()) {
            if (!inFlight.await()) {
                logPdfMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
                return null
            }
            synchronized(readablePdfCacheLock) {
                traceStorageSection("PdfCache.Read.IO") {
                    reusableReadablePdfLocked(storedFile, fingerprint, cacheFile)
                }?.let { readableFile ->
                    logPdfMaterializeTiming(
                        startedAt,
                        purpose,
                        status = "waited_for_inflight",
                        encrypted = true,
                        fileSizeBytes = storedFile.length()
                    )
                    return readableFile
                }
            }
            logPdfMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
            return null
        }

        logPdfMaterializeTiming(startedAt, purpose, status = "cache_miss", encrypted = true, fileSizeBytes = storedFile.length())
        val result = runCatching {
            traceStorageSection("PdfCache.Write.IO") {
                cacheFile.parentFile?.mkdirs()
                val tempFile = File(cacheFile.parentFile, "${cacheFile.nameWithoutExtension}-${UUID.randomUUID()}.tmp")
                try {
                    cipher.decrypt(storedFile, tempFile)
                    tempFile.renameTo(cacheFile).also { renamed ->
                        if (!renamed) tempFile.copyTo(cacheFile, overwrite = true)
                    }
                } finally {
                    tempFile.delete()
                }
            }
            cacheFile.setLastModified(System.currentTimeMillis())
            synchronized(readablePdfCacheLock) {
                readablePdfCacheBySecurePath[storedFile.absolutePath] = ReadablePdfCacheEntry(
                    file = cacheFile,
                    fingerprint = fingerprint
                )
            }
            logPdfMaterializeTiming(startedAt, purpose, status = "decrypted", encrypted = true, fileSizeBytes = storedFile.length())
            cacheFile
        }.onFailure {
            cacheFile.delete()
            synchronized(readablePdfCacheLock) {
                readablePdfCacheBySecurePath.remove(storedFile.absolutePath)
            }
            privacyLogger.error(SafeErrorCode.of("secure_document_materialize_failed"))
            logPdfMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
        }.getOrNull()

        synchronized(readablePdfCacheLock) {
            if (readablePdfInflightBySecurePath[storedFile.absolutePath] === inFlight) {
                readablePdfInflightBySecurePath.remove(storedFile.absolutePath)
            }
            inFlight.complete()
        }
        return result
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
        val tempPlain = createReadableTempFile(v1File)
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
        if (kind == ArtifactKind.STAGED_PDF) return SecureArtifactCopyResult.Failed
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

    override fun readableThumbnailPath(thumbnailPath: String): String {
        val startedAt = System.currentTimeMillis()
        val thumbnailFile = File(thumbnailPath)
        if (!cipher.isEncrypted(thumbnailFile)) {
            logThumbnailReadTiming(startedAt, status = "plain_reuse", cacheHit = true)
            return thumbnailPath
        }
        cleanupReadableThumbnailCacheIfDue()
        reusableReadableThumbnail(thumbnailFile)?.let { readableFile ->
            logThumbnailReadTiming(startedAt, status = "cache", cacheHit = true)
            return readableFile.absolutePath
        }
        return materializeReadableThumbnailSingleFlight(thumbnailFile, startedAt)
            ?: thumbnailPath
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
            if (currentFile.renameTo(newFile)) {
                migrateReadablePdfCacheAfterRename(currentFile, newFile)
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
            cleanupReadableCacheForDeletedArtifact(file)
            cleanupReadableThumbnailCacheForDeletedArtifact(file)
        }
    }

    private fun createReadableTempFile(source: File): File {
        val safeBase = FileNamingUtils.sanitizePdfFileName(source.nameWithoutExtension)
            .removeSuffix(".pdf")
            .ifBlank { "document" }
        return File(readableCacheDir, "$safeBase-${UUID.randomUUID()}.pdf")
    }

    private fun createReusableReadablePdfCacheFile(source: File): File =
        File(readableCacheDir, "pdf-${source.absolutePath.stableCacheKey()}.pdf")

    private fun reusableReadablePdfLocked(
        source: File,
        fingerprint: ReadablePdfFingerprint,
        cacheFile: File
    ): File? {
        val cutoff = System.currentTimeMillis() - READABLE_CACHE_TTL_MILLIS
        val cached = readablePdfCacheBySecurePath[source.absolutePath]
            ?.takeIf { entry ->
                entry.fingerprint == fingerprint &&
                    entry.file == cacheFile &&
                    entry.file.exists() &&
                    entry.file.isFile &&
                    entry.file.canRead() &&
                    entry.file.lastModified() >= cutoff
            }
            ?: return null
        cached.file.setLastModified(System.currentTimeMillis())
        return cached.file
    }

    private fun seedReadablePdfCacheFromPlaintext(plainFile: File, secureFile: File) {
        val startedAt = System.currentTimeMillis()
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) return
        if (!secureFile.exists() || !secureFile.isFile || !secureFile.canRead()) return

        val fingerprint = secureFile.readablePdfFingerprint(secure = true)
        val cacheFile = createReusableReadablePdfCacheFile(secureFile)
        synchronized(readablePdfCacheLock) {
            runCatching {
                cacheFile.parentFile?.mkdirs()
                val tempFile = File(cacheFile.parentFile, "${cacheFile.nameWithoutExtension}-${UUID.randomUUID()}.tmp")
                try {
                    plainFile.copyTo(tempFile, overwrite = true, bufferSize = READABLE_CACHE_COPY_BUFFER_BYTES)
                    tempFile.renameTo(cacheFile).also { renamed ->
                        if (!renamed) tempFile.copyTo(cacheFile, overwrite = true, bufferSize = READABLE_CACHE_COPY_BUFFER_BYTES)
                    }
                } finally {
                    tempFile.delete()
                }
                cacheFile.setLastModified(System.currentTimeMillis())
                readablePdfCacheBySecurePath[secureFile.absolutePath] = ReadablePdfCacheEntry(
                    file = cacheFile,
                    fingerprint = fingerprint
                )
                logPdfMaterializeTiming(
                    startedAt,
                    ReadablePdfPurpose.POST_SCAN_PREVIEW,
                    status = "seeded",
                    encrypted = true,
                    fileSizeBytes = secureFile.length()
                )
            }.onFailure {
                cacheFile.delete()
                readablePdfCacheBySecurePath.remove(secureFile.absolutePath)
                privacyLogger.debug(SafeErrorCode.of("secure_pdf_cache_seed_failed"))
                logPdfMaterializeTiming(
                    startedAt,
                    ReadablePdfPurpose.POST_SCAN_PREVIEW,
                    status = "failed",
                    encrypted = true,
                    fileSizeBytes = secureFile.length()
                )
            }
        }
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

    private fun materializeReadableThumbnailSingleFlight(source: File, startedAt: Long): String? {
        val lock = synchronized(thumbnailCacheLock) {
            readableThumbnailLocksBySecurePath.getOrPut(source.absolutePath) { Any() }
        }
        synchronized(lock) {
            reusableReadableThumbnail(source)?.let { readableFile ->
                logThumbnailReadTiming(startedAt, status = "cache_after_wait", cacheHit = true)
                return readableFile.absolutePath
            }
            val readableFile = createReadableThumbnailCacheFile(source)
            return runCatching {
                cipher.decrypt(source, readableFile)
                readableFile.setLastModified(System.currentTimeMillis())
                synchronized(thumbnailCacheLock) {
                    readableThumbnailCacheBySecurePath[source.absolutePath] = readableFile
                }
                logThumbnailReadTiming(startedAt, status = "decrypted", cacheHit = false)
                readableFile.absolutePath
            }.onFailure {
                readableFile.delete()
                synchronized(thumbnailCacheLock) {
                    readableThumbnailCacheBySecurePath.remove(source.absolutePath)
                }
                privacyLogger.error(SafeErrorCode.of("secure_thumbnail_materialize_failed"))
                logThumbnailReadTiming(startedAt, status = "failed", cacheHit = false)
            }.also {
                synchronized(thumbnailCacheLock) {
                    if (readableThumbnailLocksBySecurePath[source.absolutePath] === lock) {
                        readableThumbnailLocksBySecurePath.remove(source.absolutePath)
                    }
                }
            }.getOrNull()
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

    private fun cleanupReadableCache(expiredOnly: Boolean) {
        val cutoff = System.currentTimeMillis() - READABLE_CACHE_TTL_MILLIS
        readableCacheDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("pdf", ignoreCase = true) &&
                    (!expiredOnly || file.lastModified() < cutoff)
            }
            ?.forEach { file -> runCatching { file.delete() } }
        synchronized(readablePdfCacheLock) {
            readablePdfCacheBySecurePath.entries.removeAll { (_, entry) ->
                !entry.file.exists() ||
                    !entry.file.isFile ||
                    (expiredOnly && entry.file.lastModified() < cutoff)
            }
            readablePdfInflightBySecurePath.entries.removeAll { (path, entry) ->
                path !in readablePdfCacheBySecurePath && entry.isComplete
            }
        }
        synchronized(thumbnailCacheLock) {
            readableThumbnailCacheBySecurePath.entries.removeAll { (_, file) -> !file.exists() }
            readableThumbnailLocksBySecurePath.entries.removeAll { (path, _) ->
                path !in readableThumbnailCacheBySecurePath && !File(path).exists()
            }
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

    private fun cleanupReadableThumbnailCacheIfDue(nowMillis: Long = System.currentTimeMillis()) {
        val shouldCleanup = synchronized(thumbnailCacheLock) {
            if (nowMillis - lastReadableThumbnailCacheCleanupAtMillis >= READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS) {
                lastReadableThumbnailCacheCleanupAtMillis = nowMillis
                true
            } else {
                false
            }
        }
        if (shouldCleanup) {
            cleanupReadableThumbnailCache(expiredOnly = true)
        }
    }

    private fun cleanupReadableCacheForDeletedArtifact(source: File) {
        val cacheFile = createReusableReadablePdfCacheFile(source)
        runCatching { cacheFile.takeIf { it.exists() }?.delete() }
        synchronized(readablePdfCacheLock) {
            readablePdfCacheBySecurePath.remove(source.absolutePath)
            readablePdfInflightBySecurePath.remove(source.absolutePath)
        }
    }

    private fun cleanupReadableThumbnailCacheForDeletedArtifact(source: File) {
        synchronized(thumbnailCacheLock) {
            readableThumbnailCacheBySecurePath.remove(source.absolutePath)
                ?.let { file -> runCatching { file.takeIf { it.exists() }?.delete() } }
            runCatching {
                createReadableThumbnailCacheFile(source)
                    .takeIf { file -> file.exists() }
                    ?.delete()
            }
            readableThumbnailLocksBySecurePath.remove(source.absolutePath)
        }
    }

    private fun migrateReadablePdfCacheAfterRename(oldSource: File, newSource: File) {
        val newFingerprint = newSource.readablePdfFingerprint(secure = true)
        val newCacheFile = createReusableReadablePdfCacheFile(newSource)
        synchronized(readablePdfCacheLock) {
            val oldEntry = readablePdfCacheBySecurePath.remove(oldSource.absolutePath)
            readablePdfInflightBySecurePath.remove(oldSource.absolutePath)
            if (oldEntry == null || !oldEntry.file.exists() || !oldEntry.file.isFile) return

            runCatching {
                newCacheFile.parentFile?.mkdirs()
                if (oldEntry.file != newCacheFile) {
                    oldEntry.file.renameTo(newCacheFile).also { renamed ->
                        if (!renamed) {
                            oldEntry.file.copyTo(newCacheFile, overwrite = true, bufferSize = READABLE_CACHE_COPY_BUFFER_BYTES)
                            oldEntry.file.delete()
                        }
                    }
                }
                newCacheFile.setLastModified(System.currentTimeMillis())
                readablePdfCacheBySecurePath[newSource.absolutePath] = ReadablePdfCacheEntry(
                    file = newCacheFile,
                    fingerprint = newFingerprint
                )
            }.onFailure {
                newCacheFile.delete()
                readablePdfCacheBySecurePath.remove(newSource.absolutePath)
                privacyLogger.debug(SafeErrorCode.of("secure_pdf_cache_rename_migrate_failed"))
            }
        }
    }

    private fun logPdfMaterializeTiming(
        startedAt: Long,
        purpose: ReadablePdfPurpose,
        status: String,
        encrypted: Boolean,
        fileSizeBytes: Long?,
        pageCount: Int? = null
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("secure_pdf_materialize_timing"),
            readablePdfMaterializeTimingMetadata(
                durationMs = System.currentTimeMillis() - startedAt,
                purpose = purpose,
                status = status,
                encrypted = encrypted,
                fileSizeBytes = fileSizeBytes,
                pageCount = pageCount
            )
        )
    }

    private fun logThumbnailReadTiming(
        startedAt: Long,
        status: String,
        cacheHit: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("secure_thumbnail_read_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "status" to PrivacySafeString.safe(status),
                "cacheHit" to PrivacySafeString.flag(cacheHit),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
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
        val SECURE_TEXT_ARTIFACTS_DIR = SecureTextArtifactNaming.DIRECTORY
        const val READABLE_CACHE_DIR = "SecureDocumentRead"
        const val READABLE_THUMBNAIL_CACHE_DIR = "SecureThumbnailRead"
        const val SECURE_DOCUMENT_EXTENSION = "bdpdf"
        const val SECURE_THUMBNAIL_EXTENSION = "bdthumb"
        val SECURE_TEXT_ARTIFACT_EXTENSION = SecureTextArtifactNaming.EXTENSION
        const val READABLE_CACHE_TTL_MILLIS = 10 * 60 * 1000L
        const val READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS = 30 * 1000L
        const val READABLE_CACHE_COPY_BUFFER_BYTES = 256 * 1024
        const val MIGRATION_JOURNAL_DIR = "StorageMigrationJournal"
        const val MIGRATION_JOURNAL_FILE = "prepared.tsv"
        val STORAGE_KEY_PATTERN = Regex("[a-z0-9-]{1,96}")
    }
}

private data class ReadablePdfCacheEntry(
    val file: File,
    val fingerprint: ReadablePdfFingerprint
)

private class ReadablePdfInflight(
    val fingerprint: ReadablePdfFingerprint,
    private val owner: Thread = Thread.currentThread()
) {
    private val completed = CountDownLatch(1)

    val isComplete: Boolean
        get() = completed.count == 0L

    fun ownerThread(): Thread = owner

    fun await(): Boolean {
        return runCatching {
            completed.await()
            true
        }.getOrElse { throwable ->
            if (throwable is InterruptedException) {
                Thread.currentThread().interrupt()
            }
            false
        }
    }

    fun complete() {
        completed.countDown()
    }
}

private data class PreparedReadablePdf(
    val file: File,
    val deleteOnClose: Boolean
)

private data class ReadablePdfFingerprint(
    val length: Long,
    val secure: Boolean
)

private fun File.readablePdfFingerprint(secure: Boolean): ReadablePdfFingerprint =
    ReadablePdfFingerprint(
        length = length(),
        secure = secure
    )

internal fun readablePdfMaterializeTimingMetadata(
    durationMs: Long,
    purpose: ReadablePdfPurpose,
    status: String,
    encrypted: Boolean,
    fileSizeBytes: Long?,
    pageCount: Int? = null
): PrivacyMetadata =
    PrivacyMetadata.of(
        "durationMs" to PrivacySafeString.count(durationMs),
        "purpose" to PrivacySafeString.safe(purpose.cachePurposeName()),
        "status" to PrivacySafeString.safe(status),
        "encrypted" to PrivacySafeString.flag(encrypted),
        "fileSizeBucket" to PrivacySafeString.safe(fileSizeBytes.toRoundedFileSizeBucket()),
        "pageCount" to PrivacySafeString.count(pageCount ?: 0),
        "dispatcher" to PrivacySafeString.safe("io")
    )

private fun ReadablePdfPurpose.cachePurposeName(): String =
    when (this) {
        ReadablePdfPurpose.PREVIEW_RENDER -> ReadablePdfPurpose.VIEWER_SESSION.name.lowercase()
        else -> name.lowercase()
    }

private fun Long?.toRoundedFileSizeBucket(): String =
    when {
        this == null -> "unknown"
        this <= 0L -> "0b"
        this < 64L * 1024L -> "lt_64kb"
        this < 1024L * 1024L -> "64kb_1mb"
        this < 10L * 1024L * 1024L -> "1mb_10mb"
        this < 50L * 1024L * 1024L -> "10mb_50mb"
        else -> "50mb_plus"
    }

private inline fun <T> traceStorageSection(name: String, block: () -> T): T {
    val tracing = try {
        Trace.beginSection(name)
        true
    } catch (_: Throwable) {
        false
    }
    return try {
        block()
    } finally {
        if (tracing) {
            try {
                Trace.endSection()
            } catch (_: Throwable) {
                // Local JVM tests do not provide Android tracing.
            }
        }
    }
}

private fun String.stableCacheKey(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.take(12).joinToString(separator = "") { byte -> "%02x".format(byte) }
}
