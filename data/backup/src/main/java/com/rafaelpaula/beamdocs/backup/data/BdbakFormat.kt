package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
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

    /**
     * Entries besides the workspace payload that fit in one archive. [MAX_ENTRY_COUNT] bounds *all*
     * entries and the workspace payload takes one slot. An edited document needs up to four entries,
     * so this bounds entries, not documents. The parser limit is not raised for a product reason —
     * it exists to bound parser work.
     */
    const val MAX_DOCUMENT_ENTRY_COUNT: Int = MAX_ENTRY_COUNT - 1
    const val MAX_REF_LENGTH: Int = 256
    const val MAX_HEADER_BYTES: Int = 65_536

    /**
     * The decrypted workspace entry is held in memory on restore, never staged to disk (BK2c), so
     * it has its own bound far below [MAX_ENTRY_BYTES]. Export refuses a payload above it; restore
     * refuses an entry that declares more. Room for [MAX_SAVED_SIGNATURE_BYTES] as base64 plus the
     * titles, folders, reminders and learning rules of a full library.
     */
    const val MAX_WORKSPACE_ENTRY_BYTES: Int = 16 * 1024 * 1024

    /**
     * DQ10 group C (BK2c): the one cap for the saved signature's PNG bytes. Export includes only a
     * signature within it and restore accepts exactly that, so restore takes everything export can
     * write. A saved signature is at most a 1800 px trimmed image or a 1600 px drawing.
     */
    const val MAX_SAVED_SIGNATURE_BYTES: Int = 4 * 1024 * 1024

    /** Each side of the saved signature, checked from the PNG header by export and restore alike. */
    const val MAX_SAVED_SIGNATURE_SIDE_PX: Int = 4096

    /**
     * Accepted PBKDF2 work factor. Matches the calibrator's band, which every shipped version
     * coerces its iteration count into. Without an upper bound a crafted header can demand
     * `Int.MAX_VALUE` iterations and hang the app before a single byte is decrypted.
     */
    const val MIN_KDF_ITERATIONS: Int = 120_000
    const val MAX_KDF_ITERATIONS: Int = 600_000
    const val MIN_SALT_BYTES: Int = 16
    const val MAX_SALT_BYTES: Int = 64
    const val ARCHIVE_NONCE_BYTES: Int = 12
    const val SUPPORTED_KDF_PARAMS_VERSION: Int = 1
}

internal object BdbakArchiveCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }
    /**
     * In-memory convenience over [BdbakArchiveStreamWriter]. Production backups stream instead —
     * see `RunEncryptedBackupUseCase` — but small archives (tests, fixtures) are cheaper to build
     * in one shot, and both paths share the same framing and validation.
     */
    fun build(
        header: BdbakHeader,
        manifest: BdbakManifest,
        encryptedEntries: List<BdbakEncryptedEntryPayload> = emptyList()
    ): ByteArray {
        validateEncryptedEntries(manifest, encryptedEntries)?.let { error(it.name) }
        val head = when (val encoded = encodeHead(header, manifest)) {
            is BdbakEncodeHeadResult.Success -> encoded.head
            is BdbakEncodeHeadResult.Invalid -> error(encoded.error.name)
        }
        val output = ByteArrayOutputStream()
        val writer = BdbakArchiveStreamWriter(output)
        writer.writeHead(head, encryptedEntries.size)
        encryptedEntries.forEach { entry ->
            writer.writeEntry(entry.ref, entry.nonce, entry.cipherText)
        }
        val archive = output.toByteArray()
        if (archive.size.toLong() > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
            error(BdbakFormatError.ARCHIVE_TOO_LARGE.name)
        }
        return archive
    }

    /** Serializes and size-checks the head so a streaming writer can emit it before any entry. */
    fun encodeHead(header: BdbakHeader, manifest: BdbakManifest): BdbakEncodeHeadResult {
        validateHeader(header)?.let { return BdbakEncodeHeadResult.Invalid(it) }
        validateManifest(manifest)?.let { return BdbakEncodeHeadResult.Invalid(it) }
        val headerBytes = json.encodeToString(JsonObject.serializer(), header.toJsonObject())
            .toByteArray(Charsets.UTF_8)
        val manifestBytes = json.encodeToString(JsonObject.serializer(), manifest.toJsonObject())
            .toByteArray(Charsets.UTF_8)
        if (headerBytes.size > BdbakFormatLimits.MAX_HEADER_BYTES) {
            return BdbakEncodeHeadResult.Invalid(BdbakFormatError.HEADER_TOO_LARGE)
        }
        if (manifestBytes.size > BdbakFormatLimits.MAX_MANIFEST_BYTES) {
            return BdbakEncodeHeadResult.Invalid(BdbakFormatError.MANIFEST_TOO_LARGE)
        }
        return BdbakEncodeHeadResult.Success(BdbakEncodedHead(headerBytes, manifestBytes))
    }

    /**
     * In-memory convenience over [BdbakArchiveStreamReader]. Restore streams instead, so it never
     * holds more than one entry at a time.
     */
    fun parse(bytes: ByteArray): BdbakParseResult {
        if (bytes.size.toLong() > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
            return BdbakParseResult.Invalid(BdbakFormatError.ARCHIVE_TOO_LARGE)
        }
        val reader = BdbakArchiveStreamReader(ByteArrayInputStream(bytes))
        val head = when (val result = reader.readHead()) {
            is BdbakHeadReadResult.Success -> result.head
            is BdbakHeadReadResult.Invalid -> return BdbakParseResult.Invalid(result.error)
        }
        val encryptedEntries = mutableListOf<BdbakEncryptedEntryPayload>()
        while (true) {
            when (val result = reader.readNextEntry()) {
                is BdbakEntryReadResult.Success -> encryptedEntries += result.entry
                is BdbakEntryReadResult.Invalid -> return BdbakParseResult.Invalid(result.error)
                BdbakEntryReadResult.End -> break
            }
        }
        validateEncryptedEntries(head.manifest, encryptedEntries)?.let { return BdbakParseResult.Invalid(it) }

        return BdbakParseResult.Success(
            header = head.header,
            manifest = head.manifest,
            headerAad = head.headerAad,
            manifestAad = head.manifestAad,
            encryptedEntries = encryptedEntries
        )
    }

    /**
     * Rejects a crafted crypto header before any key derivation happens. Every field the KDF and
     * the GCM layer consume is bounded here — an unbounded iteration count alone is enough to hang
     * the app without decrypting a single byte.
     */
    fun validateHeader(header: BdbakHeader): BdbakFormatError? {
        if (header.formatVersion !in BDBAK_MIN_SUPPORTED_FORMAT_VERSION..BDBAK_FORMAT_VERSION) {
            return BdbakFormatError.UNSUPPORTED_VERSION
        }
        if (header.kdfAlgorithm != BdbakEncryptedBackupCreator.KDF_ALGORITHM) {
            return BdbakFormatError.INVALID_HEADER
        }
        if (header.kdfParams.version != BdbakFormatLimits.SUPPORTED_KDF_PARAMS_VERSION) {
            return BdbakFormatError.UNSUPPORTED_VERSION
        }
        if (header.kdfParams.iterations !in
            BdbakFormatLimits.MIN_KDF_ITERATIONS..BdbakFormatLimits.MAX_KDF_ITERATIONS
        ) {
            return BdbakFormatError.INVALID_HEADER
        }
        if (header.kdfParams.saltBytes !in
            BdbakFormatLimits.MIN_SALT_BYTES..BdbakFormatLimits.MAX_SALT_BYTES
        ) {
            return BdbakFormatError.INVALID_HEADER
        }
        val salt = decodeBase64OrNull(header.saltBase64) ?: return BdbakFormatError.INVALID_HEADER
        if (salt.size != header.kdfParams.saltBytes) return BdbakFormatError.INVALID_HEADER
        val archiveNonce = decodeBase64OrNull(header.archiveNonceBase64)
            ?: return BdbakFormatError.INVALID_HEADER
        if (archiveNonce.size != BdbakFormatLimits.ARCHIVE_NONCE_BYTES) {
            return BdbakFormatError.INVALID_HEADER
        }
        return null
    }

    private fun decodeBase64OrNull(value: String): ByteArray? {
        if (value.isBlank()) return null
        return runCatching { Base64.getDecoder().decode(value) }.getOrNull()
    }

    fun validateManifest(manifest: BdbakManifest): BdbakFormatError? {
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

    fun parseHeaderJson(document: String): BdbakHeader? = runCatching {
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

    fun parseManifestJson(document: String): BdbakManifest? = runCatching {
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

}

internal sealed interface BdbakEncodeHeadResult {
    data class Success(val head: BdbakEncodedHead) : BdbakEncodeHeadResult
    data class Invalid(val error: BdbakFormatError) : BdbakEncodeHeadResult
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
            bdbakAadFor(
                formatVersion = header.formatVersion,
                headerAad = headerAad,
                manifestAad = manifestAad,
                entry = entry
            )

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

/**
 * v3 adds editable revisions (source, elements, signature entries) and requires workspace v2.
 * v4 (BK2a) requires workspace v3, which carries DQ10 group A per document; an older reader refuses
 * v4 as an unsupported version before anything is decrypted or written.
 */
internal const val BDBAK_FORMAT_VERSION = 4
internal const val BDBAK_MIN_SUPPORTED_FORMAT_VERSION = 1
internal const val BDBAK_MANIFEST_SCHEMA_VERSION = 1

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

internal fun BdbakManifestEntry.toAadBytes(): ByteArray =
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
