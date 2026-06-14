package com.rafaelpaula.beamdocs.backup.domain

import android.content.Context
import android.provider.DocumentsContract
import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.backup.data.BdbakEncryptedBackupCreator
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatError
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakPlainEntry
import com.rafaelpaula.beamdocs.backup.data.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RunEncryptedBackupUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore
) {
    internal suspend operator fun invoke(
        destination: OperationalUri,
        password: WipeablePassword
    ): EncryptedBackupResult = withContext(Dispatchers.IO) {
        val entries = mutableListOf<BdbakPlainEntry>()
        var skipped = 0
        try {
            documentsRepository.getDocuments().first().forEach { document ->
                val entry = documentStore.withReadablePdf(document.fileUri, ReadablePdfPurpose.BACKUP) { readablePdf ->
                    if (!readablePdf.exists() || !readablePdf.canRead()) return@withReadablePdf null
                    if (readablePdf.length() > BdbakFormatLimits.MAX_ENTRY_BYTES) return@withReadablePdf null
                    BdbakPlainEntry(
                        ref = "document_${document.id}_pdf",
                        kind = "document_pdf",
                        plainBytes = readablePdf.readBytes(),
                        createdAt = document.createdAt,
                        folderRef = document.folderId?.toString()
                    )
                }
                if (entry == null) {
                    skipped += 1
                    return@forEach
                }
                entries += entry
            }

            if (entries.isEmpty()) {
                return@withContext EncryptedBackupResult(
                    exported = 0,
                    skipped = skipped,
                    error = EncryptedBackupError.EMPTY_LIBRARY
                )
            }

            val archive = BdbakEncryptedBackupCreator().create(
                password = password,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = System.currentTimeMillis(),
                entries = entries
            )
            val destinationUri = destination.unwrapForOperation()
            val wrote = runCatching {
                context.contentResolver.openOutputStream(destinationUri, "w")?.use { output ->
                    output.write(archive)
                } != null
            }.getOrDefault(false)

            if (!wrote) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, destinationUri) }
                return@withContext EncryptedBackupResult(
                    exported = 0,
                    skipped = skipped,
                    error = EncryptedBackupError.WRITE_FAILED
                )
            }

            EncryptedBackupResult(
                exported = entries.size,
                skipped = skipped,
                error = null
            )
        } catch (_: Exception) {
            EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = EncryptedBackupError.CREATE_FAILED
            )
        } finally {
            entries.forEach { it.plainBytes.fill(0) }
            password.close()
        }
    }
}

internal data class EncryptedBackupResult(
    val exported: Int,
    val skipped: Int,
    val error: EncryptedBackupError?
) {
    val hasIssues: Boolean = skipped > 0 || error != null
}

internal enum class EncryptedBackupError {
    EMPTY_LIBRARY,
    CREATE_FAILED,
    WRITE_FAILED
}
