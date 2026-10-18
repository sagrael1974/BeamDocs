package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.Context
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationResult
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteError
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadBuilder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.data.backup.BuildConfig
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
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
 * Titles, folder names and reminders travel in a dedicated encrypted `workspace_metadata` entry, not
 * in the manifest — the manifest is plaintext JSON readable by anything that can read the backup
 * folder. Everything is taken from one transactional snapshot, so the manifest cannot disagree with
 * its own payload.
 *
 * The archive lands in the remembered backup folder under a human-readable, dated name. It is
 * written under a `.part` companion and renamed only after the last entry lands, so an interrupted
 * run never leaves a truncated file under the name the user believes is a valid backup.
 */
class RunEncryptedBackupUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupSnapshotRepository: BackupSnapshotRepository,
    private val destinationWriter: BdbakDestinationWriter,
    private val documentStore: SecureDocumentStore,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {
    suspend operator fun invoke(
        treeUri: OperationalUri,
        password: WipeablePassword,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): EncryptedBackupResult = withContext(Dispatchers.IO) {
        // The whole run is one reader: the files named by the snapshot are read long after it.
        readers.reading { createArchive(treeUri, password, onProgress) }
    }

    private suspend fun createArchive(
        treeUri: OperationalUri,
        password: WipeablePassword,
        onProgress: (completed: Int, total: Int) -> Unit
    ): EncryptedBackupResult {
        return try {
            val snapshot = backupSnapshotRepository.snapshot()
            // R3 introduces archive v3. The legacy v2 writer must never flatten away editability.
            if (snapshot.documentRevisions.values.any { it.revision != 0L }) {
                return EncryptedBackupResult(0, 0, EncryptedBackupError.CREATE_FAILED)
            }
            val folderRefById = BdbakWorkspacePayloadBuilder.folderRefsById(snapshot.folders)
            val prePass = planEntries(
                documents = snapshot.documents,
                folderRefById = folderRefById,
                artifactRefByDocumentId = snapshot.documentArtifactRefs
            )
            prePass.error?.let { error ->
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = error
                )
            }
            if (prePass.plan.isEmpty()) {
                return EncryptedBackupResult(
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
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = EncryptedBackupError.NOT_ENOUGH_SPACE
                )
            }

            // Built after the pre-pass so it describes exactly the documents the manifest declares,
            // and before the manifest so its own entry can carry an exact byte size.
            val workspaceBytes = BdbakWorkspacePayloadCodec.encode(
                BdbakWorkspacePayloadBuilder.build(
                    snapshot = snapshot,
                    folderRefById = folderRefById,
                    documentRefById = prePass.documentRefById
                )
            )

            writeArchive(
                treeUri = treeUri,
                password = password,
                documentPlan = prePass.plan,
                workspaceBytes = workspaceBytes,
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
        } catch (cancellation: CancellationException) {
            throw cancellation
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
    private fun planEntries(
        documents: List<DocumentItem>,
        folderRefById: Map<Long, String>,
        artifactRefByDocumentId: Map<Long, String>
    ): PrePassResult {
        val plan = mutableListOf<BdbakEntryPlan>()
        val sourceByRef = mutableMapOf<String, String>()
        val documentRefById = mutableMapOf<Long, String>()
        var skipped = 0

        documents.forEach { document ->
            val plaintextSize = documentStore
                .takeIf { document.currentPdfPath?.let(it::exists) == true }
                ?.let { store -> document.currentPdfPath?.let(store::plaintextSizeOf) }
            if (plaintextSize == null || plaintextSize <= 0L) {
                skipped += 1
                return@forEach
            }
            if (plaintextSize > BdbakFormatLimits.MAX_ENTRY_BYTES) {
                return PrePassResult(
                    plan = emptyList(),
                    sourceByRef = emptyMap(),
                    documentRefById = emptyMap(),
                    skipped = skipped,
                    error = EncryptedBackupError.DOCUMENT_TOO_LARGE
                )
            }
            // New archives retain the persistent artifact ref when one exists. Pre-migration rows
            // have no such ref and deliberately keep their old archive-local spelling, so readers
            // on either side of the migration boundary accept the same archive format.
            val ref = artifactRefByDocumentId[document.id] ?: "document_${document.id}_pdf"
            plan += BdbakEntryPlan(
                ref = ref,
                kind = ENTRY_KIND_DOCUMENT_PDF,
                byteSize = plaintextSize,
                createdAt = document.createdAt,
                // Archive-local ref, not the source folder id: the manifest is plaintext and the
                // target device numbers its folders itself.
                folderRef = document.folderId?.let(folderRefById::get)
            )
            sourceByRef[ref] = document.currentPdfPath ?: return@forEach
            documentRefById[document.id] = ref
        }

        // MAX_ENTRY_COUNT bounds every archive entry and the workspace payload reserves one slot,
        // so the document budget is one below the format limit.
        if (plan.size > BdbakFormatLimits.MAX_DOCUMENT_ENTRY_COUNT) {
            return PrePassResult(
                plan = emptyList(),
                sourceByRef = emptyMap(),
                documentRefById = emptyMap(),
                skipped = skipped,
                error = EncryptedBackupError.TOO_MANY_DOCUMENTS
            )
        }
        return PrePassResult(
            plan = plan,
            sourceByRef = sourceByRef,
            documentRefById = documentRefById,
            skipped = skipped,
            error = null
        )
    }

    private fun writeArchive(
        treeUri: OperationalUri,
        password: WipeablePassword,
        documentPlan: List<BdbakEntryPlan>,
        workspaceBytes: ByteArray,
        sourceByRef: Map<String, String>,
        skipped: Int,
        onProgress: (Int, Int) -> Unit
    ): EncryptedBackupResult {
        val createdAt = System.currentTimeMillis()
        // The workspace entry goes first so a reader has the library's organization before the
        // payloads it describes. It occupies the entry slot reserved by MAX_DOCUMENT_ENTRY_COUNT.
        val plan = listOf(
            BdbakEntryPlan(
                ref = BDBAK_WORKSPACE_ENTRY_REF,
                kind = BDBAK_WORKSPACE_ENTRY_KIND,
                byteSize = workspaceBytes.size.toLong(),
                createdAt = createdAt
            )
        ) + documentPlan
        val destination = when (val opened = destinationWriter.open(treeUri, createdAt)) {
            is BdbakDestinationResult.Ready -> opened.destination
            BdbakDestinationResult.AccessLost -> return EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = EncryptedBackupError.FOLDER_UNAVAILABLE
            )
            BdbakDestinationResult.CreateFailed -> return EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = EncryptedBackupError.WRITE_FAILED
            )
        }

        var completed = 0
        val writeResult = runCatching {
            destinationWriter.openStream(destination)?.use { output ->
                BufferedOutputStream(output, STREAM_BUFFER_BYTES).use { buffered ->
                    BdbakStreamingArchiveWriter().write(
                        output = buffered,
                        password = password,
                        appVersion = BuildConfig.VERSION_NAME,
                        createdAt = createdAt,
                        plan = plan
                    ) { entry ->
                        if (entry.ref == BDBAK_WORKSPACE_ENTRY_REF) {
                            // The writer wipes whatever it is handed, so it gets its own copy.
                            workspaceBytes.copyOf()
                        } else {
                            readPlaintext(sourceByRef[entry.ref], entry.byteSize)
                                ?.also {
                                    completed += 1
                                    onProgress(completed, documentPlan.size)
                                }
                        }
                    }
                }
            }
        }.getOrNull()

        if (writeResult !is BdbakStreamWriteResult.Success) {
            destinationWriter.discard(destination)
            return EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = (writeResult as? BdbakStreamWriteResult.Invalid)?.error?.toBackupError()
                    ?: EncryptedBackupError.WRITE_FAILED
            )
        }

        if (!destinationWriter.finish(destination)) {
            destinationWriter.discard(destination)
            return EncryptedBackupResult(
                exported = 0,
                skipped = skipped,
                error = EncryptedBackupError.WRITE_FAILED
            )
        }

        // The workspace entry is archive plumbing, not a document the user recognizes.
        return EncryptedBackupResult(
            exported = documentPlan.size,
            skipped = skipped,
            error = null
        )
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
        val documentRefById: Map<Long, String>,
        val skipped: Int,
        val error: EncryptedBackupError?
    )

    private companion object {
        const val ENTRY_KIND_DOCUMENT_PDF = "document_pdf"
        const val STREAM_BUFFER_BYTES = 256 * 1024
        const val CACHE_HEADROOM_BYTES = 32L * 1024L * 1024L
    }
}
