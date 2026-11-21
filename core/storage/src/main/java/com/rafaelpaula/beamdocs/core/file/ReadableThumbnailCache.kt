package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The plaintext copies of encrypted thumbnails that the UI is allowed to read, and everything that
 * keeps them bounded.
 *
 * A thumbnail is decrypted into the app cache directory and handed out as a path, so two rules
 * matter more than speed. Only one decryption per source may run at a time — a grid scrolling past
 * the same row would otherwise write the same file from several threads at once, which is why the
 * materialization takes a per-source lock and re-checks the cache after acquiring it. And a copy
 * may not outlive its purpose: every read sweeps expired files, throttled so that scrolling does
 * not turn into a directory listing per frame.
 *
 * Two time bases. [now] is the wall clock: file ages are `lastModified` stamps, which only the wall
 * clock can be compared with. The cleanup throttle is a duration inside this process, so it runs
 * on [monotonic]; the first read after start sweeps at once, and setting the device clock back
 * cannot hold off the next sweep. Both are seams; the throttle is otherwise only observable by
 * waiting 30 seconds.
 */
internal class ReadableThumbnailCache(
    private val cacheDir: File,
    private val cipher: DocumentEnvelopeCipher,
    private val privacyLogger: PrivacyLogger,
    private val ttlMillis: Long,
    private val cleanupThrottleMillis: Long,
    private val now: () -> Long,
    private val monotonic: TimeSource.WithComparableMarks
) {
    private val lock = Any()
    private val cacheBySecurePath = mutableMapOf<String, File>()
    private val locksBySecurePath = mutableMapOf<String, Any>()
    private var lastCleanupAt: ComparableTimeMark? = null

    private val readableDir: File
        get() = File(cacheDir, DIRECTORY).also { it.mkdirs() }

    /** The readable path for [thumbnailPath], decrypting it if no live copy exists. */
    fun readablePath(thumbnailPath: String): String {
        val startedAt = TimeSource.Monotonic.markNow()
        val thumbnailFile = File(thumbnailPath)
        if (!cipher.isEncrypted(thumbnailFile)) {
            logReadTiming(startedAt, status = "plain_reuse", cacheHit = true)
            return thumbnailPath
        }
        cleanupIfDue()
        reusable(thumbnailFile)?.let { readableFile ->
            logReadTiming(startedAt, status = "cache", cacheHit = true)
            return readableFile.absolutePath
        }
        return materializeSingleFlight(thumbnailFile, startedAt) ?: thumbnailPath
    }

    /** Deletes expired readable copies and restarts the throttle window. */
    fun cleanupExpired() {
        deleteCacheFiles(expiredOnly = true)
        synchronized(lock) { lastCleanupAt = monotonic.markNow() }
    }

    /** Drops map entries whose files are gone. Runs with the PDF cache sweep, which owns the schedule. */
    fun pruneStaleEntries() {
        synchronized(lock) {
            cacheBySecurePath.entries.removeAll { (_, file) -> !file.exists() }
            locksBySecurePath.entries.removeAll { (path, _) ->
                path !in cacheBySecurePath && !File(path).exists()
            }
        }
    }

    /** Removes the readable copy of a secure thumbnail that has just been deleted. */
    fun forgetDeletedArtifact(source: File) {
        synchronized(lock) {
            cacheBySecurePath.remove(source.absolutePath)
                ?.let { file -> runCatching { file.takeIf { it.exists() }?.delete() } }
            runCatching {
                cacheFileFor(source)
                    .takeIf { file -> file.exists() }
                    ?.delete()
            }
            locksBySecurePath.remove(source.absolutePath)
        }
    }

    private fun cacheFileFor(source: File): File {
        val safeBase = FileNamingUtils.sanitizePdfFileName(source.nameWithoutExtension)
            .removeSuffix(".pdf")
            .ifBlank { "thumbnail" }
        return File(readableDir, "$safeBase-${source.absolutePath.readableCacheKey()}.jpg")
    }

    private fun reusable(source: File): File? {
        val cutoff = now() - ttlMillis
        val cached = synchronized(lock) {
            cacheBySecurePath[source.absolutePath]
                ?.takeIf { file -> file.exists() && file.isFile && file.canRead() && file.lastModified() >= cutoff }
                ?: cacheFileFor(source)
                    .takeIf { file -> file.exists() && file.isFile && file.canRead() && file.lastModified() >= cutoff }
                    ?.also { file -> cacheBySecurePath[source.absolutePath] = file }
        } ?: return null
        cached.setLastModified(now())
        return cached
    }

    private fun materializeSingleFlight(source: File, startedAt: TimeMark): String? {
        val perSourceLock = synchronized(lock) {
            locksBySecurePath.getOrPut(source.absolutePath) { Any() }
        }
        synchronized(perSourceLock) {
            reusable(source)?.let { readableFile ->
                logReadTiming(startedAt, status = "cache_after_wait", cacheHit = true)
                return readableFile.absolutePath
            }
            val readableFile = cacheFileFor(source)
            return runCatching {
                cipher.decrypt(source, readableFile)
                readableFile.setLastModified(now())
                synchronized(lock) {
                    cacheBySecurePath[source.absolutePath] = readableFile
                }
                logReadTiming(startedAt, status = "decrypted", cacheHit = false)
                readableFile.absolutePath
            }.onFailure {
                readableFile.delete()
                synchronized(lock) {
                    cacheBySecurePath.remove(source.absolutePath)
                }
                privacyLogger.error(SafeErrorCode.of("secure_thumbnail_materialize_failed"))
                logReadTiming(startedAt, status = "failed", cacheHit = false)
            }.also {
                synchronized(lock) {
                    if (locksBySecurePath[source.absolutePath] === perSourceLock) {
                        locksBySecurePath.remove(source.absolutePath)
                    }
                }
            }.getOrNull()
        }
    }

    private fun deleteCacheFiles(expiredOnly: Boolean) {
        val cutoff = now() - ttlMillis
        readableDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    file.extension.equals("jpg", ignoreCase = true) &&
                    (!expiredOnly || file.lastModified() < cutoff)
            }
            ?.forEach { file -> runCatching { file.delete() } }
    }

    private fun cleanupIfDue() {
        val checkedAt = monotonic.markNow()
        val shouldCleanup = synchronized(lock) {
            val last = lastCleanupAt
            if (last == null || checkedAt - last >= cleanupThrottleMillis.milliseconds) {
                lastCleanupAt = checkedAt
                true
            } else {
                false
            }
        }
        if (shouldCleanup) {
            deleteCacheFiles(expiredOnly = true)
        }
    }

    private fun logReadTiming(startedAt: TimeMark, status: String, cacheHit: Boolean) {
        privacyLogger.debug(
            SafeErrorCode.of("secure_thumbnail_read_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "cacheHit" to PrivacySafeString.flag(cacheHit),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }

    internal companion object {
        const val DIRECTORY = "SecureThumbnailRead"
    }
}
