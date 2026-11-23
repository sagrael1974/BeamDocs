package com.rafaelpaula.beamdocs.core.file

import android.os.Trace
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The plaintext copies of encrypted documents that a renderer, a share sheet or a signer is allowed
 * to open, and the bookkeeping that keeps them correct.
 *
 * Three rules carry the weight here.
 *
 * A copy is only reusable while it still matches its source. The fingerprint pairs the secure
 * file's length and modification time, so a document edited in place invalidates its own cache
 * entry instead of serving stale pages.
 *
 * Only one thread decrypts a given source. The others wait on the in-flight latch and then re-check
 * the cache, because two viewers opening the same document at once would otherwise write the same
 * cache file concurrently. A decryption always goes to a temporary file that is renamed into place,
 * so a killed process can never leave a half-written copy that looks complete.
 *
 * And a copy is bounded: every read sweeps the directory, and a deleted or renamed source takes its
 * cached copy with it. [onCacheSwept] lets the store prune the thumbnail cache on the same
 * schedule, which is what the single shared sweep used to do implicitly.
 *
 * [now] is a seam for the TTL.
 */
internal class ReadablePdfCache(
    private val cacheDir: File,
    private val cipher: DocumentEnvelopeCipher,
    private val privacyLogger: PrivacyLogger,
    private val ttlMillis: Long,
    private val copyBufferBytes: Int,
    private val onCacheSwept: () -> Unit = {},
    private val now: () -> Long
) {
    private val lock = Any()
    private val cacheBySecurePath = mutableMapOf<String, ReadablePdfCacheEntry>()
    private val inflightBySecurePath = mutableMapOf<String, ReadablePdfInflight>()

    private val readableDir: File
        get() = File(cacheDir, DIRECTORY).also { it.mkdirs() }

    /**
     * A readable file for [pdfPath]. With [forceTempCopy] the caller gets a private copy it must
     * delete; otherwise it shares the reusable cache entry.
     */
    fun prepare(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        forceTempCopy: Boolean
    ): PreparedReadablePdf? {
        val startedAt = TimeSource.Monotonic.markNow()
        cleanupExpired()
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) {
            logMaterializeTiming(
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
                logMaterializeTiming(
                    startedAt = startedAt,
                    purpose = purpose,
                    status = "cache_hit",
                    encrypted = false,
                    fileSizeBytes = storedFile.length()
                )
                return PreparedReadablePdf(storedFile, deleteOnClose = false)
            }
            return prepareReusable(pdfPath, purpose)
                ?.let { readableFile -> PreparedReadablePdf(readableFile, deleteOnClose = false) }
        }

        val readableFile = newTempFileFor(storedFile)
        return runCatching {
            if (encrypted) {
                cipher.decrypt(storedFile, readableFile)
            } else {
                storedFile.copyTo(readableFile, overwrite = true)
            }
            logMaterializeTiming(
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
            logMaterializeTiming(startedAt, purpose, status = "failed", encrypted = encrypted, fileSizeBytes = storedFile.length())
        }.getOrNull()
    }

    /** The shared readable copy of [pdfPath], decrypting it once across concurrent callers. */
    fun prepareReusable(pdfPath: String, purpose: ReadablePdfPurpose): File? {
        val startedAt = TimeSource.Monotonic.markNow()
        cleanupExpired()
        val storedFile = File(pdfPath)
        if (!storedFile.exists() || !storedFile.isFile || !storedFile.canRead()) {
            logMaterializeTiming(startedAt, purpose, status = "source_unavailable", encrypted = false, fileSizeBytes = null)
            return null
        }
        val encrypted = cipher.isEncrypted(storedFile)
        if (!encrypted) {
            logMaterializeTiming(startedAt, purpose, status = "cache_hit", encrypted = false, fileSizeBytes = storedFile.length())
            return storedFile
        }
        val fingerprint = storedFile.readablePdfFingerprint(secure = true)
        val cacheFile = cacheFileFor(storedFile)
        val inFlight = synchronized(lock) {
            traceStorageSection("PdfCache.Read.IO") {
                reusableLocked(storedFile, fingerprint, cacheFile)
            }?.let { readableFile ->
                logMaterializeTiming(startedAt, purpose, status = "cache_hit", encrypted = true, fileSizeBytes = storedFile.length())
                return readableFile
            }

            inflightBySecurePath[storedFile.absolutePath]
                ?.takeIf { entry -> entry.fingerprint == fingerprint }
                ?: ReadablePdfInflight(fingerprint).also { entry ->
                    inflightBySecurePath[storedFile.absolutePath] = entry
                }
        }
        if (inFlight.ownerThread() != Thread.currentThread()) {
            if (!inFlight.await()) {
                logMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
                return null
            }
            synchronized(lock) {
                traceStorageSection("PdfCache.Read.IO") {
                    reusableLocked(storedFile, fingerprint, cacheFile)
                }?.let { readableFile ->
                    logMaterializeTiming(
                        startedAt,
                        purpose,
                        status = "waited_for_inflight",
                        encrypted = true,
                        fileSizeBytes = storedFile.length()
                    )
                    return readableFile
                }
            }
            logMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
            return null
        }

        logMaterializeTiming(startedAt, purpose, status = "cache_miss", encrypted = true, fileSizeBytes = storedFile.length())
        val result = runCatching {
            traceStorageSection("PdfCache.Write.IO") {
                cacheFile.parentFile?.mkdirs()
                val tempFile = File(cacheFile.parentFile, decryptTempName(cacheFile))
                try {
                    cipher.decrypt(storedFile, tempFile)
                    tempFile.renameTo(cacheFile).also { renamed ->
                        if (!renamed) tempFile.copyTo(cacheFile, overwrite = true)
                    }
                } finally {
                    tempFile.delete()
                }
            }
            cacheFile.setLastModified(now())
            synchronized(lock) {
                cacheBySecurePath[storedFile.absolutePath] = ReadablePdfCacheEntry(
                    file = cacheFile,
                    fingerprint = fingerprint
                )
            }
            logMaterializeTiming(startedAt, purpose, status = "decrypted", encrypted = true, fileSizeBytes = storedFile.length())
            cacheFile
        }.onFailure {
            cacheFile.delete()
            synchronized(lock) {
                cacheBySecurePath.remove(storedFile.absolutePath)
            }
            privacyLogger.error(SafeErrorCode.of("secure_document_materialize_failed"))
            logMaterializeTiming(startedAt, purpose, status = "failed", encrypted = true, fileSizeBytes = storedFile.length())
        }.getOrNull()

        synchronized(lock) {
            if (inflightBySecurePath[storedFile.absolutePath] === inFlight) {
                inflightBySecurePath.remove(storedFile.absolutePath)
            }
            inFlight.complete()
        }
        return result
    }

    /**
     * Populates the cache from the plaintext original at the moment it is encrypted, so the first
     * post-scan preview does not have to decrypt what the caller already had in hand.
     */
    fun seedFromPlaintext(plainFile: File, secureFile: File) {
        val startedAt = TimeSource.Monotonic.markNow()
        if (!plainFile.exists() || !plainFile.isFile || !plainFile.canRead()) return
        if (!secureFile.exists() || !secureFile.isFile || !secureFile.canRead()) return

        val fingerprint = secureFile.readablePdfFingerprint(secure = true)
        val cacheFile = cacheFileFor(secureFile)
        synchronized(lock) {
            runCatching {
                cacheFile.parentFile?.mkdirs()
                val tempFile = File(cacheFile.parentFile, decryptTempName(cacheFile))
                try {
                    plainFile.copyTo(tempFile, overwrite = true, bufferSize = copyBufferBytes)
                    tempFile.renameTo(cacheFile).also { renamed ->
                        if (!renamed) tempFile.copyTo(cacheFile, overwrite = true, bufferSize = copyBufferBytes)
                    }
                } finally {
                    tempFile.delete()
                }
                cacheFile.setLastModified(now())
                cacheBySecurePath[secureFile.absolutePath] = ReadablePdfCacheEntry(
                    file = cacheFile,
                    fingerprint = fingerprint
                )
                logMaterializeTiming(
                    startedAt,
                    ReadablePdfPurpose.POST_SCAN_PREVIEW,
                    status = "seeded",
                    encrypted = true,
                    fileSizeBytes = secureFile.length()
                )
            }.onFailure {
                cacheFile.delete()
                cacheBySecurePath.remove(secureFile.absolutePath)
                privacyLogger.debug(SafeErrorCode.of("secure_pdf_cache_seed_failed"))
                logMaterializeTiming(
                    startedAt,
                    ReadablePdfPurpose.POST_SCAN_PREVIEW,
                    status = "failed",
                    encrypted = true,
                    fileSizeBytes = secureFile.length()
                )
            }
        }
    }

    /** Deletes expired readable copies and the map entries that pointed at them. */
    fun cleanupExpired() {
        sweep(expiredOnly = true)
    }

    /** Removes the readable copy of a secure document that has just been deleted. */
    fun forgetDeletedArtifact(source: File) {
        val cacheFile = cacheFileFor(source)
        runCatching { cacheFile.takeIf { it.exists() }?.delete() }
        synchronized(lock) {
            cacheBySecurePath.remove(source.absolutePath)
            inflightBySecurePath.remove(source.absolutePath)
        }
    }

    /**
     * Follows a renamed document, so a rename does not force the next open to decrypt again.
     * The cache file is keyed by source path, so it has to move with the source.
     */
    fun onArtifactRenamed(oldSource: File, newSource: File) {
        val newFingerprint = newSource.readablePdfFingerprint(secure = true)
        val newCacheFile = cacheFileFor(newSource)
        synchronized(lock) {
            val oldEntry = cacheBySecurePath.remove(oldSource.absolutePath)
            inflightBySecurePath.remove(oldSource.absolutePath)
            if (oldEntry == null || !oldEntry.file.exists() || !oldEntry.file.isFile) return

            runCatching {
                newCacheFile.parentFile?.mkdirs()
                if (oldEntry.file != newCacheFile) {
                    oldEntry.file.renameTo(newCacheFile).also { renamed ->
                        if (!renamed) {
                            oldEntry.file.copyTo(newCacheFile, overwrite = true, bufferSize = copyBufferBytes)
                            oldEntry.file.delete()
                        }
                    }
                }
                newCacheFile.setLastModified(now())
                cacheBySecurePath[newSource.absolutePath] = ReadablePdfCacheEntry(
                    file = newCacheFile,
                    fingerprint = newFingerprint
                )
            }.onFailure {
                newCacheFile.delete()
                cacheBySecurePath.remove(newSource.absolutePath)
                privacyLogger.debug(SafeErrorCode.of("secure_pdf_cache_rename_migrate_failed"))
            }
        }
    }

    private fun sweep(expiredOnly: Boolean) {
        val cutoff = now() - ttlMillis
        readableDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("pdf", ignoreCase = true) &&
                    (!expiredOnly || file.lastModified() < cutoff)
            }
            ?.forEach { file -> runCatching { file.delete() } }
        synchronized(lock) {
            cacheBySecurePath.entries.removeAll { (_, entry) ->
                !entry.file.exists() ||
                    !entry.file.isFile ||
                    (expiredOnly && entry.file.lastModified() < cutoff)
            }
            inflightBySecurePath.entries.removeAll { (path, entry) ->
                path !in cacheBySecurePath && entry.isComplete
            }
        }
        onCacheSwept()
    }

    /**
     * A fresh, uniquely named plaintext scratch file for [source] in the readable cache directory.
     * The v1-to-v2 re-encryption in the store borrows it, so a caller that is not asking for a
     * cache entry still writes its plaintext where the sweep can reach it.
     */
    fun newTempFileFor(source: File): File {
        val safeBase = FileNamingUtils.sanitizePdfFileName(source.nameWithoutExtension)
            .removeSuffix(".pdf")
            .ifBlank { "document" }
        return File(readableDir, "$safeBase-${UUID.randomUUID()}.pdf")
    }

    private fun cacheFileFor(source: File): File =
        File(readableDir, "pdf-${source.absolutePath.readableCacheKey()}.pdf")

    private fun reusableLocked(
        source: File,
        fingerprint: ReadablePdfFingerprint,
        cacheFile: File
    ): File? {
        val cutoff = now() - ttlMillis
        val cached = cacheBySecurePath[source.absolutePath]
            ?.takeIf { entry ->
                entry.fingerprint == fingerprint &&
                    entry.file == cacheFile &&
                    entry.file.exists() &&
                    entry.file.isFile &&
                    entry.file.canRead() &&
                    entry.file.lastModified() >= cutoff
            }
            ?: return null
        cached.file.setLastModified(now())
        return cached.file
    }

    private fun logMaterializeTiming(
        startedAt: TimeMark,
        purpose: ReadablePdfPurpose,
        status: String,
        encrypted: Boolean,
        fileSizeBytes: Long?,
        pageCount: Int? = null
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("secure_pdf_materialize_timing"),
            readablePdfMaterializeTimingMetadata(
                durationMs = startedAt.elapsedNow().inWholeMilliseconds,
                purpose = purpose,
                status = status,
                encrypted = encrypted,
                fileSizeBytes = fileSizeBytes,
                pageCount = pageCount
            )
        )
    }

    internal companion object {
        const val DIRECTORY = "SecureDocumentRead"

        /** `<cache entry>-<uuid>.tmp`: never reused, renamed into place or deleted by its writer. */
        fun decryptTempName(cacheFile: File): String =
            "${cacheFile.nameWithoutExtension}-${UUID.randomUUID()}.tmp"

        /** Whether [fileName] is a name [decryptTempName] gives; a `.pdf` cache entry never is. */
        fun isDecryptTempName(fileName: String): Boolean = DECRYPT_TEMP_NAME.matches(fileName)

        private val DECRYPT_TEMP_NAME = Regex("pdf-[0-9a-f]+-$RANDOM_UUID_PATTERN\\.tmp")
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

internal data class PreparedReadablePdf(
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
