package com.rafaelpaula.beamdocs.backup.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode

internal class AutoBackupManifestWriter(
    private val contentResolver: ContentResolver,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {
    fun writeVersioned(monthDir: Uri, manifest: AutoBackupManifest): AutoBackupManifestWriteResult {
        val displayName = "auto_manifest_${manifest.month}_${BackupNamePolicy.sessionId(manifest.updatedAt)}.json"
        val manifestJson = AutoBackupManifestCodec.build(manifest)
        AutoBackupManifestCodec.validate(manifestJson).onFailure {
            privacyLogger.warn(
                SafeErrorCode.of("auto_backup_manifest_json_invalid"),
                manifestMetadata(manifest)
            )
            return AutoBackupManifestWriteResult(
                writeSuccess = false,
                displayName = displayName,
                manifestUri = null
            )
        }
        if (AutoBackupManifestCodec.parse(manifestJson) == null) {
            privacyLogger.warn(
                SafeErrorCode.of("auto_backup_manifest_semantic_invalid"),
                manifestMetadata(manifest)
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
            privacyLogger.warn(SafeErrorCode.of("auto_backup_manifest_create_document_null"))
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
                privacyLogger.warn(SafeErrorCode.of("auto_backup_manifest_output_stream_null"))
                return AutoBackupManifestWriteResult(
                    writeSuccess = false,
                    displayName = displayName,
                    manifestUri = manifestUri
                )
            }
            verifyWrittenManifest(manifestUri, manifest).also { verified ->
                if (!verified) {
                    deleteManifest(manifestUri)
                }
            }
        }.onFailure {
            privacyLogger.warn(SafeErrorCode.of("auto_backup_manifest_write_failed"))
            deleteManifest(manifestUri)
        }.getOrDefault(false)
        return AutoBackupManifestWriteResult(
            writeSuccess = writeSuccess,
            displayName = displayName,
            manifestUri = manifestUri
        )
    }

    private fun verifyWrittenManifest(
        manifestUri: Uri,
        expected: AutoBackupManifest
    ): Boolean {
        repeat(READ_BACK_ATTEMPTS) { attempt ->
            val readBackText = readText(manifestUri)
            if (readBackText != null) {
                val readBack = AutoBackupManifestCodec.parse(readBackText)
                if (readBack == null) {
                    privacyLogger.warn(
                        SafeErrorCode.of("auto_backup_manifest_readback_parse_failed"),
                        PrivacyMetadata.of("length" to PrivacySafeString.count(readBackText.length))
                    )
                    return false
                }
                if (
                    readBack.month != expected.month ||
                    readBack.updatedAt != expected.updatedAt ||
                    readBack.latestRestorableEntries.size != expected.latestRestorableEntries.size
                ) {
                    privacyLogger.warn(
                        SafeErrorCode.of("auto_backup_manifest_readback_mismatch"),
                        PrivacyMetadata.of(
                            "monthMatch" to PrivacySafeString.flag(readBack.month == expected.month),
                            "updatedAtMatch" to PrivacySafeString.flag(readBack.updatedAt == expected.updatedAt),
                            "entriesMatch" to PrivacySafeString.flag(
                                readBack.latestRestorableEntries.size == expected.latestRestorableEntries.size
                            )
                        )
                    )
                    return false
                }
                return true
            }
            if (attempt < READ_BACK_ATTEMPTS - 1) {
                Thread.sleep(READ_BACK_DELAY_MS)
            }
        }
        privacyLogger.warn(SafeErrorCode.of("auto_backup_manifest_readback_unavailable"))
        return false
    }

    private fun manifestMetadata(manifest: AutoBackupManifest): PrivacyMetadata =
        PrivacyMetadata.of(
            "schemaVersion" to PrivacySafeString.count(manifest.schemaVersion),
            "entries" to PrivacySafeString.count(manifest.latestRestorableEntries.size)
        )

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
