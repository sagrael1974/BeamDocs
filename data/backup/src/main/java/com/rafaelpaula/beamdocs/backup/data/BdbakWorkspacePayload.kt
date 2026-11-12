package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/**
 * The archive entry that carries everything the user typed.
 *
 * The `.bdbak` header and manifest are plaintext JSON — only entry payloads are AES-GCM encrypted —
 * so document titles, folder names and reminder titles cannot live in the manifest. They live here,
 * in an entry encrypted exactly like a document payload, and the manifest stays technical: refs,
 * kinds, byte sizes, timestamps.
 */
internal const val BDBAK_WORKSPACE_ENTRY_REF = "workspace_metadata"
internal const val BDBAK_WORKSPACE_ENTRY_KIND = "workspace_v1"
/** v3 (format v4, BK2a) adds DQ10 group A to every document record and is decoded strictly. */
internal const val BDBAK_WORKSPACE_PAYLOAD_VERSION = 3

/** Archives v1/v2 carry workspace payload v1, which has no editable revisions. */
internal const val BDBAK_WORKSPACE_MIN_PAYLOAD_VERSION = 1

/**
 * Workspace metadata is only trusted from `formatVersion >= 2`, where the entry AAD binds the full
 * manifest bytes. A v1 manifest is not covered by the AAD and can be edited without breaking
 * decryption, so a v1 archive is always restored as PDFs only.
 */
internal const val BDBAK_WORKSPACE_MIN_FORMAT_VERSION = 2

internal data class BdbakWorkspacePayload(
    val version: Int = BDBAK_WORKSPACE_PAYLOAD_VERSION,
    val folders: List<BdbakWorkspaceFolder> = emptyList(),
    val documents: List<BdbakWorkspaceDocument> = emptyList(),
    val reminders: List<BdbakWorkspaceReminder> = emptyList(),
    /** DQ10 group B (BK2b); payload v3 only, empty for an archive that carries none. */
    val learning: BdbakWorkspaceLearning = BdbakWorkspaceLearning(),
    /** DQ10 group C (BK2c); payload v3 only, present only when the user opted in for this backup. */
    val savedSignature: BdbakSavedSignaturePng? = null
)

/**
 * [ref] is assigned by the archive writer and is stable only inside one archive. Folder ids are not
 * reused, because they mean nothing on the device the archive is restored to.
 */
internal data class BdbakWorkspaceFolder(
    val ref: String,
    val name: String,
    val isPinned: Boolean,
    val createdAt: Long
)

internal data class BdbakWorkspaceDocument(
    val ref: String,
    val title: String,
    val createdAt: Long,
    val pageCount: Int,
    val fileSizeBytes: Long?,
    val folderRef: String?,
    val isFavorite: Boolean,
    /** Present only for an edited document; [ref] is then its current PDF entry. */
    val revision: BdbakWorkspaceRevision? = null,
    /** DQ10 group A; present in payload v3 and later, absent before. */
    val origin: BdbakDocumentOrigin? = null
)

/**
 * The archived binding of an edited document: its revision and the entry refs of its source PDF,
 * elements payload and signature snapshot. The refs are the artifact refs the payload was bound to,
 * so a restore can verify the payload against the entries before minting new ones.
 */
internal data class BdbakWorkspaceRevision(
    val revision: Long,
    val sourceRef: String,
    val elementsRef: String,
    val signatureRef: String?
)

/**
 * Reminder ids are deliberately absent: restore generates fresh ones, because the archived id is a
 * WorkManager unique name that can collide with a reminder already present in the target library.
 */
internal data class BdbakWorkspaceReminder(
    val documentRef: String,
    val title: String,
    val dueDate: String,
    /**
     * Local `HH:mm`, absent for the default 09:00. Optional on purpose: the archive format stays
     * at version 1, so an archive written before this field existed still restores.
     */
    val reminderTime: String?,
    val reminderOption: String,
    val source: String,
    val createdAt: Long,
    val updatedAt: Long
)

internal object BdbakWorkspacePayloadCodec {
    private val json = Json { prettyPrint = false }
    private const val SAVED_SIGNATURE_FIELD = "savedSignature"

    /** Base64 of [BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES], padded: four characters per three bytes. */
    private const val MAX_SAVED_SIGNATURE_BASE64_CHARS = (BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES + 2) / 3 * 4

    fun encode(payload: BdbakWorkspacePayload): ByteArray =
        json.encodeToString(JsonObject.serializer(), payload.toJsonObject())
            .toByteArray(Charsets.UTF_8)

    /**
     * Returns `null` for anything this version cannot read. In a v2 archive a workspace entry that
     * fails to parse degrades the restore to PDFs only — the same fallback as an archive written
     * before the entry existed. A v3 archive requires it, so there the restore fails instead. A
     * malformed revision fails the whole payload: dropping it would flatten an edited document.
     *
     * Payload v3 (BK2a) is strict: a folder, document or reminder record that does not parse, or a
     * document without its complete group A, fails the whole payload instead of being dropped.
     * Fields a later payload v3 adds are ignored. Its `learning` section (BK2b) is optional - an
     * archive from a BK2a build has none - but strict when present (`BdbakWorkspaceLearningJson`).
     * So is `savedSignature` (BK2c): absent or `null` means none; otherwise it must be base64 of PNG
     * bytes that pass [BdbakSavedSignatureShape]. That the image decodes is checked by the planner.
     */
    fun decode(bytes: ByteArray): BdbakWorkspacePayload? = runCatching {
        val root = json.parseToJsonElement(bytes.decodeToString()).jsonObject
        val version = root.intField("version") ?: return@runCatching null
        if (version !in BDBAK_WORKSPACE_MIN_PAYLOAD_VERSION..BDBAK_WORKSPACE_PAYLOAD_VERSION) return@runCatching null
        val strict = version >= BDBAK_DOCUMENT_ORIGIN_MIN_PAYLOAD_VERSION
        val folders = root.records("folders", strict, ::parseFolder)
        BdbakWorkspacePayload(
            version = version,
            folders = folders,
            documents = root.records("documents", strict) { parseDocument(it, strict) },
            reminders = root.records("reminders", strict, ::parseReminder),
            learning = if (strict) {
                BdbakWorkspaceLearningJson.decode(root[BdbakWorkspaceLearningJson.FIELD], folders.map { it.ref }.toSet())
            } else {
                BdbakWorkspaceLearning()
            },
            savedSignature = if (strict) decodeSavedSignature(root[SAVED_SIGNATURE_FIELD]) else null
        )
    }.getOrNull()

    private fun decodeSavedSignature(element: JsonElement?): BdbakSavedSignaturePng? {
        if (element == null || element is JsonNull) return null
        val primitive = element as? JsonPrimitive
        require(primitive != null && primitive.isString)
        val text = primitive.content
        require(text.length <= MAX_SAVED_SIGNATURE_BASE64_CHARS)
        val png = Base64.getDecoder().decode(text)
        if (!BdbakSavedSignatureShape.accepts(png)) {
            png.fill(0)
            throw IllegalArgumentException("saved_signature_shape")
        }
        return BdbakSavedSignaturePng(png)
    }

    private fun <T : Any> JsonObject.records(name: String, strict: Boolean, parse: (JsonElement) -> T?): List<T> =
        arrayField(name).let { records ->
            if (strict) records.map { requireNotNull(parse(it)) } else records.mapNotNull(parse)
        }

    private fun parseFolder(element: JsonElement): BdbakWorkspaceFolder? {
        val root = element as? JsonObject ?: return null
        return BdbakWorkspaceFolder(
            ref = root.stringField("ref")?.takeIf { it.isNotBlank() } ?: return null,
            name = root.stringField("name") ?: return null,
            isPinned = root.booleanField("isPinned") ?: false,
            createdAt = root.longField("createdAt") ?: return null
        )
    }

    private fun parseDocument(element: JsonElement, strict: Boolean): BdbakWorkspaceDocument? {
        val root = element as? JsonObject ?: return null
        return BdbakWorkspaceDocument(
            ref = root.stringField("ref")?.takeIf { it.isNotBlank() } ?: return null,
            title = root.stringField("title") ?: return null,
            createdAt = root.longField("createdAt") ?: return null,
            pageCount = root.intField("pageCount") ?: return null,
            fileSizeBytes = root.longField("fileSizeBytes"),
            folderRef = root.stringField("folderRef"),
            isFavorite = root.booleanField("isFavorite") ?: false,
            revision = root["revision"]?.takeIf { it !is JsonNull }?.let { parseRevision(it) },
            origin = if (strict) BdbakDocumentOriginJson.decode(root) else null
        )
    }

    private fun parseRevision(element: JsonElement): BdbakWorkspaceRevision {
        val root = element.jsonObject
        return BdbakWorkspaceRevision(
            revision = requireNotNull(root.longField("revision")?.takeIf { it > 0 }),
            sourceRef = requireNotNull(root.stringField("sourceRef")?.takeIf { it.isNotBlank() }),
            elementsRef = requireNotNull(root.stringField("elementsRef")?.takeIf { it.isNotBlank() }),
            signatureRef = root.stringField("signatureRef")?.also { require(it.isNotBlank()) }
        )
    }

    private fun parseReminder(element: JsonElement): BdbakWorkspaceReminder? {
        val root = element as? JsonObject ?: return null
        return BdbakWorkspaceReminder(
            documentRef = root.stringField("documentRef")?.takeIf { it.isNotBlank() } ?: return null,
            title = root.stringField("title") ?: return null,
            dueDate = root.stringField("dueDate")?.takeIf { it.isNotBlank() } ?: return null,
            reminderTime = ReminderSchedulePolicy.timeForArchive(root.stringField("reminderTime")),
            reminderOption = root.stringField("reminderOption") ?: return null,
            source = root.stringField("source") ?: return null,
            createdAt = root.longField("createdAt") ?: return null,
            updatedAt = root.longField("updatedAt") ?: return null
        )
    }

    private fun BdbakWorkspacePayload.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "version" to JsonPrimitive(version),
                "folders" to JsonArray(folders.map { it.toJsonObject() }),
                "documents" to JsonArray(documents.map { it.toJsonObject() }),
                "reminders" to JsonArray(reminders.map { it.toJsonObject() }),
                BdbakWorkspaceLearningJson.FIELD to BdbakWorkspaceLearningJson.encode(learning)
            ) + savedSignature?.let { mapOf(SAVED_SIGNATURE_FIELD to JsonPrimitive(Base64.getEncoder().encodeToString(it.bytes))) }.orEmpty()
        )

    private fun BdbakWorkspaceFolder.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "ref" to JsonPrimitive(ref),
                "name" to JsonPrimitive(name),
                "isPinned" to JsonPrimitive(isPinned),
                "createdAt" to JsonPrimitive(createdAt)
            )
        )

    private fun BdbakWorkspaceDocument.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "ref" to JsonPrimitive(ref),
                "title" to JsonPrimitive(title),
                "createdAt" to JsonPrimitive(createdAt),
                "pageCount" to JsonPrimitive(pageCount),
                "fileSizeBytes" to (fileSizeBytes?.let { JsonPrimitive(it) } ?: JsonNull),
                "folderRef" to (folderRef?.let { JsonPrimitive(it) } ?: JsonNull),
                "isFavorite" to JsonPrimitive(isFavorite),
                "revision" to (revision?.toJsonObject() ?: JsonNull)
            ) + origin?.let(BdbakDocumentOriginJson::encode).orEmpty()
        )

    private fun BdbakWorkspaceRevision.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "revision" to JsonPrimitive(revision),
                "sourceRef" to JsonPrimitive(sourceRef),
                "elementsRef" to JsonPrimitive(elementsRef),
                "signatureRef" to (signatureRef?.let { JsonPrimitive(it) } ?: JsonNull)
            )
        )

    private fun BdbakWorkspaceReminder.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "documentRef" to JsonPrimitive(documentRef),
                "title" to JsonPrimitive(title),
                "dueDate" to JsonPrimitive(dueDate),
                "reminderTime" to (reminderTime?.let { JsonPrimitive(it) } ?: JsonNull),
                "reminderOption" to JsonPrimitive(reminderOption),
                "source" to JsonPrimitive(source),
                "createdAt" to JsonPrimitive(createdAt),
                "updatedAt" to JsonPrimitive(updatedAt)
            )
        )

    private fun JsonObject.arrayField(name: String): List<JsonElement> =
        this[name]?.takeIf { it !is JsonNull }?.jsonArray ?: emptyList()

    private fun JsonObject.intField(name: String): Int? = this[name]?.jsonPrimitive?.intOrNull

    private fun JsonObject.longField(name: String): Long? = this[name]?.jsonPrimitive?.longOrNull

    private fun JsonObject.booleanField(name: String): Boolean? =
        this[name]?.jsonPrimitive?.booleanOrNull

    private fun JsonObject.stringField(name: String): String? =
        this[name]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull
}
