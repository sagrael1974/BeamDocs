package com.rafaelpaula.beamdocs.backup.data

internal object AutoBackupManifestCodec {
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

    fun build(manifest: AutoBackupManifest): String {
        val entries = manifest.latestRestorableEntries.joinToString(separator = ",\n") { it.toManifestJson() }
        return """
        {
          "schemaVersion": ${manifest.schemaVersion},
          "appVersion": ${manifest.appVersion.toJsonString()},
          "backupType": "auto",
          "month": ${manifest.month.toJsonString()},
          "createdAt": ${manifest.createdAt},
          "updatedAt": ${manifest.updatedAt},
          "latestRestorableEntries": [
        $entries
          ]
        }
        """.trimIndent()
    }

    fun parse(json: String): AutoBackupManifest? = runCatching {
        val schemaVersion = json.longField("schemaVersion")?.toInt()
            ?: return@runCatching null
        if (schemaVersion != BACKUP_SCHEMA_VERSION) return@runCatching null
        val backupType = json.stringField("backupType") ?: return@runCatching null
        if (backupType != "auto") return@runCatching null
        val appVersion = json.stringField("appVersion") ?: return@runCatching null
        val month = json.stringField("month") ?: return@runCatching null
        val createdAt = json.longField("createdAt") ?: return@runCatching null
        val updatedAt = json.longField("updatedAt") ?: return@runCatching null
        AutoBackupManifest(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            month = month,
            createdAt = createdAt,
            updatedAt = updatedAt,
            latestRestorableEntries = parseEntries(json)
        )
    }.getOrNull()

    fun latestValid(jsonDocuments: List<String>): AutoBackupManifest? =
        jsonDocuments
            .mapNotNull(::parse)
            .maxByOrNull { it.updatedAt }

    private fun parseEntries(json: String): List<BackupManifestDocument> {
        val arrayBody = Regex(
            """"latestRestorableEntries"\s*:\s*\[(.*)]""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        ).find(json)?.groupValues?.get(1) ?: return emptyList()
        return Regex("""\{[^{}]*}""", setOf(RegexOption.DOT_MATCHES_ALL))
            .findAll(arrayBody)
            .mapNotNull { match -> parseEntry(match.value) }
            .toList()
    }

    private fun parseEntry(json: String): BackupManifestDocument? {
        val documentId = json.longField("documentId") ?: return null
        val folderId = json.longField("folderId")
        val folderName = json.stringField("folderName")
        val relativePath = json.stringField("relativePath") ?: return null
        val backupFileName = json.stringField("backupFileName") ?: return null
        val mimeType = json.stringField("mimeType") ?: return null
        val byteSize = json.longField("byteSize") ?: return null
        val createdAt = json.longField("createdAt") ?: return null
        val backedUpAt = json.longField("backedUpAt") ?: return null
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

    private fun String.longField(name: String): Long? =
        Regex(""""$name"\s*:\s*(-?\d+|null)""")
            .find(this)
            ?.groupValues
            ?.get(1)
            ?.takeUnless { it == "null" }
            ?.toLongOrNull()

    private fun String.stringField(name: String): String? {
        val encoded = Regex(""""$name"\s*:\s*("(?:\\.|[^"\\])*"|null)""")
            .find(this)
            ?.groupValues
            ?.get(1)
            ?: return null
        if (encoded == "null") return null
        return decodeJsonString(encoded)
    }

    private fun decodeJsonString(encoded: String): String? {
        if (encoded.length < 2 || encoded.first() != '"' || encoded.last() != '"') return null
        val body = encoded.substring(1, encoded.lastIndex)
        val result = StringBuilder()
        var index = 0
        while (index < body.length) {
            val char = body[index]
            if (char != '\\') {
                result.append(char)
                index += 1
                continue
            }
            if (index + 1 >= body.length) return null
            when (val escaped = body[index + 1]) {
                '\\' -> result.append('\\')
                '"' -> result.append('"')
                'b' -> result.append('\b')
                'f' -> result.append('\u000C')
                'n' -> result.append('\n')
                'r' -> result.append('\r')
                't' -> result.append('\t')
                'u' -> {
                    val hexStart = index + 2
                    val hexEnd = hexStart + 4
                    if (hexEnd > body.length) return null
                    val code = body.substring(hexStart, hexEnd).toIntOrNull(16) ?: return null
                    result.append(code.toChar())
                    index += 4
                }
                else -> return null
            }
            index += 2
        }
        return result.toString()
    }
}
