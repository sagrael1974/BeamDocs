package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Publishes a new revision of an existing document: same row, same id, new current result.
 *
 * The bytes go through [DocumentArtifactCommitter] — reserved and journalled, copied, then owned by
 * the row in one transaction — so an interrupted save is finished by the journal recovery it already
 * has. Inside that same transaction the row is re-read and must still be the revision the save
 * started from; anything else is [DocumentRevisionOutcome.Stale] and nothing is published.
 *
 * What the new revision replaces — the previous current PDF, payload, signature snapshot and current
 * thumbnail — is retired through [ArtifactRetirement], the route a deletion takes: journalled and
 * moved to `DELETED` in the publishing transaction, removed afterwards. The source PDF is never
 * part of it. The thumbnail is always replaced, never moved: a reset renders the source again, so
 * no column has to change owners.
 *
 * The caller's source files stay the caller's on every failing exit, exactly as with
 * [DocumentArtifactCommitter.commit]. After the commit they are deleted.
 */
@Singleton
class DocumentRevisionCommitter internal constructor(
    private val artifacts: DocumentArtifactCommitter,
    private val rows: DocumentRevisionRows,
    private val retirement: ArtifactRetirement,
    private val writePayload: (storageKey: String, kind: EncryptedPayloadKind, bytes: ByteArray) -> Boolean
) {

    @Inject
    constructor(
        artifacts: DocumentArtifactCommitter,
        rows: DocumentRevisionRows,
        payloads: EncryptedDocumentPayloadStore,
        intentStore: LegacyDeletionIntentStore,
        journalRecovery: ArtifactCommitJournalRecovery,
        legacyRecovery: LegacyArtifactDeletionRecovery,
        readers: ArtifactReaderGate,
        materialization: ArtifactMaterializationScheduler
    ) : this(
        artifacts = artifacts,
        rows = rows,
        retirement = ArtifactRetirement(intentStore, journalRecovery, legacyRecovery, readers, materialization) {
            UUID.randomUUID().toString()
        },
        writePayload = payloads::write
    )

    suspend fun commit(request: DocumentRevisionCommit): DocumentRevisionOutcome {
        val row = rows.read(request.documentId) ?: return DocumentRevisionOutcome.DocumentMissing
        if (!row.isValid) return DocumentRevisionOutcome.Failed
        if (row.revision != request.expectedRevision) return DocumentRevisionOutcome.Stale
        val output = request.output
        val keepsSignature = output is DocumentRevisionOutput.Edited && output.signature is RevisionSignature.Keep
        if (keepsSignature && row.signatureRef == null) return DocumentRevisionOutcome.Stale

        val revision = row.revision + 1
        // A legacy thumbnail whose intent cannot be written would be left with nothing to sweep it,
        // so the save fails and the previous revision keeps it. The plan took back its own payloads.
        val plan = try {
            retirement.plan(
                typedArtifacts = listOfNotNull(
                    row.currentPdf,
                    row.payload,
                    row.signature.takeUnless { keepsSignature },
                    row.thumbnail
                ),
                legacyArtifacts = listOfNotNull(row.legacyThumbnail)
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return DocumentRevisionOutcome.Failed
        }
        val layout = SourceLayout(output, row, revision)
        var stale = false
        var published = false
        val result = try {
            artifacts.commitArtifacts(layout.sources) { refs ->
                published = rows.publishWithinTransaction(
                    expected = row,
                    publication = layout.publication(refs, request.clearsSignatureRequest),
                    retirement = plan
                )
                if (published) revision else {
                    stale = true
                    null
                }
            }
        } catch (cancellation: CancellationException) {
            // The commit step is not cancellable once started, so a publication that ran and a
            // cancellation that still arrives mean the revision committed on the way out.
            if (published) finishRetirement(plan) else retirement.discard(listOf(plan))
            throw cancellation
        } catch (_: Exception) {
            retirement.discard(listOf(plan))
            return DocumentRevisionOutcome.Failed
        }

        return when (result) {
            is DocumentCommitResult.Committed -> {
                finishRetirement(plan)
                DocumentRevisionOutcome.Committed(result.value)
            }
            is DocumentCommitResult.Failed -> {
                retirement.discard(listOf(plan))
                if (stale) DocumentRevisionOutcome.Stale else DocumentRevisionOutcome.Failed
            }
        }
    }

    private suspend fun finishRetirement(plan: ArtifactRetirementPlan) = withContext(NonCancellable) {
        retirement.retireTyped(plan)
        retirement.runPendingLegacy(listOf(plan))
    }

    /** Which source sits at which ref index, so the row gets each ref in its own column. */
    private inner class SourceLayout(
        output: DocumentRevisionOutput,
        private val row: DocumentRevisionRow,
        private val revision: Long
    ) {
        val sources = mutableListOf<CommitArtifactSource>()
        private var pdfIndex = -1
        private var thumbnailIndex = -1
        private var signatureIndex = -1
        private var payloadIndex = -1

        init {
            when (output) {
                is DocumentRevisionOutput.Reset -> addThumbnail(output.thumbnailSourcePath)
                is DocumentRevisionOutput.Edited -> {
                    pdfIndex = add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, output.currentPdfSourcePath))
                    addThumbnail(output.thumbnailSourcePath)
                    val signature = output.signature
                    if (signature is RevisionSignature.New) {
                        signatureIndex = add(
                            CommitArtifactSource.EncryptedBytes(ArtifactKind.DOCUMENT_THUMBNAIL) { key, _ ->
                                writePayload(key, EncryptedPayloadKind.SIGNATURE_SNAPSHOT, signature.pngBytes)
                            }
                        )
                    }
                    payloadIndex = add(
                        CommitArtifactSource.EncryptedBytes(ArtifactKind.DOCUMENT_TEXT_ARTIFACT) { key, refs ->
                            val bytes = output.payload(revision, signatureOf(refs)) ?: return@EncryptedBytes false
                            try {
                                writePayload(key, EncryptedPayloadKind.EDITING_ELEMENTS, bytes)
                            } finally {
                                bytes.fill(0)
                            }
                        }
                    )
                }
            }
        }

        fun publication(refs: List<ArtifactRef>, clearsSignatureRequest: Boolean) = RevisionPublication(
            revision = revision,
            currentPdf = refs.at(pdfIndex) as DocumentPdfRef?,
            payload = refs.at(payloadIndex) as DocumentTextArtifactRef?,
            signature = signatureOf(refs),
            thumbnail = refs.at(thumbnailIndex) as DocumentThumbnailRef?,
            clearsSignatureRequest = clearsSignatureRequest
        )

        private fun signatureOf(refs: List<ArtifactRef>): DocumentThumbnailRef? = when {
            signatureIndex >= 0 -> refs[signatureIndex] as DocumentThumbnailRef
            payloadIndex >= 0 && keeps -> row.signatureRef
            else -> null
        }

        private val keeps: Boolean =
            output is DocumentRevisionOutput.Edited && output.signature is RevisionSignature.Keep

        private fun addThumbnail(path: String?) {
            path?.let { thumbnailIndex = add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it)) }
        }

        private fun add(source: CommitArtifactSource): Int {
            sources += source
            return sources.lastIndex
        }

        private fun List<ArtifactRef>.at(index: Int): ArtifactRef? = if (index >= 0) this[index] else null
    }
}

/** One save of an existing document, starting from [expectedRevision]. */
class DocumentRevisionCommit(
    val documentId: Long,
    val expectedRevision: Long,
    val output: DocumentRevisionOutput,
    /** The committed elements include a signature, so the document no longer waits for one. */
    val clearsSignatureRequest: Boolean
) {
    override fun toString(): String = "DocumentRevisionCommit(redacted)"
}

sealed interface DocumentRevisionOutput {
    /** Every element was removed: the source becomes current again. */
    class Reset(val thumbnailSourcePath: String?) : DocumentRevisionOutput {
        override fun toString(): String = "DocumentRevisionOutput.Reset(redacted)"
    }

    /**
     * A stamped current PDF rendered from the source. [payload] encodes the elements for the
     * revision being published, naming the signature snapshot it ends up with; `null` refuses.
     */
    class Edited(
        val currentPdfSourcePath: String,
        val thumbnailSourcePath: String?,
        val signature: RevisionSignature,
        val payload: (revision: Long, signature: DocumentThumbnailRef?) -> ByteArray?
    ) : DocumentRevisionOutput {
        override fun toString(): String = "DocumentRevisionOutput.Edited(redacted)"
    }
}

sealed interface RevisionSignature {
    data object None : RevisionSignature

    /** The committed snapshot is still the one on the page. */
    data object Keep : RevisionSignature

    /** A signature newly placed in this session, owned from now on by the document. */
    class New(val pngBytes: ByteArray) : RevisionSignature {
        override fun toString(): String = "RevisionSignature.New(redacted)"
    }
}

sealed interface DocumentRevisionOutcome {
    data class Committed(val revision: Long) : DocumentRevisionOutcome
    /** The document changed since the save started; nothing was published. */
    data object Stale : DocumentRevisionOutcome
    data object DocumentMissing : DocumentRevisionOutcome
    /** Nothing was published and the previous revision is untouched; the save may be retried. */
    data object Failed : DocumentRevisionOutcome
}

/** The revision state of one row, read before a save and re-checked inside its transaction. */
class DocumentRevisionRow(
    val documentId: Long,
    val revision: Long,
    val isValid: Boolean,
    val signatureRef: DocumentThumbnailRef?,
    val currentPdf: TypedArtifactDeletion?,
    val payload: TypedArtifactDeletion?,
    val signature: TypedArtifactDeletion?,
    val thumbnail: TypedArtifactDeletion?,
    val legacyThumbnail: LegacyArtifactTarget?,
    /** Opaque equality token of the persisted columns; only the row store reads it. */
    internal val fingerprint: Any
) {
    override fun toString(): String = "DocumentRevisionRow(redacted)"
}

class RevisionPublication(
    val revision: Long,
    val currentPdf: DocumentPdfRef?,
    val payload: DocumentTextArtifactRef?,
    val signature: DocumentThumbnailRef?,
    val thumbnail: DocumentThumbnailRef?,
    val clearsSignatureRequest: Boolean
) {
    override fun toString(): String = "RevisionPublication(redacted)"
}

/** Reads a row's revision state and publishes a revision inside the committing transaction. */
interface DocumentRevisionRows {
    suspend fun read(documentId: Long): DocumentRevisionRow?

    /**
     * Runs inside the commit transaction. Returns `false`, writing nothing, when the row no longer
     * matches [expected]; otherwise writes [publication] and journals [retirement] together.
     */
    suspend fun publishWithinTransaction(
        expected: DocumentRevisionRow,
        publication: RevisionPublication,
        retirement: ArtifactRetirementPlan
    ): Boolean
}
