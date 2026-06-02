package com.rafaelpaula.beamdocs.backup.data

internal object BackupManifestBuilder {
    fun build(snapshot: BackupSnapshot, documents: List<BackupManifestDocument>): String {
        val documentItems = documents.joinToString(separator = ",\n") { document ->
            """
            {
              "documentId": ${document.documentId},
              "folderId": ${document.folderId?.toString() ?: "null"},
              "folderName": ${document.folderName.toJsonStringOrNull()},
              "relativePath": ${document.relativePath.toJsonString()},
              "backupFileName": ${document.backupFileName.toJsonString()},
              "mimeType": ${document.mimeType.toJsonString()},
              "byteSize": ${document.byteSize},
              "createdAt": ${document.createdAt},
              "backedUpAt": ${document.backedUpAt}
            }""".trimIndent()
        }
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

    private fun String?.toJsonStringOrNull(): String =
        this?.toJsonString() ?: "null"

    private fun String.toJsonString(): String =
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
}
