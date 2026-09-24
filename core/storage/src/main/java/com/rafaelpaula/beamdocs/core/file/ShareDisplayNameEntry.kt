package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.common.Constants.PDF_EXTENSION
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * One published share name: the file name a recipient sees for the PDF behind one shared URI.
 *
 * The entry never holds the URI itself, only the SHA-256 of its base form (see [ShareBaseUri]),
 * which is enough to refuse a token presented with a URI it was not minted for.
 */
internal class ShareDisplayNameEntry(
    val token: String,
    val displayName: String,
    val createdAtMillis: Long,
    val expiresAtMillis: Long,
    val baseUriSha256: ByteArray
) {
    /** Valid only inside `[createdAt, expiresAt)`: a clock set back before creation is not "fresh". */
    fun isValidAt(nowMillis: Long): Boolean = nowMillis in createdAtMillis until expiresAtMillis

    /** Redacted on purpose: the display name is a document title. */
    override fun toString(): String = "ShareDisplayNameEntry(<redacted>)"
}

/**
 * The plaintext layout of an entry, before [DocumentEnvelopeCipher] encrypts it:
 * ```
 * version (1B) | token (16B) | createdAt (8B) | expiresAt (8B) | SHA-256(base URI) (32B)
 *   | name length (2B) | name (UTF-8)
 * ```
 * The array is allocated at its exact size, so the caller can wipe the only copy of the name.
 */
internal object ShareDisplayNameEntryCodec {
    const val VERSION: Byte = 1
    private const val HASH_BYTES = 32
    private const val FIXED_BYTES = 1 + ShareDisplayNameToken.BYTES + 8 + 8 + HASH_BYTES + 2

    fun encode(entry: ShareDisplayNameEntry): ByteArray {
        require(ShareDisplayNameRules.isFinalName(entry.displayName)) { "invalid_share_display_name" }
        require(entry.baseUriSha256.size == HASH_BYTES) { "invalid_share_uri_hash" }
        val tokenBytes = requireNotNull(ShareDisplayNameToken.toBytes(entry.token)) { "invalid_share_token" }
        val nameBytes = entry.displayName.toByteArray(Charsets.UTF_8)
        try {
            val output = ByteArray(FIXED_BYTES + nameBytes.size)
            ByteBuffer.wrap(output)
                .put(VERSION)
                .put(tokenBytes)
                .putLong(entry.createdAtMillis)
                .putLong(entry.expiresAtMillis)
                .put(entry.baseUriSha256)
                .putShort(nameBytes.size.toShort())
                .put(nameBytes)
            return output
        } finally {
            nameBytes.fill(0)
        }
    }

    /** `null` for anything that is not exactly one well-formed version-1 entry. */
    fun decode(bytes: ByteArray): ShareDisplayNameEntry? {
        if (bytes.size < FIXED_BYTES) return null
        val buffer = ByteBuffer.wrap(bytes)
        if (buffer.get() != VERSION) return null
        val tokenBytes = ByteArray(ShareDisplayNameToken.BYTES).also { buffer.get(it) }
        val createdAt = buffer.long
        val expiresAt = buffer.long
        val hash = ByteArray(HASH_BYTES).also { buffer.get(it) }
        val nameLength = buffer.short.toInt() and 0xFFFF
        if (nameLength != buffer.remaining()) return null
        val name = decodeStrictUtf8(buffer) ?: return null
        if (!ShareDisplayNameRules.isFinalName(name)) return null
        return ShareDisplayNameEntry(
            token = ShareDisplayNameToken.fromBytes(tokenBytes),
            displayName = name,
            createdAtMillis = createdAt,
            expiresAtMillis = expiresAt,
            baseUriSha256 = hash
        )
    }

    private fun decodeStrictUtf8(buffer: ByteBuffer): String? = try {
        val chars: CharBuffer = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(buffer)
        chars.toString()
    } catch (exception: CharacterCodingException) {
        null
    }
}

/**
 * What a stored name must look like: a finished recipient file name as [PdfExportFileNamePolicy]
 * builds it, not a raw title. Checked on both sides so a store never persists, and a reader never
 * returns, a name with a separator or a control character in it.
 */
internal object ShareDisplayNameRules {
    fun isFinalName(name: String): Boolean =
        name.length in PDF_EXTENSION.length + 1..FileNamingUtils.MAX_PDF_FILE_NAME_LENGTH &&
            name.endsWith(PDF_EXTENSION) &&
            name.none { it == '/' || it == '\\' || it.isISOControl() }
}

/**
 * The random handle a share URI carries instead of a title: 16 bytes from [SecureRandom], written
 * as 32 lowercase hex characters. [isValid] is the gate before a token is ever used as a file name.
 */
internal object ShareDisplayNameToken {
    const val BYTES = 16
    private const val LENGTH = BYTES * 2
    private const val HEX = "0123456789abcdef"

    fun generate(random: SecureRandom): String {
        val bytes = ByteArray(BYTES).also(random::nextBytes)
        return fromBytes(bytes)
    }

    fun isValid(token: String): Boolean = token.length == LENGTH && token.all { it in HEX }

    fun fromBytes(bytes: ByteArray): String = buildString(bytes.size * 2) {
        bytes.forEach { byte ->
            val value = byte.toInt() and 0xFF
            append(HEX[value ushr 4])
            append(HEX[value and 0x0F])
        }
    }

    fun toBytes(token: String): ByteArray? {
        if (!isValid(token)) return null
        return ByteArray(BYTES) { index ->
            ((HEX.indexOf(token[index * 2]) shl 4) or HEX.indexOf(token[index * 2 + 1])).toByte()
        }
    }
}

/**
 * The one definition of a share URI's base: everything before its query and fragment. The token
 * travels in the query, so the URI a recipient queries and the URI the name was published for
 * differ only there. `?` and `#` inside a path segment are percent-encoded, so the first raw one
 * always starts the query or the fragment.
 */
object ShareBaseUri {
    fun of(uri: String): String {
        val end = uri.indexOfFirst { it == '?' || it == '#' }
        return if (end < 0) uri else uri.substring(0, end)
    }

    internal fun sha256(uri: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(of(uri).toByteArray(Charsets.UTF_8))
}
