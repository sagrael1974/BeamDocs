package com.rafaelpaula.beamdocs.backup.data

internal object ManualBackupManifestCodec {
    fun parse(json: String): ManualBackupManifest? = runCatching {
        val schemaVersion = json.longField("schemaVersion")?.toInt()
            ?: return@runCatching null
        if (schemaVersion != BACKUP_SCHEMA_VERSION) return@runCatching null
        val backupType = json.stringField("backupType") ?: return@runCatching null
        if (backupType != "manual") return@runCatching null
        val sessionId = json.stringField("backupSessionId") ?: return@runCatching null
        val appVersion = json.stringField("appVersion") ?: return@runCatching null
        val createdAt = json.longField("createdAt") ?: return@runCatching null
        ManualBackupManifest(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            sessionId = sessionId,
            createdAt = createdAt,
            documents = parseEntries(json)
        )
    }.getOrNull()

    private fun parseEntries(json: String): List<BackupManifestDocument> {
        val arrayBody = Regex(
            """"documents"\s*:\s*\[(.*)]""",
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

internal data class ManualBackupManifest(
    val schemaVersion: Int,
    val appVersion: String,
    val sessionId: String,
    val createdAt: Long,
    val documents: List<BackupManifestDocument>
)
