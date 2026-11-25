package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.artifact.OcrResultWriteLocks
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrRequestState
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * A document's OCR status, its result and the stored layout (SEC2j moved the role out of
 * `DocumentsRepositoryImpl`, which was at its constructor dependency limit).
 *
 * The result write owns the `document_<id>_<kind>.bdtxt` files of a living document: it is their
 * only writer, and it holds the document in [LiveOcrResultWrites] from before the first file until
 * the files are settled, so the orphan text sweep never decides about a file it may still commit.
 * Since SEC2k only one result write per document runs at a time ([OcrResultWriteLocks]); since
 * SEC2l a status write for the document takes the same lock, and since SEC2n so does the
 * conditional request after a post-scan review ([requestOcrIf]).
 */
@Singleton
class DocumentOcrStateImpl @Inject constructor(
    private val dao: DocumentsDao,
    private val artifactDao: DocumentOcrArtifactDao,
    private val documentStore: SecureDocumentStore,
    private val artifactPaths: DocumentArtifactPaths,
    private val liveWrites: LiveOcrResultWrites,
    private val dispatchers: CoroutineDispatchers,
    private val clock: Clock,
    private val privacyLogger: PrivacyLogger
) : DocumentOcrState {

    // One per process: this class is the @Singleton writer (LiveOcrResultWritesBindingContractTest).
    private val writeLocks = OcrResultWriteLocks()

    override suspend fun getReadyOcrLayoutJson(id: Long): String? = withContext(dispatchers.io) {
        artifactDao.getByDocumentId(id)
            ?.takeIf { it.status == DocumentOcrArtifactStatus.READY }
            ?.layoutJson
            ?.let { artifactPaths.ocrTextValue(it) }
            ?.let(documentStore::readTextArtifact)
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * OCR starts while a scan is still a PostScan draft, so a Save, rename or folder move routinely
     * lands while it runs. The write therefore names only the OCR columns and never reads the row.
     *
     * SEC2l: it takes the document's result write lock, so it enters the DAO only after a result write
     * holding the lock has released it. The lock orders the two writes; it does not reject a late
     * write of an older run.
     */
    override suspend fun updateOcrStatus(id: Long, text: String?, status: OcrStatus) {
        // Not reentrant: nothing inside a result write's lock calls back into this method.
        writeLocks.withLock(id) {
            // A free lock does not suspend, so it never checks the caller's cancellation by itself.
            currentCoroutineContext().ensureActive()
            dao.updateOcrStatus(id, text, status, clearAnalysis = status != OcrStatus.DONE)
        }
    }

    /**
     * SEC2n: the read, the decision and the `PENDING` write all happen under the document's lock, so
     * a worker's `PROCESSING` or a committed `DONE` lands either before the read, and is seen, or
     * after the write. A read that fails or finds no row is handed on as `null`, which the caller's
     * rule (C3) counts as "start OCR".
     *
     * Cancellation boundary: waiting for the lock, the read and [shouldRequest] stay cancellable,
     * so a cancelled caller writes and requests nothing. From a `true` decision on, the `PENDING`
     * write, [request] and the failure fallback run `NonCancellable`, so a cancellation can never
     * separate a committed `PENDING` from the scheduler call. `FAILED` goes straight to the DAO:
     * [updateOcrStatus] would wait for the lock this block holds (not reentrant). The caller's
     * cancellation is handed on after the lock is released.
     */
    override suspend fun requestOcrIf(
        id: Long,
        shouldRequest: (OcrRequestState?) -> Boolean,
        request: () -> Unit,
        onRequestFailed: (Throwable) -> Unit
    ) {
        writeLocks.withLock(id) {
            // A free lock does not suspend, so it never checks the caller's cancellation by itself.
            currentCoroutineContext().ensureActive()
            val row = suspendRunCatching { dao.getOcrRequestRow(id) }.getOrNull()
            // The read stays cancellable even when it returns normally.
            currentCoroutineContext().ensureActive()
            val current = row?.let { OcrRequestState(it.ocrStatus, !it.extractedText.isNullOrBlank()) }
            if (shouldRequest(current)) {
                withContext(NonCancellable) {
                    // Under NonCancellable this coroutine counts as active, so every failure, a
                    // cancellation that is not the caller's included, is reported and marked FAILED.
                    suspendRunCatching {
                        dao.updateOcrStatus(id, null, OcrStatus.PENDING, clearAnalysis = true)
                        request()
                    }.onFailure { error ->
                        onRequestFailed(error)
                        suspendRunCatching {
                            dao.updateOcrStatus(id, null, OcrStatus.FAILED, clearAnalysis = true)
                        }
                    }
                }
            }
        }
        // On the same dispatcher the block above returns normally even when the caller was
        // cancelled meanwhile; this check hands that cancellation on.
        currentCoroutineContext().ensureActive()
    }

    /**
     * The new text files are written first, the row second, and which files go is decided by whether
     * the row was written, never by whether an exception arrived. Room can commit and still report
     * the caller's cancellation on the way out; treated as a failure, that deleted the files the row
     * had just been given and kept the earlier ones nobody names any more. So the write runs
     * `NonCancellable` and records its own outcome inside the block, the files are settled from that,
     * and the cancellation reaches the caller after them.
     *
     * A file that a settle cannot delete never fails the result: it is counted in one log line, and
     * the orphan text sweep takes it once this write is no longer live (SEC2j).
     */
    override suspend fun updateOcrSuccessWithArtifact(
        id: Long,
        text: String,
        category: String?,
        suggestedName: String?,
        analysisType: String?,
        analysisIssuer: String?,
        analysisDate: String?,
        analysisConfidence: Float?,
        analysisSignalFingerprint: String?,
        namingFinalPrivacyBand: PrivacySafetyBand?,
        namingSuppressedFieldCount: Int,
        suggestedNameBasis: SuggestedNameBasis?,
        artifact: OcrArtifactWrite
    ) {
        // Before the first file exists: a sweep that misses this registration cannot have listed one.
        // A write waiting for the document's lock counts as live, which only makes the sweep skip it.
        liveWrites.register(id)
        try {
            // SEC2k: held from reading the earlier result until the files are settled. Overlapping
            // writes otherwise share a freed text file name and delete a file a newer row names.
            // The block never calls updateOcrStatus: the lock is not reentrant (SEC2l).
            writeLocks.withLock(id) {
                val now = clock.millis()
                val previousArtifact = artifactDao.getByDocumentId(id)
                val newArtifactRefs = mutableListOf<String>()
                fun secureText(kind: SecureTextArtifactKind, text: String): String =
                    documentStore.saveTextArtifact(id, kind, text)?.also { newArtifactRefs += it }
                        ?: error("Failed to secure OCR text artifact")

                var committed = false
                suspend fun settleFiles() = withContext(NonCancellable) {
                    val kept = if (committed) {
                        deleteStoredOcrArtifactRefs(previousArtifact)
                    } else {
                        newArtifactRefs.count { ref -> !deleteTextArtifact(ref) }
                    }
                    if (kept > 0) {
                        privacyLogger.warn(
                            SafeErrorCode.of("ocr_result_file_delete_failed"),
                            PrivacyMetadata.of("count" to PrivacySafeString.count(kept))
                        )
                    }
                }

                try {
                    val artifactEntity = artifact.toEntity(documentId = id, now = now, secureText = ::secureText)
                    // The last point where a cancellation still stops the write.
                    currentCoroutineContext().ensureActive()
                    withContext(NonCancellable) {
                        dao.updateOcrSuccessWithArtifact(
                            id = id,
                            text = text,
                            category = category,
                            suggestedName = suggestedName,
                            analysisType = analysisType,
                            analysisIssuer = analysisIssuer,
                            analysisDate = analysisDate,
                            analysisConfidence = analysisConfidence,
                            analysisSignalFingerprint = analysisSignalFingerprint,
                            namingFinalPrivacyBand = namingFinalPrivacyBand?.name,
                            namingSuppressedFieldCount = namingSuppressedFieldCount.coerceAtLeast(0),
                            suggestedNameBasis = suggestedNameBasis?.name,
                            artifact = artifactEntity
                        )
                        committed = true
                    }
                } catch (failure: Throwable) {
                    settleFiles()
                    throw failure
                }
                settleFiles()
            }
        } finally {
            liveWrites.unregister(id)
        }
        currentCoroutineContext().ensureActive()
    }

    /** The documents whose OCR write lock is held or waited on by a result or status write; for tests. */
    internal fun resultWriteLockEntries(): Int = writeLocks.entryCount()

    private fun OcrArtifactWrite.toEntity(
        documentId: Long,
        now: Long,
        secureText: (SecureTextArtifactKind, String) -> String
    ): DocumentOcrArtifactEntity =
        DocumentOcrArtifactEntity(
            documentId = documentId,
            status = status,
            errorCode = errorCode,
            needsReprocess = needsReprocess,
            lastProcessedAt = lastProcessedAt,
            sourceKind = sourceKind,
            engine = engine,
            engineVersion = engineVersion,
            artifactVersion = artifactVersion,
            layoutVersion = layoutVersion,
            readingOrderVersion = readingOrderVersion,
            derivedTextVersion = derivedTextVersion,
            layoutHash = layoutHash,
            extractedTextHash = extractedTextHash,
            qualitySummaryJson = qualitySummaryJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_QUALITY_SUMMARY, it) },
            layoutJson = layoutJson?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_LAYOUT, it) },
            extractedTextSnapshot = extractedTextSnapshot?.takeIf { it.isNotBlank() }
                ?.let { secureText(SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, it) },
            createdAt = now,
            updatedAt = now
        )

    /**
     * Deletes the stored OCR text artifacts of [entity], whichever shape their columns hold, and
     * counts the files that stay. A column that resolves to nothing -- a materialised ref, whose
     * file the registry owns -- is left alone rather than deleted through a value this class can no
     * longer locate.
     */
    private suspend fun deleteStoredOcrArtifactRefs(entity: DocumentOcrArtifactEntity?): Int =
        listOf(entity?.qualitySummaryJson, entity?.layoutJson, entity?.extractedTextSnapshot)
            .count { stored -> !deleteTextArtifact(artifactPaths.ocrTextValue(stored)) }

    /** A throw counts as a file that stays: settling never fails the result. */
    private fun deleteTextArtifact(ref: String?): Boolean =
        runCatchingNonSuspending { documentStore.deleteTextArtifact(ref) }.getOrDefault(false)
}
