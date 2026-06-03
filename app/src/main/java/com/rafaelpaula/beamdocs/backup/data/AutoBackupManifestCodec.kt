package com.rafaelpaula.beamdocs.backup.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

internal object AutoBackupManifestCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun empty(appVersion: String, month: String, nowMillis: Long): AutoBackupManifest =
        AutoBackupManifest(
            appVersion = appVersion,
            month = month,
            createdAt = nowMillis,
            updatedAt = nowMillis,
            latestRestorableEntries = emptyList()
        )

    fun merge(
        current: AutoBackupManifest?,
        appVersion: String,
        month: String,
        document: BackupManifestDocument,
        nowMillis: Long
    ): AutoBackupManifest {
        val base = current?.takeIf { it.month == month }
            ?: empty(appVersion = appVersion, month = month, nowMillis = nowMillis)
        val entries = base.latestRestorableEntries
            .filterNot { it.documentId == document.documentId } + document
        return base.copy(
            appVersion = appVersion,
            updatedAt = nowMillis,
            latestRestorableEntries = entries.sortedBy { it.documentId }
        )
    }

    fun build(manifest: AutoBackupManifest): String =
        json.encodeToString(JsonObject.serializer(), manifest.toJsonObject())

    fun validate(jsonDocument: String): Result<JsonElement> =
        runCatching { json.parseToJsonElement(jsonDocument) }

    fun parse(jsonDocument: String): AutoBackupManifest? = runCatching {
        val root = json.parseToJsonElement(jsonDocument).jsonObject
        val schemaVersion = root.longField("schemaVersion")?.toInt()
            ?: return@runCatching null
        if (schemaVersion != BACKUP_SCHEMA_VERSION) return@runCatching null
        val backupType = root.stringField("backupType") ?: return@runCatching null
        if (backupType != "auto") return@runCatching null
        val appVersion = root.stringField("appVersion") ?: return@runCatching null
        val month = root.stringField("month") ?: return@runCatching null
        val createdAt = root.longField("createdAt") ?: return@runCatching null
        val updatedAt = root.longField("updatedAt") ?: return@runCatching null
        AutoBackupManifest(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            month = month,
            createdAt = createdAt,
            updatedAt = updatedAt,
            latestRestorableEntries = root["latestRestorableEntries"]
                ?.jsonArray
                ?.mapNotNull(::parseEntry)
                .orEmpty()
        )
    }.getOrNull()

    fun latestValid(jsonDocuments: List<String>): AutoBackupManifest? =
        jsonDocuments
            .mapNotNull(::parse)
            .maxByOrNull { it.updatedAt }

    private fun AutoBackupManifest.toJsonObject(): JsonObject =
        JsonObject(
            mapOf(
                "schemaVersion" to JsonPrimitive(schemaVersion),
                "appVersion" to JsonPrimitive(appVersion),
                "backupType" to JsonPrimitive("auto"),
                "month" to JsonPrimitive(month),
                "createdAt" to JsonPrimitive(createdAt),
                "updatedAt" to JsonPrimitive(updatedAt),
                "latestRestorableEntries" to JsonArray(
                    latestRestorableEntries.map { document -> document.toJsonEntryObject() }
                )
            )
        )

    private fun BackupManifestDocument.toJsonEntryObject(): JsonObject =
        JsonObject(
            mapOf(
                "documentId" to JsonPrimitive(documentId),
                "folderId" to (folderId?.let { JsonPrimitive(it) } ?: JsonNull),
                "folderName" to (folderName?.let { JsonPrimitive(it) } ?: JsonNull),
                "relativePath" to JsonPrimitive(relativePath),
                "backupFileName" to JsonPrimitive(backupFileName),
                "mimeType" to JsonPrimitive(mimeType),
                "byteSize" to JsonPrimitive(byteSize),
                "createdAt" to JsonPrimitive(createdAt),
                "backedUpAt" to JsonPrimitive(backedUpAt)
            )
        )

    private fun parseEntry(element: JsonElement): BackupManifestDocument? {
        val jsonObject = element.jsonObject
        val documentId = jsonObject.longField("documentId") ?: return null
        val folderId = jsonObject.longField("folderId")
        val folderName = jsonObject.stringField("folderName")
        val relativePath = jsonObject.stringField("relativePath") ?: return null
        val backupFileName = jsonObject.stringField("backupFileName") ?: return null
        val mimeType = jsonObject.stringField("mimeType") ?: return null
        val byteSize = jsonObject.longField("byteSize") ?: return null
        val createdAt = jsonObject.longField("createdAt") ?: return null
        val backedUpAt = jsonObject.longField("backedUpAt") ?: return null
        return BackupManifestDocument(
            documentId = documentId,
            folderId = folderId,
            folderName = folderName,
            relativePath = relativePath,
            backupFileName = backupFileName,
            mimeType = mimeType,
            byteSize = byteSize,
            createdAt = createdAt,
            backedUpAt = backedUpAt
        )
    }

    private fun JsonObject.longField(name: String): Long? =
        this[name]?.jsonPrimitive?.longOrNull

    private fun JsonObject.stringField(name: String): String? =
        this[name]?.jsonPrimitive?.contentOrNull
}
