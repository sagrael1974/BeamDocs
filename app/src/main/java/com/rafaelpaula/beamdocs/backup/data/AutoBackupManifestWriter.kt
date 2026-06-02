package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

internal class AutoBackupManifestWriter(
    private val contentResolver: ContentResolver
) {
    fun writeVersioned(monthDir: Uri, manifest: AutoBackupManifest): Boolean {
        val displayName = "auto_manifest_${manifest.month}_${BackupNamePolicy.sessionId(manifest.updatedAt)}"
        val manifestUri = DocumentsContract.createDocument(
            contentResolver,
            monthDir,
            BACKUP_MIME_TYPE_JSON,
            displayName
        ) ?: return false
        return runCatching {
            contentResolver.openOutputStream(manifestUri, "w")?.use { output ->
                output.write(AutoBackupManifestCodec.build(manifest).toByteArray(Charsets.UTF_8))
            } ?: return false
            val readBack = contentResolver.openInputStream(manifestUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }?.let(AutoBackupManifestCodec::parse) ?: return false
            readBack.month == manifest.month &&
                readBack.updatedAt == manifest.updatedAt &&
                readBack.latestRestorableEntries.size == manifest.latestRestorableEntries.size
        }.onFailure {
            deleteManifest(manifestUri)
        }.getOrDefault(false)
    }

    private fun deleteManifest(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
    }
}
