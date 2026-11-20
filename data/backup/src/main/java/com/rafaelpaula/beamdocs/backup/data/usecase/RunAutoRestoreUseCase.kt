package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.AutoRestoreFollowUp
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreValidEntry
import com.rafaelpaula.beamdocs.backup.data.DataAutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreErrorType
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Restores the PDFs of an external backup folder, one document at a time.
 *
 * Each entry is committed ref-first through [DocumentArtifactCommitter]: the validated plaintext
 * copy and its thumbnail are adopted under fresh refs, and the row that owns them is written inside
 * the committing transaction. A restored artifact therefore never enters the pool of legacy
 * locators the migration still has to convert, and a kill between the bytes and the row leaves a
 * journal entry the recovery pass can take back instead of an orphan file.
 *
 * **ADR-2, restore branch:** restore always mints new refs and never resurrects a `DELETED` one. It
 * has no ref to re-verify — the archive carries files, not registry rows — so there is nothing to
 * match against and matching would be wrong: a ref that was deliberately deleted names an artifact
 * the user removed, not this one. `MISSING -> AVAILABLE` re-verification stays the rule for every
 * other path that makes an artifact come back.
 *
 * Every entry lands in exactly one counter: an unreadable or invalid PDF is `skipped`, a failure to
 * produce or commit it is `failed`, and a committed one is `restored` from the moment its commit
 * returns. What happens after that — the folder and the OCR request ([AutoRestoreFollowUp]) — can
 * only add the document to `followUpFailed`; it never takes it out of `restored` and never stops the
 * batch. Every failing branch tries to delete exactly the sources this class produced.
 */
class RunAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader,
    private val documentsRepository: DocumentCreation,
    private val documentStore: SecureDocumentStore,
    private val committer: DocumentArtifactCommitter,
    private val followUp: AutoRestoreFollowUp,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) {
    suspend operator fun invoke(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult =
        withContext(dispatchers.io) {
            val dataRef = selectedRef as? DataAutoRestoreSelectedRef
                ?: return@withContext AutoRestoreResult(
                    restored = 0,
                    skipped = selectedRef.entryCount,
                    failed = 0,
                    errorType = AutoRestoreErrorType.MANIFEST_CHANGED
                )
            if (!reader.isSameManifest(dataRef)) {
                return@withContext AutoRestoreResult(
                    restored = 0,
                    skipped = dataRef.entries.size,
                    failed = 0,
                    errorType = AutoRestoreErrorType.MANIFEST_CHANGED
                )
            }

            val run = followUp.startRun(dataRef.sourceLabel)
            val tally = RestoreTally()
            try {
                dataRef.entries.forEach { entry -> restoreEntry(entry, run, tally) }
            } finally {
                // Also on cancellation: a source left behind must not lose its diagnostic.
                tally.logIssues()
            }
            AutoRestoreResult(
                restored = tally.restored,
                skipped = tally.skipped,
                failed = tally.failed,
                followUpFailed = tally.followUpFailed
            )
        }

    private suspend fun restoreEntry(
        entry: AutoRestoreValidEntry,
        run: AutoRestoreFollowUp.Run,
        tally: RestoreTally
    ) {
        val document = entry.manifestDocument
        val savedPath = try {
            documentStore.savePdf(OperationalUri.from(entry.pdfUri), document.backupFileName)
        } catch (_: PdfFileSizeLimitExceededException) {
            tally.skipped += 1
            return
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
        if (savedPath == null) {
            tally.failed += 1
            return
        }

        var thumbnail: String? = null
        val documentId = try {
            val validation = documentStore.validatePdf(savedPath)
            if (validation !is PdfValidationResult.Valid) {
                tally.leftoverSources += discardSources(savedPath, null)
                tally.skipped += 1
                return
            }
            thumbnail = documentStore.generateThumbnail(savedPath)
            val commit = committer.commit(
                pdfSourcePath = savedPath,
                thumbnailSourcePath = thumbnail
            ) { pdfRef, thumbnailRef ->
                documentsRepository.saveDocument(
                    fileName = document.backupFileName,
                    fileUri = pdfRef,
                    thumbnailUri = thumbnailRef,
                    pageCount = validation.pageCount,
                    fileSizeBytes = validation.sizeBytes,
                    requiresSignature = false,
                    sourceType = SOURCE_TYPE_RESTORE,
                    isPending = false
                )
            }
            when (commit) {
                is DocumentCommitResult.Committed -> commit.value
                // The committer took back the refs and the copies it made; the sources it was
                // handed stay this class's to delete.
                is DocumentCommitResult.Failed -> null
            }
        } catch (cancellation: CancellationException) {
            // A cancelled restore is not a failed entry: drop what this pass produced and let the
            // caller's scope die instead of reporting an outcome nobody asked for.
            tally.leftoverSources += discardSources(savedPath, thumbnail)
            throw cancellation
        } catch (_: Exception) {
            null
        }
        if (documentId == null) {
            tally.leftoverSources += discardSources(savedPath, thumbnail)
            tally.failed += 1
            return
        }

        tally.restored += 1
        val outcome = run.afterCommit(documentId, document.folderName)
        if (!outcome.filed) tally.unfiled += 1
        if (!outcome.ocrQueued) tally.ocrNotQueued += 1
        if (!outcome.complete) tally.followUpFailed += 1
    }

    /**
     * Tries to delete the plaintext sources this class produced and returns how many are still on
     * disk. A committed entry has already had them deleted by the committer, so this runs on the
     * failing branches alone. It never throws: a cleanup failure must neither stop the batch nor
     * replace a cancellation that is already on its way out. The store swallows some of its own IO
     * failures, so looking again is the only honest confirmation.
     */
    private fun discardSources(pdfPath: String, thumbnailPath: String?): Int =
        listOfNotNull(pdfPath, thumbnailPath).count { path ->
            try {
                documentStore.deleteArtifact(path)
                documentStore.exists(path)
            } catch (_: Exception) {
                true
            }
        }

    private inner class RestoreTally {
        var restored = 0
        var skipped = 0
        var failed = 0
        var followUpFailed = 0
        var unfiled = 0
        var ocrNotQueued = 0
        var leftoverSources = 0

        fun logIssues() {
            if (followUpFailed > 0) {
                privacyLogger.warn(
                    code = SafeErrorCode.of("auto_restore_follow_up_failed"),
                    metadata = PrivacyMetadata.of(
                        "unfiledCount" to PrivacySafeString.safe(unfiled.toString()),
                        "ocrNotQueuedCount" to PrivacySafeString.safe(ocrNotQueued.toString())
                    )
                )
            }
            if (leftoverSources > 0) {
                privacyLogger.warn(
                    code = SafeErrorCode.of("auto_restore_source_cleanup_failed"),
                    metadata = PrivacyMetadata.of(
                        "leftoverCount" to PrivacySafeString.safe(leftoverSources.toString())
                    )
                )
            }
        }
    }
}
