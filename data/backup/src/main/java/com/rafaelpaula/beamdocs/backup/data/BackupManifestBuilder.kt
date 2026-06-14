package com.rafaelpaula.beamdocs.backup.data

internal object BackupManifestBuilder {
    fun build(snapshot: BackupSnapshot, documents: List<BackupManifestDocument>): String {
        val documentItems = documents.joinToString(separator = ",\n") { it.toManifestJson() }
        return """
        {
          "schemaVersion": $BACKUP_SCHEMA_VERSION,
          "appVersion": ${snapshot.appVersion.toJsonString()},
          "backupSessionId": ${snapshot.sessionId.toJsonString()},
          "backupType": ${snapshot.backupType.toJsonString()},
          "createdAt": ${snapshot.createdAt},
          "documents": [
        $documentItems
          ]
        }
        """.trimIndent()
    }
}

internal fun BackupManifestDocument.toManifestJson(): String =
    """
    {
      "documentId": $documentId,
      "folderId": ${folderId?.toString() ?: "null"},
      "folderName": ${folderName.toJsonStringOrNull()},
      "relativePath": ${relativePath.toJsonString()},
      "backupFileName": ${backupFileName.toJsonString()},
      "mimeType": ${mimeType.toJsonString()},
      "byteSize": $byteSize,
      "createdAt": $createdAt,
      "backedUpAt": $backedUpAt
    }""".trimIndent()

internal fun String?.toJsonStringOrNull(): String =
    this?.toJsonString() ?: "null"

internal fun String.toJsonString(): String =
    buildString {
        append('"')
        this@toJsonString.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20) {
                        append("\\u")
                        append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
        append('"')
    }
