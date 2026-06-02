package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

internal class AutoBackupManifestReader(
    private val contentResolver: ContentResolver
) {
    fun readLatest(monthDir: Uri, month: String): AutoBackupManifest? {
        val manifestJsonDocuments = listManifestFiles(monthDir, month)
            .mapNotNull(::readText)
        return AutoBackupManifestCodec.latestValid(manifestJsonDocuments)
    }

    private fun listManifestFiles(parentUri: Uri, month: String): List<Uri> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            DocumentsContract.getDocumentId(parentUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val prefix = "auto_manifest_$month"
        val children = mutableListOf<Pair<Uri, Long>>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val modifiedIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameIndex)
                val mimeType = cursor.getString(mimeIndex)
                if (displayName.startsWith(prefix) && mimeType == BACKUP_MIME_TYPE_JSON) {
                    val modifiedAt = if (cursor.isNull(modifiedIndex)) 0L else cursor.getLong(modifiedIndex)
                    children += DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        cursor.getString(idIndex)
                    ) to modifiedAt
                }
            }
        }
        return children.sortedByDescending { it.second }.map { it.first }
    }

    private fun readText(uri: Uri): String? =
        runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull()
}
