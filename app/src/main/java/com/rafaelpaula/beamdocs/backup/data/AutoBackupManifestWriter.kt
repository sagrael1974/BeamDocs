package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import timber.log.Timber

internal class AutoBackupManifestWriter(
    private val contentResolver: ContentResolver
) {
    fun writeVersioned(monthDir: Uri, manifest: AutoBackupManifest): AutoBackupManifestWriteResult {
        val displayName = "auto_manifest_${manifest.month}_${BackupNamePolicy.sessionId(manifest.updatedAt)}.json"
        val manifestJson = AutoBackupManifestCodec.build(manifest)
        AutoBackupManifestCodec.validate(manifestJson).onFailure { exception ->
            Timber.w(
                exception,
                "Auto backup manifest write failed before SAF write reason=generated_json_invalid message=%s schemaVersion=%s entries=%s",
                exception.message ?: "none",
                manifest.schemaVersion,
                manifest.latestRestorableEntries.size
            )
            return AutoBackupManifestWriteResult(
                writeSuccess = false,
                displayName = displayName,
                manifestUri = null
            )
        }
        if (AutoBackupManifestCodec.parse(manifestJson) == null) {
            Timber.w(
                "Auto backup manifest write failed before SAF write reason=generated_manifest_semantically_invalid schemaVersion=%s entries=%s",
                manifest.schemaVersion,
                manifest.latestRestorableEntries.size
            )
            return AutoBackupManifestWriteResult(
                writeSuccess = false,
                displayName = displayName,
                manifestUri = null
            )
        }
        val manifestBytes = manifestJson.toByteArray(Charsets.UTF_8)
        val manifestUri = DocumentsContract.createDocument(
            contentResolver,
            monthDir,
            BACKUP_MIME_TYPE_JSON,
            displayName
        ) ?: run {
            Timber.w("Auto backup manifest write failed reason=create_document_null")
            return AutoBackupManifestWriteResult(
                writeSuccess = false,
                displayName = displayName,
                manifestUri = null
            )
        }
        val writeSuccess = runCatching {
            contentResolver.openOutputStream(manifestUri, "w")?.use { output ->
                output.write(manifestBytes)
                output.flush()
            } ?: run {
                Timber.w("Auto backup manifest write failed reason=open_output_stream_null")
                return AutoBackupManifestWriteResult(
                    writeSuccess = false,
                    displayName = displayName,
                    manifestUri = manifestUri
                )
            }
            verifyWrittenManifestBestEffort(manifestUri, manifest)
            true
        }.onFailure {
            Timber.w(it, "Auto backup manifest write failed reason=write_exception")
            deleteManifest(manifestUri)
        }.getOrDefault(false)
        return AutoBackupManifestWriteResult(
            writeSuccess = writeSuccess,
            displayName = displayName,
            manifestUri = manifestUri
        )
    }

    private fun verifyWrittenManifestBestEffort(
        manifestUri: Uri,
        expected: AutoBackupManifest
    ) {
        repeat(READ_BACK_ATTEMPTS) { attempt ->
            val readBackText = readText(manifestUri)
            if (readBackText != null) {
                val readBack = AutoBackupManifestCodec.parse(readBackText)
                if (readBack == null) {
                    Timber.w(
                        "Auto backup manifest read-back could not be parsed length=%s; trusting closed SAF write",
                        readBackText.length
                    )
                    return
                }
                if (
                    readBack.month != expected.month ||
                    readBack.updatedAt != expected.updatedAt ||
                    readBack.latestRestorableEntries.size != expected.latestRestorableEntries.size
                ) {
                    Timber.w(
                        "Auto backup manifest read-back mismatch monthMatch=%s updatedAtMatch=%s entriesMatch=%s; trusting closed SAF write",
                        readBack.month == expected.month,
                        readBack.updatedAt == expected.updatedAt,
                        readBack.latestRestorableEntries.size == expected.latestRestorableEntries.size
                    )
                }
                return
            }
            if (attempt < READ_BACK_ATTEMPTS - 1) {
                Thread.sleep(READ_BACK_DELAY_MS)
            }
        }
        Timber.w("Auto backup manifest read-back unavailable after write; trusting closed SAF write")
    }

    private fun readText(uri: Uri): String? =
        runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }?.takeIf { it.isNotBlank() }
        }.getOrNull()

    private fun deleteManifest(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
    }

    private companion object {
        const val READ_BACK_ATTEMPTS = 3
        const val READ_BACK_DELAY_MS = 75L
    }
}
