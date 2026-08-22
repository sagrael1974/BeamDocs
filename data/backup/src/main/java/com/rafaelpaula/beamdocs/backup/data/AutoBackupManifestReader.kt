package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType

internal class AutoBackupManifestReader(
    private val contentResolver: ContentResolver
) {
    fun readLatest(monthDir: Uri, month: String): AutoBackupManifest? {
        return listManifestFiles(monthDir, month)
            .mapNotNull { file ->
                val manifest = readText(file.uri)?.let(AutoBackupManifestCodec::parse)
                    ?: return@mapNotNull null
                manifest.takeIf { it.month == month }
            }
            .maxByOrNull { it.updatedAt }
    }

    fun readLatestCandidate(monthDir: Uri, month: String): AutoRestoreManifestCandidate? {
        return listManifestFiles(monthDir, month)
            .mapNotNull { file ->
                val manifest = readText(file.uri)?.let(AutoBackupManifestCodec::parse)
                    ?: return@mapNotNull null
                if (manifest.month != month) return@mapNotNull null
                AutoRestoreManifestCandidate(
                    sourceType = RestoreBackupSourceType.AUTO,
                    sourceLabel = manifest.month,
                    updatedAt = manifest.updatedAt,
                    entries = manifest.latestRestorableEntries,
                    manifestUri = file.uri,
                    identity = file.displayName
                )
            }
            .maxByOrNull { it.updatedAt }
    }

    private fun listManifestFiles(parentUri: Uri, month: String): List<ManifestFileRef> {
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
        val children = mutableListOf<ManifestFileRef>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val modifiedIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameIndex)
                val mimeType = cursor.getString(mimeIndex)
                if (
                    displayName.startsWith(prefix) &&
                    displayName.endsWith(".json") &&
                    mimeType != DocumentsContract.Document.MIME_TYPE_DIR
                ) {
                    val modifiedAt = if (cursor.isNull(modifiedIndex)) 0L else cursor.getLong(modifiedIndex)
                    children += ManifestFileRef(
                        uri = DocumentsContract.buildDocumentUriUsingTree(
                            parentUri,
                            cursor.getString(idIndex)
                        ),
                        displayName = displayName,
                        modifiedAt = modifiedAt
                    )
                }
            }
        }
        return children.sortedByDescending { it.modifiedAt }
    }

    private fun readText(uri: Uri): String? =
        runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull()

    private data class ManifestFileRef(
        val uri: Uri,
        val displayName: String,
        val modifiedAt: Long
    )
}
