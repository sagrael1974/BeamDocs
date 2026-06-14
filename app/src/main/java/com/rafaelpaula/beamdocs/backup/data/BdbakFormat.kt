package com.rafaelpaula.beamdocs.backup.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object BdbakFormatLimits {
    const val MAX_ARCHIVE_BYTES: Long = 2_147_483_648L
    const val MAX_MANIFEST_BYTES: Int = 1_048_576
    const val MAX_ENTRY_BYTES: Long = 524_288_000L
    const val MAX_ENTRY_COUNT: Int = 2_000
    const val MAX_REF_LENGTH: Int = 256
    const val MAX_HEADER_BYTES: Int = 65_536
}

internal object BdbakArchiveCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }
    private val magic = byteArrayOf(
        'B'.code.toByte(),
        'D'.code.toByte(),
        'B'.code.toByte(),
        'A'.code.toByte(),
        'K'.code.toByte(),
        '1'.code.toByte()
    )

    fun build(
        header: BdbakHeader,
        manifest: BdbakManifest,
        encryptedEntries: List<BdbakEncryptedEntryPayload> = emptyList()
    ): ByteArray {
        validateHeader(header)?.let { error(it.name) }
        validateManifest(manifest)?.let { error(it.name) }
        validateEncryptedEntries(manifest, encryptedEntries)?.let { error(it.name) }
        val headerBytes = json.encodeToString(JsonObject.serializer(), header.toJsonObject())
            .toByteArray(Charsets.UTF_8)
        val manifestBytes = json.encodeToString(JsonObject.serializer(), manifest.toJsonObject())
            .toByteArray(Charsets.UTF_8)
        if (headerBytes.size > BdbakFormatLimits.MAX_HEADER_BYTES) error(BdbakFormatError.HEADER_TOO_LARGE.name)
        if (manifestBytes.size > BdbakFormatLimits.MAX_MANIFEST_BYTES) error(BdbakFormatError.MANIFEST_TOO_LARGE.name)

        val output = ByteArrayOutputStream()
        output.write(magic)
        output.writeInt(headerBytes.size)
        output.write(headerBytes)
        output.writeInt(manifestBytes.size)
        output.write(manifestBytes)
        output.writeInt(encryptedEntries.size)
        encryptedEntries.forEach { entry ->
            val refBytes = entry.ref.toByteArray(Charsets.UTF_8)
            output.writeInt(refBytes.size)
            output.write(refBytes)
            output.writeInt(entry.nonce.size)
            output.write(entry.nonce)
            output.writeInt(entry.cipherText.size)
            output.write(entry.cipherText)
        }
        val archive = output.toByteArray()
        if (archive.size.toLong() > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
            error(BdbakFormatError.ARCHIVE_TOO_LARGE.name)
        }
        return archive
    }

    fun parse(bytes: ByteArray): BdbakParseResult {
        if (bytes.size.toLong() > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
            return BdbakParseResult.Invalid(BdbakFormatError.ARCHIVE_TOO_LARGE)
        }
        if (bytes.size < magic.size + Int.SIZE_BYTES) {
            return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        }
        if (!bytes.take(magic.size).toByteArray().contentEquals(magic)) {
            return BdbakParseResult.Invalid(BdbakFormatError.BAD_MAGIC)
        }

        val cursor = Cursor(bytes, magic.size)
        val headerSize = cursor.readIntOrNull()
            ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        if (headerSize <= 0) return BdbakParseResult.Invalid(BdbakFormatError.INVALID_HEADER)
        if (headerSize > BdbakFormatLimits.MAX_HEADER_BYTES) {
            return BdbakParseResult.Invalid(BdbakFormatError.HEADER_TOO_LARGE)
        }
        val headerBytes = cursor.readBytesOrNull(headerSize)
            ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        val header = parseHeader(headerBytes.decodeToString())
            ?: return BdbakParseResult.Invalid(BdbakFormatError.INVALID_HEADER)
        validateHeader(header)?.let { return BdbakParseResult.Invalid(it) }

        val manifestSize = cursor.readIntOrNull()
            ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        if (manifestSize <= 0) return BdbakParseResult.Invalid(BdbakFormatError.INVALID_MANIFEST)
        if (manifestSize > BdbakFormatLimits.MAX_MANIFEST_BYTES) {
            return BdbakParseResult.Invalid(BdbakFormatError.MANIFEST_TOO_LARGE)
        }
        val manifestBytes = cursor.readBytesOrNull(manifestSize)
            ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        val manifest = parseManifest(manifestBytes.decodeToString())
            ?: return BdbakParseResult.Invalid(BdbakFormatError.INVALID_MANIFEST)
        validateManifest(manifest)?.let { return BdbakParseResult.Invalid(it) }
        val encryptedEntryCount = cursor.readIntOrNull()
            ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
        if (encryptedEntryCount < 0 || encryptedEntryCount > BdbakFormatLimits.MAX_ENTRY_COUNT) {
            return BdbakParseResult.Invalid(BdbakFormatError.TOO_MANY_ENTRIES)
        }
        val encryptedEntries = mutableListOf<BdbakEncryptedEntryPayload>()
        repeat(encryptedEntryCount) {
            val refSize = cursor.readIntOrNull()
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            if (refSize <= 0 || refSize > BdbakFormatLimits.MAX_REF_LENGTH) {
                return BdbakParseResult.Invalid(BdbakFormatError.REF_TOO_LONG)
            }
            val ref = cursor.readBytesOrNull(refSize)?.decodeToString()
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            val nonceSize = cursor.readIntOrNull()
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            if (nonceSize <= 0) return BdbakParseResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
            val nonce = cursor.readBytesOrNull(nonceSize)
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            val cipherTextSize = cursor.readIntOrNull()
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            if (cipherTextSize <= 0 || cipherTextSize.toLong() > BdbakFormatLimits.MAX_ENTRY_BYTES) {
                return BdbakParseResult.Invalid(BdbakFormatError.ENTRY_TOO_LARGE)
            }
            val cipherText = cursor.readBytesOrNull(cipherTextSize)
                ?: return BdbakParseResult.Invalid(BdbakFormatError.TRUNCATED)
            encryptedEntries += BdbakEncryptedEntryPayload(ref, nonce, cipherText)
        }
        validateEncryptedEntries(manifest, encryptedEntries)?.let { return BdbakParseResult.Invalid(it) }
        if (!cursor.isAtEnd()) return BdbakParseResult.Invalid(BdbakFormatError.TRAILING_BYTES)

        return BdbakParseResult.Success(
            header = header,
            manifest = manifest,
            headerAad = headerBytes,
            manifestAad = manifestBytes,
            encryptedEntries = encryptedEntries
        )
    }

    private fun validateHeader(header: BdbakHeader): BdbakFormatError? {
        if (header.formatVersion !in BDBAK_MIN_SUPPORTED_FORMAT_VERSION..BDBAK_FORMAT_VERSION) {
            return BdbakFormatError.UNSUPPORTED_VERSION
        }
        if (header.kdfAlgorithm.isBlank()) return BdbakFormatError.INVALID_HEADER
        if (header.kdfParams.version <= 0) return BdbakFormatError.INVALID_HEADER
        if (header.kdfParams.iterations <= 0) return BdbakFormatError.INVALID_HEADER
        if (header.kdfParams.saltBytes <= 0) return BdbakFormatError.INVALID_HEADER
        if (header.saltBase64.isBlank()) return BdbakFormatError.INVALID_HEADER
        if (header.archiveNonceBase64.isBlank()) return BdbakFormatError.INVALID_HEADER
        return null
    }

    private fun validateManifest(manifest: BdbakManifest): BdbakFormatError? {
        if (manifest.schemaVersion != BDBAK_MANIFEST_SCHEMA_VERSION) return BdbakFormatError.UNSUPPORTED_VERSION
        if (manifest.entries.size > BdbakFormatLimits.MAX_ENTRY_COUNT) return BdbakFormatError.TOO_MANY_ENTRIES
        manifest.entries.forEach { entry ->
            if (entry.ref.isBlank() || entry.ref.length > BdbakFormatLimits.MAX_REF_LENGTH) {
                return BdbakFormatError.REF_TOO_LONG
            }
            if (entry.byteSize < 0 || entry.byteSize > BdbakFormatLimits.MAX_ENTRY_BYTES) {
                return BdbakFormatError.ENTRY_TOO_LARGE
            }
            if (entry.kind.isBlank()) return BdbakFormatError.INVALID_MANIFEST
            entry.folderRef?.let { folderRef ->
                if (folderRef.length > BdbakFormatLimits.MAX_REF_LENGTH) return BdbakFormatError.REF_TOO_LONG
            }
        }
        return null
    }

    private fun validateEncryptedEntries(
        manifest: BdbakManifest,
        encryptedEntries: List<BdbakEncryptedEntryPayload>
    ): BdbakFormatError? {
        if (encryptedEntries.size > BdbakFormatLimits.MAX_ENTRY_COUNT) return BdbakFormatError.TOO_MANY_ENTRIES
        val manifestRefs = manifest.entries.map { it.ref }.toSet()
        if (encryptedEntries.any { it.ref !in manifestRefs }) return BdbakFormatError.INVALID_ENTRY_PAYLOAD
        if (encryptedEntries.map { it.ref }.toSet().size != encryptedEntries.size) {
            return BdbakFormatError.INVALID_ENTRY_PAYLOAD
        }
        if (encryptedEntries.map { it.nonce.toList() }.toSet().size != encryptedEntries.size) {
            return BdbakFormatError.NONCE_REUSE
        }
        encryptedEntries.forEach { entry ->
            if (entry.ref.isBlank() || entry.ref.length > BdbakFormatLimits.MAX_REF_LENGTH) {
                return BdbakFormatError.REF_TOO_LONG
            }
            if (entry.nonce.isEmpty() || entry.cipherText.isEmpty()) {
                return BdbakFormatError.INVALID_ENTRY_PAYLOAD
            }
            if (entry.cipherText.size.toLong() > BdbakFormatLimits.MAX_ENTRY_BYTES) {
                return BdbakFormatError.ENTRY_TOO_LARGE
            }
        }
        return null
    }

    private fun parseHeader(document: String): BdbakHeader? = runCatching {
        val root = json.parseToJsonElement(document).jsonObject
        val kdfParams = root["kdfParams"]?.jsonObject ?: return@runCatching null
        BdbakHeader(
            formatVersion = root.intField("formatVersion") ?: return@runCatching null,
            kdfAlgorithm = root.stringField("kdfAlgorithm") ?: return@runCatching null,
            kdfParams = BdbakKdfParams(
                version = kdfParams.intField("version") ?: return@runCatching null,
                iterations = kdfParams.intField("iterations") ?: return@runCatching null,
                saltBytes = kdfParams.intField("saltBytes") ?: return@runCatching null
            ),
            saltBase64 = root.stringField("saltBase64") ?: return@runCatching null,
            archiveNonceBase64 = root.stringField("archiveNonceBase64") ?: return@runCatching null
        )
    }.getOrNull()

    private fun parseManifest(document: String): BdbakManifest? = runCatching {
        val root = json.parseToJsonElement(document).jsonObject
        BdbakManifest(
            schemaVersion = root.intField("schemaVersion") ?: return@runCatching null,
            appVersion = root.stringField("appVersion") ?: return@runCatching null,
            createdAt = root.longField("createdAt") ?: return@runCatching null,
            entries = root["entries"]
                ?.jsonArray
                ?.mapNotNull(::parseEntry)
                ?: return@runCatching null
        )
    }.getOrNull()

    private fun parseEntry(element: JsonElement): BdbakManifestEntry? {
        val root = element.jsonObject
        return BdbakManifestEntry(
            ref = root.stringField("ref") ?: return null,
            kind = root.stringField("kind") ?: return null,
            byteSize = root.longField("byteSize") ?: return null,
            createdAt = root.longField("createdAt") ?: return null,
            folderRef = root.stringField("folderRef")
        )
    }

    private fun BdbakHeader.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "formatVersion" to JsonPrimitive(formatVersion),
                "kdfAlgorithm" to JsonPrimitive(kdfAlgorithm),
                "kdfParams" to JsonObject(
                    mapOf(
                        "version" to JsonPrimitive(kdfParams.version),
                        "iterations" to JsonPrimitive(kdfParams.iterations),
                        "saltBytes" to JsonPrimitive(kdfParams.saltBytes)
                    )
                ),
                "saltBase64" to JsonPrimitive(saltBase64),
                "archiveNonceBase64" to JsonPrimitive(archiveNonceBase64)
            )
        )

    private fun BdbakManifest.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "schemaVersion" to JsonPrimitive(schemaVersion),
                "appVersion" to JsonPrimitive(appVersion),
                "createdAt" to JsonPrimitive(createdAt),
                "entries" to JsonArray(entries.map { it.toJsonObject() })
            )
        )

    private fun BdbakManifestEntry.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "ref" to JsonPrimitive(ref),
                "kind" to JsonPrimitive(kind),
                "byteSize" to JsonPrimitive(byteSize),
                "createdAt" to JsonPrimitive(createdAt),
                "folderRef" to (folderRef?.let { JsonPrimitive(it) } ?: JsonNull)
            )
        )

    private fun JsonObject.intField(name: String): Int? =
        this[name]?.jsonPrimitive?.intOrNull

    private fun JsonObject.longField(name: String): Long? =
        this[name]?.jsonPrimitive?.longOrNull

    private fun JsonObject.stringField(name: String): String? =
        this[name]?.jsonPrimitive?.contentOrNull

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        write(ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.BIG_ENDIAN).putInt(value).array())
    }

    private class Cursor(
        private val bytes: ByteArray,
        private var offset: Int
    ) {
        fun readIntOrNull(): Int? {
            if (offset + Int.SIZE_BYTES > bytes.size) return null
            val value = ByteBuffer.wrap(bytes, offset, Int.SIZE_BYTES)
                .order(ByteOrder.BIG_ENDIAN)
                .int
            offset += Int.SIZE_BYTES
            return value
        }

        fun readBytesOrNull(size: Int): ByteArray? {
            if (size < 0 || offset + size > bytes.size) return null
            return bytes.copyOfRange(offset, offset + size).also {
                offset += size
            }
        }

        fun isAtEnd(): Boolean = offset == bytes.size
    }
}

internal data class BdbakHeader(
    val formatVersion: Int = BDBAK_FORMAT_VERSION,
    val kdfAlgorithm: String,
    val kdfParams: BdbakKdfParams,
    val saltBase64: String,
    val archiveNonceBase64: String
)

internal data class BdbakKdfParams(
    val version: Int,
    val iterations: Int,
    val saltBytes: Int
)

internal data class BdbakManifest(
    val schemaVersion: Int = BDBAK_MANIFEST_SCHEMA_VERSION,
    val appVersion: String,
    val createdAt: Long,
    val entries: List<BdbakManifestEntry>
)

internal data class BdbakManifestEntry(
    val ref: String,
    val kind: String,
    val byteSize: Long,
    val createdAt: Long,
    val folderRef: String? = null
)

internal data class BdbakEncryptedEntryPayload(
    val ref: String,
    val nonce: ByteArray,
    val cipherText: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BdbakEncryptedEntryPayload) return false
        return ref == other.ref &&
            nonce.contentEquals(other.nonce) &&
            cipherText.contentEquals(other.cipherText)
    }

    override fun hashCode(): Int {
        var result = ref.hashCode()
        result = 31 * result + nonce.contentHashCode()
        result = 31 * result + cipherText.contentHashCode()
        return result
    }
}

internal data class BdbakPlainEntry(
    val ref: String,
    val kind: String,
    val plainBytes: ByteArray,
    val createdAt: Long,
    val folderRef: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BdbakPlainEntry) return false
        return ref == other.ref &&
            kind == other.kind &&
            plainBytes.contentEquals(other.plainBytes) &&
            createdAt == other.createdAt &&
            folderRef == other.folderRef
    }

    override fun hashCode(): Int {
        var result = ref.hashCode()
        result = 31 * result + kind.hashCode()
        result = 31 * result + plainBytes.contentHashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + (folderRef?.hashCode() ?: 0)
        return result
    }
}

internal sealed interface BdbakParseResult {
    data class Success(
        val header: BdbakHeader,
        val manifest: BdbakManifest,
        val headerAad: ByteArray,
        val manifestAad: ByteArray = ByteArray(0),
        val encryptedEntries: List<BdbakEncryptedEntryPayload> = emptyList()
    ) : BdbakParseResult {
        fun aadFor(entry: BdbakManifestEntry): ByteArray =
            if (header.formatVersion >= 2) {
                headerAad + manifestAad + entry.toAadBytes()
            } else {
                headerAad
            }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return header == other.header &&
                manifest == other.manifest &&
                headerAad.contentEquals(other.headerAad) &&
                manifestAad.contentEquals(other.manifestAad) &&
                encryptedEntries == other.encryptedEntries
        }

        override fun hashCode(): Int {
            var result = header.hashCode()
            result = 31 * result + manifest.hashCode()
            result = 31 * result + headerAad.contentHashCode()
            result = 31 * result + manifestAad.contentHashCode()
            result = 31 * result + encryptedEntries.hashCode()
            return result
        }
    }

    data class Invalid(val error: BdbakFormatError) : BdbakParseResult
}

internal enum class BdbakFormatError {
    BAD_MAGIC,
    TRUNCATED,
    TRAILING_BYTES,
    ARCHIVE_TOO_LARGE,
    HEADER_TOO_LARGE,
    MANIFEST_TOO_LARGE,
    INVALID_HEADER,
    INVALID_MANIFEST,
    UNSUPPORTED_VERSION,
    TOO_MANY_ENTRIES,
    ENTRY_TOO_LARGE,
    REF_TOO_LONG,
    INVALID_ENTRY_PAYLOAD,
    NONCE_REUSE,
    DECRYPTION_FAILED
}

internal const val BDBAK_FORMAT_VERSION = 2
internal const val BDBAK_MIN_SUPPORTED_FORMAT_VERSION = 1
internal const val BDBAK_MANIFEST_SCHEMA_VERSION = 1

internal class WipeablePassword private constructor(
    private val chars: CharArray
) : AutoCloseable {
    private var closed: Boolean = false

    fun useCopy(): CharArray {
        check(!closed) { "password_closed" }
        return chars.copyOf()
    }

    fun isWiped(): Boolean = chars.all { it == '\u0000' }

    override fun close() {
        chars.fill('\u0000')
        closed = true
    }

    companion object {
        fun from(chars: CharArray): WipeablePassword =
            WipeablePassword(chars.copyOf())
    }
}

internal class BdbakEncryptedBackupCreator(
    private val random: SecureRandom = SecureRandom()
) {
    private val usedNonces = mutableSetOf<List<Byte>>()

    fun create(
        password: WipeablePassword,
        appVersion: String,
        createdAt: Long,
        entries: List<BdbakPlainEntry>,
        kdfParams: BdbakKdfParams = defaultKdfParams()
    ): ByteArray {
        val salt = randomBytes(kdfParams.saltBytes)
        val archiveNonce = randomBytes(NONCE_BYTES)
        val header = BdbakHeader(
            kdfAlgorithm = KDF_ALGORITHM,
            kdfParams = kdfParams,
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            archiveNonceBase64 = Base64.getEncoder().encodeToString(archiveNonce)
        )
        val manifest = BdbakManifest(
            appVersion = appVersion,
            createdAt = createdAt,
            entries = entries.map { entry ->
                BdbakManifestEntry(
                    ref = entry.ref,
                    kind = entry.kind,
                    byteSize = entry.plainBytes.size.toLong(),
                    createdAt = entry.createdAt,
                    folderRef = entry.folderRef
                )
            }
        )
        val keyBytes = deriveKeyBytes(password, salt, kdfParams)
        return try {
            val parsedForAad = BdbakArchiveCodec.parse(BdbakArchiveCodec.build(header, manifest)) as BdbakParseResult.Success
            val encryptedEntries = entries.map { entry ->
                val nonce = uniqueNonce()
                val manifestEntry = parsedForAad.manifest.entries.first { it.ref == entry.ref }
                BdbakEncryptedEntryPayload(
                    ref = entry.ref,
                    nonce = nonce,
                    cipherText = encryptEntry(
                        keyBytes = keyBytes,
                        nonce = nonce,
                        aad = parsedForAad.aadFor(manifestEntry),
                        plainBytes = entry.plainBytes
                    )
                )
            }
            BdbakArchiveCodec.build(header, manifest, encryptedEntries)
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decryptEntry(
        password: WipeablePassword,
        parsed: BdbakParseResult.Success,
        ref: String
    ): BdbakEntryDecryptResult {
        val entry = parsed.encryptedEntries.firstOrNull { it.ref == ref }
            ?: return BdbakEntryDecryptResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
        val manifestEntry = parsed.manifest.entries.firstOrNull { it.ref == ref }
            ?: return BdbakEntryDecryptResult.Invalid(BdbakFormatError.INVALID_ENTRY_PAYLOAD)
        val salt = runCatching { Base64.getDecoder().decode(parsed.header.saltBase64) }
            .getOrElse { return BdbakEntryDecryptResult.Invalid(BdbakFormatError.INVALID_HEADER) }
        val keyBytes = deriveKeyBytes(password, salt, parsed.header.kdfParams)
        return try {
            BdbakEntryDecryptResult.Success(
                decryptEntry(
                    keyBytes = keyBytes,
                    nonce = entry.nonce,
                    aad = parsed.aadFor(manifestEntry),
                    cipherText = entry.cipherText
                )
            )
        } catch (_: Exception) {
            BdbakEntryDecryptResult.Invalid(BdbakFormatError.DECRYPTION_FAILED)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveKeyBytes(
        password: WipeablePassword,
        salt: ByteArray,
        kdfParams: BdbakKdfParams
    ): ByteArray {
        val passwordCopy = password.useCopy()
        return try {
            val spec = PBEKeySpec(passwordCopy, salt, kdfParams.iterations, KEY_BITS)
            SecretKeyFactory.getInstance(KDF_JCA_ALGORITHM)
                .generateSecret(spec)
                .encoded
        } finally {
            passwordCopy.fill('\u0000')
        }
    }

    private fun encryptEntry(
        keyBytes: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        plainBytes: ByteArray
    ): ByteArray =
        Cipher.getInstance(AES_GCM).apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(aad)
        }.doFinal(plainBytes)

    private fun decryptEntry(
        keyBytes: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        cipherText: ByteArray
    ): ByteArray =
        Cipher.getInstance(AES_GCM).apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(aad)
        }.doFinal(cipherText)

    private fun uniqueNonce(): ByteArray {
        while (true) {
            val nonce = randomBytes(NONCE_BYTES)
            if (usedNonces.add(nonce.toList())) return nonce
        }
    }

    private fun randomBytes(size: Int): ByteArray =
        ByteArray(size).also(random::nextBytes)

    companion object {
        const val KDF_ALGORITHM = "PBKDF2_HMAC_SHA256"
        const val KDF_JCA_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val AES_GCM = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        private const val TAG_BITS = 128
        private const val NONCE_BYTES = 12

        fun defaultKdfParams(): BdbakKdfParams =
            BdbakKdfParams(
                version = 1,
                iterations = BdbakKdfCalibrator.calibratedIterations(),
                saltBytes = 16
            )
    }
}

private object BdbakKdfCalibrator {
    private const val SAMPLE_ITERATIONS = 25_000
    private const val TARGET_MILLIS = 500L
    private const val MIN_ITERATIONS = 120_000
    private const val MAX_ITERATIONS = 600_000

    private val iterations: Int by lazy {
        runCatching {
            val password = charArrayOf('b', 'e', 'a', 'm', 'd', 'o', 'c', 's')
            val salt = ByteArray(16) { index -> index.toByte() }
            val started = System.nanoTime()
            val spec = PBEKeySpec(password, salt, SAMPLE_ITERATIONS, BdbakEncryptedBackupCreator.KEY_BITS)
            try {
                SecretKeyFactory.getInstance(BdbakEncryptedBackupCreator.KDF_JCA_ALGORITHM)
                    .generateSecret(spec)
                    .encoded
                    .fill(0)
            } finally {
                spec.clearPassword()
                password.fill('\u0000')
            }
            val elapsedMillis = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(1L)
            ((SAMPLE_ITERATIONS * TARGET_MILLIS) / elapsedMillis)
                .coerceIn(MIN_ITERATIONS.toLong(), MAX_ITERATIONS.toLong())
                .toInt()
        }.getOrDefault(210_000)
    }

    fun calibratedIterations(): Int = iterations
}

private fun BdbakManifestEntry.toAadBytes(): ByteArray =
    listOf(ref, kind, byteSize.toString(), createdAt.toString(), folderRef.orEmpty())
        .joinToString(separator = "\u001F")
        .toByteArray(Charsets.UTF_8)

internal sealed interface BdbakEntryDecryptResult {
    data class Success(val plainBytes: ByteArray) : BdbakEntryDecryptResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return plainBytes.contentEquals(other.plainBytes)
        }

        override fun hashCode(): Int = plainBytes.contentHashCode()
    }

    data class Invalid(val error: BdbakFormatError) : BdbakEntryDecryptResult
}
