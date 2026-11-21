package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.Context
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_WORKSPACE_ENTRY_REF
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakBackupPlanner
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationResult
import com.rafaelpaula.beamdocs.backup.data.BdbakDestinationWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteError
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadBuilder
import com.rafaelpaula.beamdocs.backup.data.BdbakWorkspacePayloadCodec
import com.rafaelpaula.beamdocs.backup.domain.BackupSnapshotRepository
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.data.backup.BuildConfig
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import javax.inject.Inject

/**
 * Creates an encrypted `.bdbak` archive of the library.
 *
 * The archive is streamed: a pre-pass ([BdbakBackupPlanner]) resolves every entry's exact plaintext
 * size so the manifest can be written first, then each entry is decrypted, encrypted and written one
 * at a time. Peak memory is one document, not the library. An edited document travels with its
 * source, elements payload and signature snapshot, so a restore reopens it editable.
 *
 * Titles, folder names and reminders travel in a dedicated encrypted `workspace_metadata` entry, not
 * in the manifest — the manifest is plaintext JSON readable by anything that can read the backup
 * folder. Everything is taken from one transactional snapshot, so the manifest cannot disagree with
 * its own payload.
 *
 * The archive lands in the remembered backup folder under a human-readable, dated name. It is
 * written under a `.part` companion and renamed only after the last entry lands, so an interrupted
 * run never leaves a truncated file under the name the user believes is a valid backup.
 *
 * The saved signature (DQ10 group C, BK2c) is archived only when the caller opts in for this run.
 * It travels inside the encrypted workspace entry. When it cannot be read the archive is still
 * written and the run reports [EncryptedBackupResult.signatureSkipped]; documents' `skipped` is
 * never touched by it. A workspace payload above [BdbakFormatLimits.MAX_WORKSPACE_ENTRY_BYTES] is
 * refused, because restore holds that entry in memory.
 */
class RunEncryptedBackupUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupSnapshotRepository: BackupSnapshotRepository,
    private val destinationWriter: BdbakDestinationWriter,
    private val planner: BdbakBackupPlanner,
    private val savedSignatures: BdbakSavedSignatureAccess,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {
    /**
     * [password] belongs to this call and is closed on every exit, including a worker cancelled
     * before the run starts: `withContext` refuses such a caller before its block, so the close sits
     * outside it.
     */
    suspend operator fun invoke(
        treeUri: OperationalUri,
        password: WipeablePassword,
        includeSavedSignature: Boolean,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): EncryptedBackupResult = password.use {
        withContext(dispatchers.io) {
            // The whole run is one reader: the files named by the snapshot are read long after it.
            readers.reading { createArchive(treeUri, password, includeSavedSignature, onProgress) }
        }
    }

    private suspend fun createArchive(
        treeUri: OperationalUri,
        password: WipeablePassword,
        includeSavedSignature: Boolean,
        onProgress: (completed: Int, total: Int) -> Unit
    ): EncryptedBackupResult {
        return try {
            val snapshot = backupSnapshotRepository.snapshot()
            val folderRefById = BdbakWorkspacePayloadBuilder.folderRefsById(snapshot.folders)
            val prePass = planner.plan(snapshot, folderRefById)
            prePass.error?.let { error ->
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = error
                )
            }
            if (prePass.entries.isEmpty()) {
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = EncryptedBackupError.EMPTY_LIBRARY
                )
            }

            // Every document is decrypted into the readable cache before it is encrypted into the
            // archive. One copy exists at a time, so the largest document plus headroom is the
            // real requirement — checked here rather than dying halfway through the write.
            val requiredCacheBytes = prePass.entries.maxOf { it.byteSize } + CACHE_HEADROOM_BYTES
            if (context.cacheDir.usableSpace < requiredCacheBytes) {
                return EncryptedBackupResult(
                    exported = 0,
                    skipped = prePass.skipped,
                    error = EncryptedBackupError.NOT_ENOUGH_SPACE
                )
            }

            val savedSignature = if (includeSavedSignature) savedSignatures.readForArchive() else null
            val signatureSkipped = includeSavedSignature && savedSignature == null
            // Built after the pre-pass so it describes exactly the documents the manifest declares,
            // and before the manifest so its own entry can carry an exact byte size.
            val workspaceBytes = try {
                BdbakWorkspacePayloadCodec.encode(
                    BdbakWorkspacePayloadBuilder.build(
                        snapshot = snapshot,
                        folderRefById = folderRefById,
                        documentRefById = prePass.documentRefById,
                        revisionByDocumentId = prePass.revisionByDocumentId,
                        savedSignature = savedSignature
                    )
                )
            } finally {
                savedSignature?.wipe()
            }
            try {
                if (workspaceBytes.size > BdbakFormatLimits.MAX_WORKSPACE_ENTRY_BYTES) {
                    return EncryptedBackupResult(
                        exported = 0,
                        skipped = prePass.skipped,
                        error = EncryptedBackupError.LIBRARY_TOO_LARGE
                    )
                }
                writeArchive(
                    treeUri = treeUri,
                    password = password,
                    prePass = prePass,
                    workspaceBytes = workspaceBytes,
                    onProgress = onProgress
                ).let { result -> if (result.error == null) result.copy(signatureSkipped = signatureSkipped) else result }
            } finally {
                workspaceBytes.fill(0)
            }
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
        }
    }

    private suspend fun writeArchive(
        treeUri: OperationalUri,
        password: WipeablePassword,
        prePass: BdbakBackupPlan,
        workspaceBytes: ByteArray,
        onProgress: (Int, Int) -> Unit
    ): EncryptedBackupResult {
        val skipped = prePass.skipped
        val documents = prePass.documentRefById.size
        val createdAt = clock.millis()
        // The workspace entry goes first so a reader has the library's organization before the
        // payloads it describes. It occupies the slot MAX_DOCUMENT_ENTRY_COUNT leaves free.
        val plan = listOf(
            BdbakEntryPlan(
                ref = BDBAK_WORKSPACE_ENTRY_REF,
                kind = BDBAK_WORKSPACE_ENTRY_KIND,
                byteSize = workspaceBytes.size.toLong(),
                createdAt = createdAt
            )
        ) + prePass.entries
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
        val writeResult = try {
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
                            planner.read(entry, prePass.sources[entry.ref])
                                ?.also {
                                    if (entry.kind == BDBAK_DOCUMENT_PDF_KIND) {
                                        completed += 1
                                        onProgress(completed, documents)
                                    }
                                }
                        }
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            destinationWriter.discard(destination)
            throw cancellation
        } catch (_: Throwable) {
            // Same as before streaming went suspend: any failure, an OOM included, discards the file.
            null
        }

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
            exported = documents,
            skipped = skipped,
            error = null
        )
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

    private companion object {
        const val STREAM_BUFFER_BYTES = 256 * 1024
        const val CACHE_HEADROOM_BYTES = 32L * 1024L * 1024L
    }
}
