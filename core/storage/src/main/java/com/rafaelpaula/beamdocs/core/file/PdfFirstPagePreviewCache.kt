package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Trace
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfFirstPagePreviewCache @Inject constructor(
    @ApplicationContext context: Context,
    dispatchers: CoroutineDispatchers,
    privacyLogger: PrivacyLogger,
    clock: Clock
) : PdfFirstPagePreviewCacheGateway {
    private val delegate = PdfFirstPagePreviewCacheDelegate(
        cacheDir = File(context.cacheDir, CACHE_DIR_NAME),
        ioDispatcher = dispatchers.io,
        privacyLogger = privacyLogger,
        clock = clock::millis
    )

    override suspend fun stateFor(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewCacheState =
        delegate.stateFor(documentId, pdfPath, pageIndex, targetWidthPx)

    override suspend fun readBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewBitmapResult =
        delegate.readBitmap(documentId, pdfPath, pageIndex, targetWidthPx)

    override fun rememberRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ) {
        delegate.rememberRenderedBitmap(documentId, pdfPath, pageIndex, targetWidthPx, bitmap)
    }

    override suspend fun writeRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ): FirstPagePreviewCacheWriteResult =
        delegate.writeRenderedBitmap(documentId, pdfPath, pageIndex, targetWidthPx, bitmap)

    override suspend fun clearMemory() {
        delegate.clearMemory()
    }

    fun clearMemoryNow() {
        delegate.clearMemoryNow()
    }

    override suspend fun onTrimMemory() {
        delegate.onTrimMemory()
    }

    companion object {
        const val CACHE_DIR_NAME = "FirstPagePreviewCache"
    }
}

interface PdfFirstPagePreviewCacheGateway {
    suspend fun stateFor(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewCacheState

    suspend fun readBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewBitmapResult

    fun rememberRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    )

    suspend fun writeRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ): FirstPagePreviewCacheWriteResult

    suspend fun clearMemory()

    suspend fun onTrimMemory()
}

sealed interface FirstPagePreviewCacheState {
    data class Available(
        val file: File,
        val source: FirstPagePreviewCacheSource,
        val fingerprint: FirstPagePreviewFingerprint
    ) : FirstPagePreviewCacheState

    data object Missing : FirstPagePreviewCacheState
    data object Locked : FirstPagePreviewCacheState
    data object Stale : FirstPagePreviewCacheState
    data class Failed(val reason: FirstPagePreviewCacheFailureReason) : FirstPagePreviewCacheState
}

sealed interface FirstPagePreviewBitmapResult {
    data class Available(
        val bitmap: Bitmap,
        val source: FirstPagePreviewCacheSource,
        val fingerprint: FirstPagePreviewFingerprint
    ) : FirstPagePreviewBitmapResult

    data object Missing : FirstPagePreviewBitmapResult
    data object Locked : FirstPagePreviewBitmapResult
    data object Stale : FirstPagePreviewBitmapResult
    data class Failed(val reason: FirstPagePreviewCacheFailureReason) : FirstPagePreviewBitmapResult
}

enum class FirstPagePreviewCacheSource {
    MEMORY,
    DISK
}

enum class FirstPagePreviewCacheFailureReason {
    SOURCE_UNAVAILABLE,
    DECODE_FAILED,
    WRITE_FAILED,
    UNSUPPORTED_PAGE,
    UNKNOWN
}

enum class FirstPagePreviewCacheWriteResult {
    WRITTEN,
    SKIPPED,
    FAILED
}

data class FirstPagePreviewFingerprint(
    val documentId: Long,
    val contentRevision: String,
    val schemaVersion: Int,
    val pageIndex: Int,
    val targetSizeBucket: String,
    val qualityBucket: String
) {
    fun stableValue(): String =
        listOf(
            "doc=$documentId",
            "rev=$contentRevision",
            "schema=$schemaVersion",
            "page=$pageIndex",
            "size=$targetSizeBucket",
            "quality=$qualityBucket"
        ).joinToString(separator = "|")
}

internal class PdfFirstPagePreviewCacheDelegate(
    private val cacheDir: File,
    private val ioDispatcher: CoroutineDispatcher,
    private val maxMemoryEntries: Int = DEFAULT_MAX_MEMORY_ENTRIES,
    private val maxDiskBytes: Long = DEFAULT_MAX_DISK_BYTES,
    private val privacyLogger: PrivacyLogger = PrivacyLogger(),
    private val clock: () -> Long
) : PdfFirstPagePreviewCacheGateway {
    private val lock = Any()
    private val memoryCache = object : LinkedHashMap<String, MemoryEntry>(maxMemoryEntries, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MemoryEntry>): Boolean =
            size > maxMemoryEntries
    }

    override suspend fun stateFor(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewCacheState =
        withContext(ioDispatcher) {
            val identity = buildIdentity(documentId, pdfPath, pageIndex, targetWidthPx)
                ?: return@withContext FirstPagePreviewCacheState.Failed(
                    FirstPagePreviewCacheFailureReason.SOURCE_UNAVAILABLE
                )
            stateForIdentity(identity)
        }

    override suspend fun readBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): FirstPagePreviewBitmapResult =
        withContext(ioDispatcher) {
            val startedAt = TimeSource.Monotonic.markNow()
            val identity = buildIdentity(documentId, pdfPath, pageIndex, targetWidthPx)
                ?: return@withContext FirstPagePreviewBitmapResult.Failed(
                    FirstPagePreviewCacheFailureReason.SOURCE_UNAVAILABLE
                ).also { logRead(documentId, startedAt, status = "source_unavailable", source = null) }

            synchronized(lock) {
                memoryCache[identity.slotKey]
                    ?.takeIf { entry -> entry.fingerprint == identity.fingerprint }
                    ?.let { entry ->
                        logRead(documentId, startedAt, status = "ready", source = FirstPagePreviewCacheSource.MEMORY)
                        return@withContext FirstPagePreviewBitmapResult.Available(
                            bitmap = entry.bitmap,
                            source = FirstPagePreviewCacheSource.MEMORY,
                            fingerprint = identity.fingerprint
                        )
                    }
            }

            when (val state = stateForIdentity(identity)) {
                is FirstPagePreviewCacheState.Available -> {
                    val bitmap = traceCacheSection("FirstPagePreviewCache.Decode.IO") {
                        BitmapFactory.decodeFile(state.file.absolutePath)
                    }
                    if (bitmap == null) {
                        state.file.delete()
                        metadataFile(identity).delete()
                        synchronized(lock) { memoryCache.remove(identity.slotKey) }
                        logRead(documentId, startedAt, status = "decode_failed", source = FirstPagePreviewCacheSource.DISK)
                        FirstPagePreviewBitmapResult.Failed(FirstPagePreviewCacheFailureReason.DECODE_FAILED)
                    } else {
                        synchronized(lock) {
                            memoryCache[identity.slotKey] = MemoryEntry(identity.fingerprint, bitmap)
                        }
                        state.file.setLastModified(clock())
                        logRead(documentId, startedAt, status = "ready", source = FirstPagePreviewCacheSource.DISK)
                        FirstPagePreviewBitmapResult.Available(
                            bitmap = bitmap,
                            source = FirstPagePreviewCacheSource.DISK,
                            fingerprint = identity.fingerprint
                        )
                    }
                }
                FirstPagePreviewCacheState.Missing -> {
                    logRead(documentId, startedAt, status = "missing", source = null)
                    FirstPagePreviewBitmapResult.Missing
                }
                FirstPagePreviewCacheState.Locked -> {
                    logRead(documentId, startedAt, status = "locked", source = null)
                    FirstPagePreviewBitmapResult.Locked
                }
                FirstPagePreviewCacheState.Stale -> {
                    logRead(documentId, startedAt, status = "stale", source = null)
                    FirstPagePreviewBitmapResult.Stale
                }
                is FirstPagePreviewCacheState.Failed -> {
                    logRead(documentId, startedAt, status = "failed", source = null)
                    FirstPagePreviewBitmapResult.Failed(state.reason)
                }
            }
        }

    override fun rememberRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ) {
        val identity = buildIdentity(documentId, pdfPath, pageIndex, targetWidthPx) ?: return
        synchronized(lock) {
            memoryCache[identity.slotKey] = MemoryEntry(identity.fingerprint, bitmap)
        }
    }

    override suspend fun writeRenderedBitmap(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int,
        bitmap: Bitmap
    ): FirstPagePreviewCacheWriteResult =
        withContext(ioDispatcher) {
            val startedAt = TimeSource.Monotonic.markNow()
            val identity = buildIdentity(documentId, pdfPath, pageIndex, targetWidthPx)
                ?: return@withContext FirstPagePreviewCacheWriteResult.FAILED
            if (pageIndex != FIRST_PAGE_INDEX) {
                return@withContext FirstPagePreviewCacheWriteResult.SKIPPED
            }
            val cacheFile = cacheFile(identity)
            val metaFile = metadataFile(identity)
            val tempFile = File(cacheDir, "${cacheFile.nameWithoutExtension}-${clock()}.tmp")
            val result = runCatchingNonSuspending {
                cacheDir.mkdirs()
                traceCacheSection("FirstPagePreviewCache.Write.IO") {
                    tempFile.outputStream().use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                            error("bitmap_compress_failed")
                        }
                    }
                    if (!tempFile.renameTo(cacheFile)) {
                        tempFile.copyTo(cacheFile, overwrite = true)
                    }
                }
                tempFile.delete()
                metaFile.writeText(identity.fingerprint.stableValue(), Charsets.UTF_8)
                cacheFile.setLastModified(clock())
                metaFile.setLastModified(clock())
                enforceDiskLimit()
                FirstPagePreviewCacheWriteResult.WRITTEN
            }.onFailure {
                tempFile.delete()
                cacheFile.delete()
                metaFile.delete()
                privacyLogger.debug(SafeErrorCode.of("first_page_preview_cache_write_failed"))
            }.getOrDefault(FirstPagePreviewCacheWriteResult.FAILED)
            logWrite(documentId, startedAt, result)
            result
        }

    override suspend fun clearMemory() {
        withContext(ioDispatcher) {
            clearMemoryNow()
        }
    }

    fun clearMemoryNow() {
        synchronized(lock) {
            memoryCache.clear()
        }
    }

    override suspend fun onTrimMemory() {
        withContext(ioDispatcher) {
            synchronized(lock) {
                val retained = memoryCache.entries.toList().takeLast(1).map { entry ->
                    entry.key to entry.value
                }
                memoryCache.clear()
                retained.forEach { (key, entry) -> memoryCache[key] = entry }
            }
        }
    }

    private fun stateForIdentity(identity: CacheIdentity): FirstPagePreviewCacheState {
        if (identity.pageIndex != FIRST_PAGE_INDEX) {
            return FirstPagePreviewCacheState.Failed(FirstPagePreviewCacheFailureReason.UNSUPPORTED_PAGE)
        }
        synchronized(lock) {
            memoryCache[identity.slotKey]
                ?.takeIf { entry -> entry.fingerprint == identity.fingerprint }
                ?.let {
                    val file = cacheFile(identity)
                    if (file.exists() && file.isFile && file.canRead()) {
                        return FirstPagePreviewCacheState.Available(
                            file = file,
                            source = FirstPagePreviewCacheSource.MEMORY,
                            fingerprint = identity.fingerprint
                        )
                    }
                }
        }
        val cacheFile = cacheFile(identity)
        val metaFile = metadataFile(identity)
        if (!cacheFile.exists() && !metaFile.exists()) return FirstPagePreviewCacheState.Missing
        if (!cacheFile.exists() || !cacheFile.isFile || !cacheFile.canRead() || !metaFile.exists()) {
            cacheFile.delete()
            metaFile.delete()
            return FirstPagePreviewCacheState.Stale
        }
        val storedFingerprint = runCatching { metaFile.readText(Charsets.UTF_8) }.getOrNull()
            ?: return FirstPagePreviewCacheState.Failed(FirstPagePreviewCacheFailureReason.UNKNOWN)
        if (storedFingerprint != identity.fingerprint.stableValue()) {
            cacheFile.delete()
            metaFile.delete()
            synchronized(lock) { memoryCache.remove(identity.slotKey) }
            return FirstPagePreviewCacheState.Stale
        }
        return FirstPagePreviewCacheState.Available(
            file = cacheFile,
            source = FirstPagePreviewCacheSource.DISK,
            fingerprint = identity.fingerprint
        )
    }

    private fun buildIdentity(
        documentId: Long,
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): CacheIdentity? {
        val source = File(pdfPath)
        if (!source.exists() || !source.isFile || !source.canRead()) return null
        val sizeBucket = targetWidthPx.toTargetSizeBucket()
        val slotKey = listOf(
            "doc=$documentId",
            "schema=$SCHEMA_VERSION",
            "page=$pageIndex",
            "size=$sizeBucket",
            "quality=$QUALITY_BUCKET"
        ).joinToString(separator = "|").stableCacheKey()
        val contentRevision = listOf(
            source.length().coerceAtLeast(0L).toString(),
            source.lastModified().coerceAtLeast(0L).toString()
        ).joinToString(separator = ":").stableCacheKey()
        return CacheIdentity(
            slotKey = slotKey,
            pageIndex = pageIndex,
            fingerprint = FirstPagePreviewFingerprint(
                documentId = documentId,
                contentRevision = contentRevision,
                schemaVersion = SCHEMA_VERSION,
                pageIndex = pageIndex,
                targetSizeBucket = sizeBucket,
                qualityBucket = QUALITY_BUCKET
            )
        )
    }

    private fun cacheFile(identity: CacheIdentity): File =
        File(cacheDir, "fpv-${identity.slotKey}.jpg")

    private fun metadataFile(identity: CacheIdentity): File =
        File(cacheDir, "fpv-${identity.slotKey}.meta")

    private fun enforceDiskLimit() {
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && (it.extension == "jpg" || it.extension == "meta") }
            .orEmpty()
        var totalBytes = files.sumOf { it.length().coerceAtLeast(0L) }
        if (totalBytes <= maxDiskBytes) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (totalBytes <= maxDiskBytes) return
            totalBytes -= file.length().coerceAtLeast(0L)
            file.delete()
        }
    }

    private fun logRead(
        documentId: Long,
        startedAt: TimeMark,
        status: String,
        source: FirstPagePreviewCacheSource?
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("first_page_preview_cache_read"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "source" to PrivacySafeString.safe(source?.name?.lowercase() ?: "none"),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }

    private fun logWrite(
        documentId: Long,
        startedAt: TimeMark,
        result: FirstPagePreviewCacheWriteResult
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("first_page_preview_cache_write"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(result.name.lowercase()),
                "dispatcher" to PrivacySafeString.safe("io")
            )
        )
    }

    private data class CacheIdentity(
        val slotKey: String,
        val pageIndex: Int,
        val fingerprint: FirstPagePreviewFingerprint
    )

    private data class MemoryEntry(
        val fingerprint: FirstPagePreviewFingerprint,
        val bitmap: Bitmap
    )

    private companion object {
        const val SCHEMA_VERSION = 1
        const val FIRST_PAGE_INDEX = 0
        const val JPEG_QUALITY = 84
        const val QUALITY_BUCKET = "jpeg84"
        const val DEFAULT_MAX_MEMORY_ENTRIES = 4
        const val DEFAULT_MAX_DISK_BYTES = 24L * 1024L * 1024L
        const val LOAD_FACTOR = 0.75f
    }
}

private fun Int.toTargetSizeBucket(): String {
    val safeWidth = coerceAtLeast(1)
    val bucket = ((safeWidth + 99) / 100) * 100
    return "w$bucket"
}

private fun String.stableCacheKey(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.take(16).joinToString(separator = "") { byte -> "%02x".format(byte) }
}

private inline fun <T> traceCacheSection(name: String, block: () -> T): T {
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
