package com.rafaelpaula.beamdocs.backup.data

import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Sequential `.bdbak` writer.
 *
 * The archive is emitted entry by entry straight into [output], so no full copy of the archive is
 * ever assembled in memory. The peak footprint is one document payload plus its ciphertext: AES-GCM
 * must not release unauthenticated plaintext, so a single entry is always buffered inside the JCE
 * provider regardless of how the caller feeds it. Everything above one entry is streamed.
 *
 * The head (header + manifest) is written before the first entry, which is why every entry's exact
 * plaintext size has to be known up front — see `SecureDocumentStore.plaintextSizeOf`.
 */
internal class BdbakArchiveStreamWriter(private val output: OutputStream) {
    private var headWritten = false

    fun writeHead(head: BdbakEncodedHead, entryCount: Int) {
        check(!headWritten) { "bdbak_head_already_written" }
        headWritten = true
        output.write(BDBAK_MAGIC)
        output.writeInt(head.headerBytes.size)
        output.write(head.headerBytes)
        output.writeInt(head.manifestBytes.size)
        output.write(head.manifestBytes)
        output.writeInt(entryCount)
    }

    fun writeEntry(ref: String, nonce: ByteArray, cipherText: ByteArray) {
        check(headWritten) { "bdbak_head_missing" }
        val refBytes = ref.toByteArray(Charsets.UTF_8)
        output.writeInt(refBytes.size)
        output.write(refBytes)
        output.writeInt(nonce.size)
        output.write(nonce)
        output.writeInt(cipherText.size)
        output.write(cipherText)
    }

    private fun OutputStream.writeInt(value: Int) {
        write(ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.BIG_ENDIAN).putInt(value).array())
    }
}

/**
 * Sequential `.bdbak` reader. Reads the head first, then hands out one encrypted entry at a time so
 * the caller can decrypt and stage it to disk before the next one is read.
 */
internal class BdbakArchiveStreamReader(input: InputStream) {
    private val cursor = StreamCursor(input)
    private var head: BdbakArchiveHead? = null
    private var declaredEntryCount = 0
    private var readEntryCount = 0
    private val seenRefs = mutableSetOf<String>()
    private val seenNonces = mutableSetOf<List<Byte>>()

    fun readHead(): BdbakHeadReadResult {
        check(head == null) { "bdbak_head_already_read" }
        val magic = cursor.readBytesOrNull(BDBAK_MAGIC.size)
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (!magic.contentEquals(BDBAK_MAGIC)) {
            return BdbakHeadReadResult.Invalid(BdbakFormatError.BAD_MAGIC)
        }

        val headerSize = cursor.readIntOrNull()
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (headerSize <= 0) return BdbakHeadReadResult.Invalid(BdbakFormatError.INVALID_HEADER)
        if (headerSize > BdbakFormatLimits.MAX_HEADER_BYTES) {
            return BdbakHeadReadResult.Invalid(BdbakFormatError.HEADER_TOO_LARGE)
        }
        val headerBytes = cursor.readBytesOrNull(headerSize)
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        val header = BdbakArchiveCodec.parseHeaderJson(headerBytes.decodeToString())
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.INVALID_HEADER)
        BdbakArchiveCodec.validateHeader(header)?.let { return BdbakHeadReadResult.Invalid(it) }

        val manifestSize = cursor.readIntOrNull()
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (manifestSize <= 0) return BdbakHeadReadResult.Invalid(BdbakFormatError.INVALID_MANIFEST)
        if (manifestSize > BdbakFormatLimits.MAX_MANIFEST_BYTES) {
            return BdbakHeadReadResult.Invalid(BdbakFormatError.MANIFEST_TOO_LARGE)
        }
        val manifestBytes = cursor.readBytesOrNull(manifestSize)
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        val manifest = BdbakArchiveCodec.parseManifestJson(manifestBytes.decodeToString())
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.INVALID_MANIFEST)
        BdbakArchiveCodec.validateManifest(manifest)?.let { return BdbakHeadReadResult.Invalid(it) }

        val entryCount = cursor.readIntOrNull()
            ?: return BdbakHeadReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (entryCount < 0 || entryCount > BdbakFormatLimits.MAX_ENTRY_COUNT) {
            return BdbakHeadReadResult.Invalid(BdbakFormatError.TOO_MANY_ENTRIES)
        }

        declaredEntryCount = entryCount
        val resolved = BdbakArchiveHead(
            header = header,
            manifest = manifest,
            headerAad = headerBytes,
            manifestAad = manifestBytes,
            entryCount = entryCount
        )
        head = resolved
        return BdbakHeadReadResult.Success(resolved)
    }

    fun readNextEntry(): BdbakEntryReadResult {
        val currentHead = checkNotNull(head) { "bdbak_head_missing" }
        if (readEntryCount == declaredEntryCount) {
            return if (cursor.isAtEnd()) {
                BdbakEntryReadResult.End
            } else {
                BdbakEntryReadResult.Invalid(BdbakFormatError.TRAILING_BYTES)
            }
        }

        val refSize = cursor.readIntOrNull()
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (refSize <= 0 || refSize > BdbakFormatLimits.MAX_REF_LENGTH) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.REF_TOO_LONG)
        }
        val ref = cursor.readBytesOrNull(refSize)?.decodeToString()
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (ref.length > BdbakFormatLimits.MAX_REF_LENGTH) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.REF_TOO_LONG)
        }
        if (!seenRefs.add(ref)) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
        }
        if (currentHead.manifest.entries.none { it.ref == ref }) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
        }

        val nonceSize = cursor.readIntOrNull()
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (nonceSize <= 0) return BdbakEntryReadResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
        val nonce = cursor.readBytesOrNull(nonceSize)
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (!seenNonces.add(nonce.toList())) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.NONCE_REUSE)
        }

        val cipherTextSize = cursor.readIntOrNull()
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)
        if (cipherTextSize <= 0 || cipherTextSize.toLong() > BdbakFormatLimits.MAX_ENTRY_BYTES) {
            return BdbakEntryReadResult.Invalid(BdbakFormatError.ENTRY_TOO_LARGE)
        }
        val cipherText = cursor.readBytesOrNull(cipherTextSize)
            ?: return BdbakEntryReadResult.Invalid(BdbakFormatError.TRUNCATED)

        readEntryCount += 1
        return BdbakEntryReadResult.Success(BdbakEncryptedEntryPayload(ref, nonce, cipherText))
    }

    /**
     * Bounded, forward-only view over the source stream. Refuses to hand out more than
     * [BdbakFormatLimits.MAX_ARCHIVE_BYTES] in total, so a hostile length prefix cannot make the
     * reader allocate an unbounded buffer.
     */
    private class StreamCursor(private val input: InputStream) {
        private var consumed = 0L
        private var lookahead: Int = LOOKAHEAD_UNSET

        fun readIntOrNull(): Int? =
            readBytesOrNull(Int.SIZE_BYTES)?.let { bytes ->
                ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).int
            }

        fun readBytesOrNull(size: Int): ByteArray? {
            if (size < 0) return null
            if (consumed + size > BdbakFormatLimits.MAX_ARCHIVE_BYTES) return null
            val buffer = ByteArray(size)
            var offset = 0
            if (size > 0 && lookahead != LOOKAHEAD_UNSET) {
                buffer[0] = lookahead.toByte()
                lookahead = LOOKAHEAD_UNSET
                offset = 1
            }
            while (offset < size) {
                val read = input.read(buffer, offset, size - offset)
                if (read == -1) return null
                offset += read
            }
            consumed += size.toLong()
            return buffer
        }

        fun isAtEnd(): Boolean {
            if (lookahead != LOOKAHEAD_UNSET) return false
            val next = input.read()
            if (next == -1) return true
            lookahead = next
            return false
        }

        private companion object {
            const val LOOKAHEAD_UNSET = -1
        }
    }
}

/** Header and manifest of an archive, plus the exact bytes both contribute to entry AAD. */
internal class BdbakArchiveHead(
    val header: BdbakHeader,
    val manifest: BdbakManifest,
    val headerAad: ByteArray,
    val manifestAad: ByteArray,
    val entryCount: Int
) {
    fun aadFor(entry: BdbakManifestEntry): ByteArray =
        bdbakAadFor(
            formatVersion = header.formatVersion,
            headerAad = headerAad,
            manifestAad = manifestAad,
            entry = entry
        )
}

/** Serialized, size-checked head bytes, ready to stream. */
internal class BdbakEncodedHead(
    val headerBytes: ByteArray,
    val manifestBytes: ByteArray
)

internal sealed interface BdbakHeadReadResult {
    data class Success(val head: BdbakArchiveHead) : BdbakHeadReadResult
    data class Invalid(val error: BdbakFormatError) : BdbakHeadReadResult
}

internal sealed interface BdbakEntryReadResult {
    data class Success(val entry: BdbakEncryptedEntryPayload) : BdbakEntryReadResult
    data object End : BdbakEntryReadResult
    data class Invalid(val error: BdbakFormatError) : BdbakEntryReadResult
}

internal val BDBAK_MAGIC: ByteArray = byteArrayOf(
    'B'.code.toByte(),
    'D'.code.toByte(),
    'B'.code.toByte(),
    'A'.code.toByte(),
    'K'.code.toByte(),
    '1'.code.toByte()
)

/**
 * Exact on-disk size of an archive built from [manifest]. Known before the first byte is written,
 * so an over-limit library is reported as a dedicated error instead of failing halfway through.
 */
internal fun bdbakArchiveSizeOf(head: BdbakEncodedHead, manifest: BdbakManifest): Long {
    val prefix = BDBAK_MAGIC.size.toLong() +
        Int.SIZE_BYTES + head.headerBytes.size +
        Int.SIZE_BYTES + head.manifestBytes.size +
        Int.SIZE_BYTES
    return manifest.entries.fold(prefix) { total, entry ->
        total +
            Int.SIZE_BYTES + entry.ref.toByteArray(Charsets.UTF_8).size +
            Int.SIZE_BYTES + BDBAK_ENTRY_NONCE_BYTES +
            Int.SIZE_BYTES + entry.byteSize + BDBAK_GCM_TAG_BYTES
    }
}

internal const val BDBAK_ENTRY_NONCE_BYTES = 12
internal const val BDBAK_GCM_TAG_BYTES = 16

internal fun bdbakAadFor(
    formatVersion: Int,
    headerAad: ByteArray,
    manifestAad: ByteArray,
    entry: BdbakManifestEntry
): ByteArray =
    if (formatVersion >= 2) {
        headerAad + manifestAad + entry.toAadBytes()
    } else {
        headerAad
    }
