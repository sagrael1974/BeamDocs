package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.Context
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteError
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.data.backup.BuildConfig
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import javax.inject.Inject

/**
 * Creates an encrypted `.bdbak` archive of the library.
 *
 * The archive is streamed: a pre-pass resolves every document's exact plaintext size so the manifest
 * can be written first, then each document is decrypted, encrypted and written one at a time. Peak
 * memory is one document, not the library.
 *
 * The destination is written under a `.part` name and renamed only after the last entry lands, so an
 * interrupted run never leaves a truncated file under the name the user believes is a valid backup.
 */
class RunEncryptedBackupUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore
) {
    suspend operator fun invoke(
        destination: OperationalUri,
        password: WipeablePassword,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): EncryptedBackupResult = withContext(Dispatchers.IO) {
        try {
            val documents = documentsRepository.getDocuments().first()
            val prePass = planEntries(documents)
            prePass.error?.let { error ->
                return@withContext EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = error
                )
            }
            if (prePass.plan.isEmpty()) {
                return@withContext EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = EncryptedBackupError.EMPTY_LIBRARY
                )
            }

            // Every document is decrypted into the readable cache before it is encrypted into the
            // archive. One copy exists at a time, so the largest document plus headroom is the
            // real requirement — checked here rather than dying halfway through the write.
            val requiredCacheBytes = prePass.plan.maxOf { it.byteSize } + CACHE_HEADROOM_BYTES
            if (context.cacheDir.usableSpace < requiredCacheBytes) {
                return@withContext EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = EncryptedBackupError.NOT_ENOUGH_SPACE
                )
            }

            writeArchive(
                destination = destination,
                password = password,
                plan = prePass.plan,
                sourceByRef = prePass.sourceByRef,
                skipped = prePass.skipped,
                onProgress = onProgress
            )
        } catch (_: OutOfMemoryError) {
            EncryptedBackupResult(
                exported = 0,
                skipped = 0,
                error = EncryptedBackupError.LIBRARY_TOO_LARGE
            )
        } catch (_: Exception) {
            EncryptedBackupResult(
                exported = 0,
                skipped = 0,
                error = EncryptedBackupError.CREATE_FAILED
            )
        } finally {
            password.close()
        }
    }

    /**
     * Resolves each document to a readable size without decrypting it. Documents that vanished or
     * became unreadable since the snapshot are counted as skipped here and never enter the manifest;
     * a document declared in the manifest but missing at write time would produce an archive that
     * fails its own size check on restore.
     */
    private fun planEntries(documents: List<DocumentItem>): PrePassResult {
        val plan = mutableListOf<BdbakEntryPlan>()
        val sourceByRef = mutableMapOf<String, String>()
        var skipped = 0

        documents.forEach { document ->
            val plaintextSize = documentStore
                .takeIf { it.exists(document.fileUri) }
                ?.plaintextSizeOf(document.fileUri)
            if (plaintextSize == null || plaintextSize <= 0L) {
                skipped += 1
                return@forEach
            }
            if (plaintextSize > BdbakFormatLimits.MAX_ENTRY_BYTES) {
                return PrePassResult(
                    plan = emptyList(),
                    sourceByRef = emptyMap(),
                    skipped = skipped,
                    error = EncryptedBackupError.DOCUMENT_TOO_LARGE
                )
            }
            val ref = "document_${document.id}_pdf"
            plan += BdbakEntryPlan(
                ref = ref,
                kind = ENTRY_KIND_DOCUMENT_PDF,
                byteSize = plaintextSize,
                createdAt = document.createdAt,
                folderRef = document.folderId?.toString()
            )
            sourceByRef[ref] = document.fileUri
        }

        // MAX_ENTRY_COUNT bounds every archive entry and the workspace payload reserves one slot,
        // so the document budget is one below the format limit.
        if (plan.size > BdbakFormatLimits.MAX_DOCUMENT_ENTRY_COUNT) {
            return PrePassResult(
                plan = emptyList(),
                sourceByRef = emptyMap(),
                skipped = skipped,
                error = EncryptedBackupError.TOO_MANY_DOCUMENTS
            )
        }
        return PrePassResult(plan = plan, sourceByRef = sourceByRef, skipped = skipped, error = null)
    }

    private fun writeArchive(
        destination: OperationalUri,
        password: WipeablePassword,
        plan: List<BdbakEntryPlan>,
        sourceByRef: Map<String, String>,
        skipped: Int,
        onProgress: (Int, Int) -> Unit
    ): EncryptedBackupResult {
        val destinationUri = destination.unwrapForOperation()
        val finalName = queryDisplayName(destination)
        val partUri = finalName
            ?.let { name ->
                runCatching {
                    DocumentsContract.renameDocument(context.contentResolver, destinationUri, "$name$PART_SUFFIX")
                }.getOrNull()
            }
            ?: destinationUri

        var completed = 0
        val writeResult = runCatching {
            context.contentResolver.openOutputStream(partUri, "w")?.use { output ->
                BufferedOutputStream(output, STREAM_BUFFER_BYTES).use { buffered ->
                    BdbakStreamingArchiveWriter().write(
                        output = buffered,
                        password = password,
                        appVersion = BuildConfig.VERSION_NAME,
                        createdAt = System.currentTimeMillis(),
                        plan = plan
                    ) { entry ->
                        readPlaintext(sourceByRef[entry.ref], entry.byteSize)
                            ?.also {
                                completed += 1
                                onProgress(completed, plan.size)
                            }
                    }
                }
            }
        }.getOrNull()

        if (writeResult !is BdbakStreamWriteResult.Success) {
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, partUri) }
            return EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = (writeResult as? BdbakStreamWriteResult.Invalid)?.error?.toBackupError()
                    ?: EncryptedBackupError.WRITE_FAILED
            )
        }

        if (finalName != null && partUri != destinationUri) {
            val renamed = runCatching {
                DocumentsContract.renameDocument(context.contentResolver, partUri, finalName)
            }.getOrNull()
            if (renamed == null) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, partUri) }
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = skipped,
                    error = EncryptedBackupError.WRITE_FAILED
                )
            }
        }

        return EncryptedBackupResult(exported = writeResult.written, skipped = skipped, error = null)
    }

    /**
     * Materializes exactly one readable copy at a time. A document whose readable size no longer
     * matches the manifest is fatal, not skippable: the manifest is already written.
     */
    private fun readPlaintext(securePath: String?, expectedSize: Long): ByteArray? {
        if (securePath == null) return null
        return documentStore.withReadablePdf(securePath, ReadablePdfPurpose.BACKUP) { readablePdf ->
            if (!readablePdf.exists() || !readablePdf.canRead()) return@withReadablePdf null
            if (readablePdf.length() != expectedSize) return@withReadablePdf null
            readablePdf.readBytes()
        }
    }

    private fun queryDisplayName(destination: OperationalUri): String? =
        runCatching {
            context.contentResolver.query(
                destination.unwrapForOperation(),
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    .takeIf { it >= 0 }
                    ?.let(cursor::getString)
                    ?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()

    private fun BdbakStreamWriteError.toBackupError(): EncryptedBackupError =
        when (this) {
            BdbakStreamWriteError.EMPTY -> EncryptedBackupError.EMPTY_LIBRARY
            BdbakStreamWriteError.TOO_MANY_ENTRIES -> EncryptedBackupError.TOO_MANY_DOCUMENTS
            BdbakStreamWriteError.ENTRY_TOO_LARGE -> EncryptedBackupError.DOCUMENT_TOO_LARGE
            BdbakStreamWriteError.ARCHIVE_TOO_LARGE -> EncryptedBackupError.LIBRARY_TOO_LARGE
            BdbakStreamWriteError.SOURCE_UNAVAILABLE,
            BdbakStreamWriteError.SIZE_MISMATCH,
            BdbakStreamWriteError.INVALID_ARCHIVE -> EncryptedBackupError.CREATE_FAILED
        }

    private data class PrePassResult(
        val plan: List<BdbakEntryPlan>,
        val sourceByRef: Map<String, String>,
        val skipped: Int,
        val error: EncryptedBackupError?
    )

    private companion object {
        const val ENTRY_KIND_DOCUMENT_PDF = "document_pdf"
        const val PART_SUFFIX = ".part"
        const val STREAM_BUFFER_BYTES = 256 * 1024
        const val CACHE_HEADROOM_BYTES = 32L * 1024L * 1024L
    }
}
