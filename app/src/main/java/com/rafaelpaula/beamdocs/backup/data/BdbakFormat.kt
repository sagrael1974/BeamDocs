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

    fun build(header: BdbakHeader, manifest: BdbakManifest): ByteArray {
        validateHeader(header)?.let { error(it.name) }
        validateManifest(manifest)?.let { error(it.name) }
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
        if (!cursor.isAtEnd()) return BdbakParseResult.Invalid(BdbakFormatError.TRAILING_BYTES)
        val manifest = parseManifest(manifestBytes.decodeToString())
            ?: return BdbakParseResult.Invalid(BdbakFormatError.INVALID_MANIFEST)
        validateManifest(manifest)?.let { return BdbakParseResult.Invalid(it) }

        return BdbakParseResult.Success(
            header = header,
            manifest = manifest,
            headerAad = headerBytes
        )
    }

    private fun validateHeader(header: BdbakHeader): BdbakFormatError? {
        if (header.formatVersion != BDBAK_FORMAT_VERSION) return BdbakFormatError.UNSUPPORTED_VERSION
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

internal sealed interface BdbakParseResult {
    data class Success(
        val header: BdbakHeader,
        val manifest: BdbakManifest,
        val headerAad: ByteArray
    ) : BdbakParseResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return header == other.header &&
                manifest == other.manifest &&
                headerAad.contentEquals(other.headerAad)
        }

        override fun hashCode(): Int {
            var result = header.hashCode()
            result = 31 * result + manifest.hashCode()
            result = 31 * result + headerAad.contentHashCode()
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
    REF_TOO_LONG
}

internal const val BDBAK_FORMAT_VERSION = 1
internal const val BDBAK_MANIFEST_SCHEMA_VERSION = 1
