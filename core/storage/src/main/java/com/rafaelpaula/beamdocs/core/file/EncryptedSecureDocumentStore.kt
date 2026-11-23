package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.TimeSource

@Singleton
class EncryptedSecureDocumentStore internal constructor(
    private val context: Context,
    private val pdfFileManager: PdfFileManager,
    private val cipher: DocumentEnvelopeCipher,
    clock: Clock,
    monotonic: TimeSource.WithComparableMarks,
    private val privacyLogger: PrivacyLogger,
    /** Test seams for [deleteArtifact] only: the real filesystem cannot fake a lost race. */
    private val deleteFile: (File) -> Boolean,
    private val fileExists: (File) -> Boolean
) : SecureDocumentStore {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        pdfFileManager: PdfFileManager,
        cipher: DocumentEnvelopeCipher,
        clock: Clock,
        monotonic: TimeSource.WithComparableMarks,
        privacyLogger: PrivacyLogger = PrivacyLogger()
    ) : this(context, pdfFileManager, cipher, clock, monotonic, privacyLogger, File::delete, File::exists)

    private val thumbnailCache = ReadableThumbnailCache(
        cacheDir = context.cacheDir,
        cipher = cipher,
        privacyLogger = privacyLogger,
        ttlMillis = READABLE_CACHE_TTL_MILLIS,
        cleanupThrottleMillis = READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS,
        now = clock::millis,
        monotonic = monotonic
    )
    private val pdfCache = ReadablePdfCache(
        cacheDir = context.cacheDir,
        cipher = cipher,
        privacyLogger = privacyLogger,
        ttlMillis = READABLE_CACHE_TTL_MILLIS,
        copyBufferBytes = READABLE_CACHE_COPY_BUFFER_BYTES,
        onCacheSwept = thumbnailCache::pruneStaleEntries,
        now = clock::millis
    )
    private val textArtifacts = SecureTextArtifactFiles(
        filesDir = context.filesDir,
        cacheDir = context.cacheDir,
        cipher = cipher,
        privacyLogger = privacyLogger
    )
    private val shareDisplayNames = EncryptedShareDisplayNameStore(context.cacheDir, cipher, clock)

    private val secureDocumentsDir: File
        get() = File(context.filesDir, SECURE_DOCUMENTS_DIR).also { it.mkdirs() }

    override fun cleanupExpiredCaches() {
        pdfCache.cleanupExpired()
        thumbnailCache.cleanupExpired()
        shareDisplayNames.sweepExpired()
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

    /**
     * Writes a v2 envelope of the legacy v1 [v1File] to [destinationV2File]. The v1 source is
     * decrypted to a short-lived readable temp file (in the lock-wiped readable cache dir); the
     * temp is always deleted.
     */
    private fun reEncryptV1ToV2(v1File: File, destinationV2File: File) {
        val tempPlain = pdfCache.newTempFileFor(v1File)
        try {
            cipher.decrypt(v1File, tempPlain)
            cipher.encrypt(tempPlain, destinationV2File)
        } finally {
            tempPlain.delete()
        }
    }

    override fun exists(path: String): Boolean =
        File(path).exists()

    override fun artifactPath(storageKey: String, kind: ArtifactKind): String? {
        if (!STORAGE_KEY_PATTERN.matches(storageKey)) return null
        val directory = when (kind) {
            ArtifactKind.DOCUMENT_PDF, ArtifactKind.STAGED_PDF -> secureDocumentsDir
            ArtifactKind.DOCUMENT_THUMBNAIL -> File(context.filesDir, SECURE_THUMBNAILS_DIR)
            ArtifactKind.DOCUMENT_TEXT_ARTIFACT -> File(context.filesDir, SecureTextArtifactNaming.DIRECTORY)
        }
        val extension = when (kind) {
            ArtifactKind.DOCUMENT_PDF, ArtifactKind.STAGED_PDF -> SECURE_DOCUMENT_EXTENSION
            ArtifactKind.DOCUMENT_THUMBNAIL -> SECURE_THUMBNAIL_EXTENSION
            ArtifactKind.DOCUMENT_TEXT_ARTIFACT -> SecureTextArtifactNaming.EXTENSION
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
    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
        textArtifacts.save(documentId, kind, text)

    override fun readTextArtifact(ref: String?): String? =
        textArtifacts.read(ref)

    override fun deleteTextArtifact(ref: String?) {
        textArtifacts.delete(ref)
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

    override fun deleteArtifact(path: String): Boolean {
        val file = File(path)
        // A missing file is not encrypted by this check, so it has no readable cache to forget.
        val wasSecure = cipher.isEncrypted(file)
        runCatching { if (fileExists(file)) deleteFile(file) }
        // The answer is the end state: delete() also says false when another cleaner won the race.
        val gone = runCatching { !fileExists(file) }.getOrDefault(false)
        if (!gone) privacyLogger.error(SafeErrorCode.of("secure_document_delete_failed"))
        if (wasSecure) {
            pdfCache.forgetDeletedArtifact(file)
            thumbnailCache.forgetDeletedArtifact(file)
        }
        return gone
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
        const val SECURE_DOCUMENT_EXTENSION = "bdpdf"
        const val SECURE_THUMBNAIL_EXTENSION = SecureDocumentNaming.THUMBNAIL_EXTENSION
        const val READABLE_CACHE_TTL_MILLIS = 10 * 60 * 1000L
        const val READABLE_THUMBNAIL_CLEANUP_THROTTLE_MILLIS = 30 * 1000L
        const val READABLE_CACHE_COPY_BUFFER_BYTES = 256 * 1024
        val STORAGE_KEY_PATTERN = Regex("[a-z0-9-]{1,96}")
    }
}
