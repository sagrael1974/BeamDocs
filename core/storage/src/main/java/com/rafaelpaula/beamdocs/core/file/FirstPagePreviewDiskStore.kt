package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Trace
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import java.io.File
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The disk half of the first-page preview cache (SEC2p): one encrypted page-0 preview per slot,
 * `fpe-<slotKey>.enc`, next to its plaintext fingerprint `fpe-<slotKey>.meta` (document id and
 * hashes only, never a path or a title).
 *
 * - **At rest:** the entry is a [DocumentEnvelopeCipher] v2 envelope. The JPEG is compressed
 *   ([compress]) straight into [DocumentEnvelopeCipher.encryptStreaming], so no plaintext JPEG ever reaches the
 *   disk, and it is decrypted only into memory ([DocumentEnvelopeCipher.decryptBytes] and
 *   [decode]).
 * - **Publication:** the envelope is written to a temp ([FirstPagePreviewTempName]) and only after
 *   the stream is closed is it moved to the entry, with the meta written last. The move and the
 *   meta write happen under [diskLock], which every reader takes too, so a reader sees either the
 *   previous complete pair, a half pair, or the new complete pair. Writes run one at a time
 *   ([writeLock]), so two writers never share a temp or publish over each other.
 * - **Reader rule:** a half pair (entry without meta or meta without entry) is Missing and is never
 *   deleted by a reader; the next write of that slot or the disk-limit eviction removes it. A
 *   reader deletes a pair only when its fingerprint no longer matches, or when a complete pair fails to decrypt or
 *   decode.
 * - **Legacy:** everything named with the pre-SEC2p prefix `fpv-` is a plaintext preview of an older
 *   version. [purgeLegacyFiles] removes it by name only, never by content, so it cannot touch an
 *   `fpe-` entry or an in-flight temp; it runs before the first write of a process and from the
 *   startup leftover sweep. Legacy files are never read.
 */
internal class FirstPagePreviewDiskStore(
    private val directory: File,
    private val cipher: DocumentEnvelopeCipher,
    private val maxDiskBytes: Long,
    private val clock: () -> Long,
    private val compress: (Bitmap, OutputStream) -> Boolean = ::compressJpeg,
    private val decode: (ByteArray) -> Bitmap? = ::decodeJpeg,
    private val moveFile: (File, File) -> Boolean = File::renameTo
) {
    private val diskLock = Any()
    private val writeLock = Any()
    private val legacyPurged = AtomicBoolean(false)

    /** The disk state of a slot without decrypting it. */
    fun state(slotKey: String, fingerprint: FirstPagePreviewFingerprint): FirstPagePreviewCacheState =
        synchronized(diskLock) { stateLocked(slotKey, fingerprint) }

    /** Decrypts and decodes a complete, current pair in memory; a pair that fails either is deleted. */
    fun read(slotKey: String, fingerprint: FirstPagePreviewFingerprint): FirstPagePreviewBitmapResult =
        synchronized(diskLock) {
            when (val state = stateLocked(slotKey, fingerprint)) {
                is FirstPagePreviewCacheState.Available -> decodeLocked(slotKey, state.file, fingerprint)
                FirstPagePreviewCacheState.Missing -> FirstPagePreviewBitmapResult.Missing
                FirstPagePreviewCacheState.Locked -> FirstPagePreviewBitmapResult.Locked
                FirstPagePreviewCacheState.Stale -> FirstPagePreviewBitmapResult.Stale
                is FirstPagePreviewCacheState.Failed -> FirstPagePreviewBitmapResult.Failed(state.reason)
            }
        }

    /**
     * Encrypts [bitmap] as JPEG into the slot. On any failure the slot's entry, meta and temp are
     * gone and the result is [FirstPagePreviewCacheWriteResult.FAILED].
     */
    fun write(
        slotKey: String,
        fingerprint: FirstPagePreviewFingerprint,
        bitmap: Bitmap
    ): FirstPagePreviewCacheWriteResult = synchronized(writeLock) {
        if (legacyPurged.compareAndSet(false, true)) purgeLegacyFiles()
        val entry = entryFile(slotKey)
        val meta = metaFile(slotKey)
        val temp = File(directory, FirstPagePreviewTempName.of(slotKey, clock()))
        runCatchingNonSuspending {
            directory.mkdirs()
            traceSection("FirstPagePreviewCache.Write.IO") {
                cipher.encryptStreaming(temp) { out ->
                    if (!compress(bitmap, out)) {
                        error("bitmap_compress_failed")
                    }
                }
            }
            synchronized(diskLock) {
                meta.delete()
                entry.delete()
                if (!moveFile(temp, entry)) error("first_page_preview_publish_failed")
                meta.writeText(fingerprint.stableValue(), Charsets.UTF_8)
                val now = clock()
                entry.setLastModified(now)
                meta.setLastModified(now)
                enforceDiskLimitLocked()
            }
            FirstPagePreviewCacheWriteResult.WRITTEN
        }.getOrElse {
            temp.delete()
            synchronized(diskLock) {
                entry.delete()
                meta.delete()
            }
            FirstPagePreviewCacheWriteResult.FAILED
        }
    }

    /**
     * Deletes every regular file named with the legacy plaintext prefix `fpv-`, by name only.
     * Idempotent: a second run, or one after an interrupted run, finds less or nothing.
     */
    fun purgeLegacyFiles(): ProcessLeftoverSweepResult {
        if (!Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) return ProcessLeftoverSweepResult.NONE
        val children = directory.listFiles() ?: return ProcessLeftoverSweepResult.NONE
        var removed = 0
        var failed = 0
        children.forEach { file ->
            if (!file.name.startsWith(LEGACY_PREFIX)) return@forEach
            try {
                if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return@forEach
                if (file.delete()) removed += 1 else failed += 1
            } catch (e: Exception) {
                failed += 1
            }
        }
        return ProcessLeftoverSweepResult(removed = removed, kept = 0, failed = failed)
    }

    private fun stateLocked(slotKey: String, fingerprint: FirstPagePreviewFingerprint): FirstPagePreviewCacheState {
        val entry = entryFile(slotKey)
        val meta = metaFile(slotKey)
        // A half pair is a write in progress or an interrupted one: Missing, never deleted here.
        if (!entry.isFile || !meta.isFile) return FirstPagePreviewCacheState.Missing
        val storedFingerprint = runCatching { meta.readText(Charsets.UTF_8) }.getOrNull()
            ?: return FirstPagePreviewCacheState.Failed(FirstPagePreviewCacheFailureReason.UNKNOWN)
        if (storedFingerprint != fingerprint.stableValue()) {
            entry.delete()
            meta.delete()
            return FirstPagePreviewCacheState.Stale
        }
        return FirstPagePreviewCacheState.Available(
            file = entry,
            source = FirstPagePreviewCacheSource.DISK,
            fingerprint = fingerprint
        )
    }

    private fun decodeLocked(
        slotKey: String,
        entry: File,
        fingerprint: FirstPagePreviewFingerprint
    ): FirstPagePreviewBitmapResult {
        val bitmap = traceSection("FirstPagePreviewCache.Decode.IO") {
            runCatchingNonSuspending {
                val jpeg = cipher.decryptBytes(entry)
                try {
                    decode(jpeg)
                } finally {
                    jpeg.fill(0)
                }
            }.getOrNull()
        }
        if (bitmap == null) {
            entry.delete()
            metaFile(slotKey).delete()
            return FirstPagePreviewBitmapResult.Failed(FirstPagePreviewCacheFailureReason.DECODE_FAILED)
        }
        // Entry and meta age together, so the oldest-first eviction removes a read pair as a whole.
        val now = clock()
        entry.setLastModified(now)
        metaFile(slotKey).setLastModified(now)
        return FirstPagePreviewBitmapResult.Available(
            bitmap = bitmap,
            source = FirstPagePreviewCacheSource.DISK,
            fingerprint = fingerprint
        )
    }

    /** Oldest first over the encrypted entries and their meta, the 24 MiB limit unchanged. */
    private fun enforceDiskLimitLocked() {
        val files = directory.listFiles()
            ?.filter { it.isFile && it.name.startsWith(ENTRY_PREFIX) && (it.extension == ENTRY_EXTENSION || it.extension == META_EXTENSION) }
            .orEmpty()
        var totalBytes = files.sumOf { it.length().coerceAtLeast(0L) }
        if (totalBytes <= maxDiskBytes) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (totalBytes <= maxDiskBytes) return
            totalBytes -= file.length().coerceAtLeast(0L)
            file.delete()
        }
    }

    fun entryFile(slotKey: String): File = File(directory, "$ENTRY_PREFIX$slotKey.$ENTRY_EXTENSION")

    private fun metaFile(slotKey: String): File = File(directory, "$ENTRY_PREFIX$slotKey.$META_EXTENSION")

    companion object {
        /** The prefix of every SEC2p file: encrypted entry, meta and temp. */
        const val ENTRY_PREFIX = "fpe-"

        /** The pre-SEC2p plaintext prefix; anything named with it is legacy. */
        const val LEGACY_PREFIX = "fpv-"
        const val ENTRY_EXTENSION = "enc"
        const val META_EXTENSION = "meta"
        const val JPEG_QUALITY = 84
    }
}

private fun compressJpeg(bitmap: Bitmap, out: OutputStream): Boolean =
    bitmap.compress(Bitmap.CompressFormat.JPEG, FirstPagePreviewDiskStore.JPEG_QUALITY, out)

private fun decodeJpeg(bytes: ByteArray): Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

private inline fun <T> traceSection(name: String, block: () -> T): T {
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
