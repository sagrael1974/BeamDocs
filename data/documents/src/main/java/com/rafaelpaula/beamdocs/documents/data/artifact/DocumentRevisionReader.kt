package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedDocumentPayloadStore
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * Reads the committed editing state of one document: which revision, from which source, and the
 * decrypted elements payload and signature snapshot it owns.
 *
 * One row read decides every ref, so the bytes always belong to the revision reported. An edited
 * revision whose payload or snapshot cannot be read is [CommittedRevisionRead.Unreadable], never an
 * empty edit: opening it as empty would let the next save silently drop the committed elements.
 *
 * **Dispatcher:** owns [CoroutineDispatchers.io] for the registry lookups and decryption.
 */
@Singleton
class DocumentRevisionReader internal constructor(
    private val access: DocumentPdfAccess,
    private val registry: ArtifactRegistry,
    private val readPayload: (storageKey: String, kind: EncryptedPayloadKind) -> ByteArray?,
    private val dispatchers: CoroutineDispatchers
) : RevisionAssetReader {

    @Inject
    constructor(
        access: DocumentPdfAccess,
        registry: ArtifactRegistry,
        payloads: EncryptedDocumentPayloadStore,
        dispatchers: CoroutineDispatchers
    ) : this(access, registry, payloads::read, dispatchers)

    /**
     * The full read for the editor load and the revision save: the decrypted editing payload and
     * signature snapshot of the committed revision.
     *
     * Ownership of the bytes passes to the caller only when a [CommittedRevisionRead.Read] is
     * returned; they are then intact and the caller's to wipe. Every other exit zeroes every buffer
     * this read decrypted before it leaves: an unreadable signature snapshot, a throwing or cancelled
     * signature lookup, and a caller cancelled after the IO block finished, when `withContext` drops
     * the result at its exit. The exception or cancellation propagates unchanged.
     */
    suspend fun read(documentId: Long): CommittedRevisionRead {
        // Written on the IO context, read here only after `withContext` has completed its block.
        val decrypted = ArrayList<ByteArray>(2)
        try {
            return withContext(dispatchers.io) {
                val snapshot = access.revisionSnapshot(documentId)
                    ?: return@withContext CommittedRevisionRead.Unreadable
                val elements = snapshot.elements ?: return@withContext CommittedRevisionRead.Read(
                    CommittedRevision(
                        snapshot.revision, snapshot.source, elements = null, signature = null, signaturePng = null
                    )
                )
                val payload = bytesOf(elements, EncryptedPayloadKind.EDITING_ELEMENTS)
                    ?.also { decrypted += it }
                    ?: return@withContext CommittedRevisionRead.Unreadable
                val signaturePng = snapshot.signature?.let { signature ->
                    bytesOf(signature, EncryptedPayloadKind.SIGNATURE_SNAPSHOT)?.also { decrypted += it } ?: run {
                        payload.fill(0)
                        return@withContext CommittedRevisionRead.Unreadable
                    }
                }
                CommittedRevisionRead.Read(
                    CommittedRevision(snapshot.revision, snapshot.source, payload, snapshot.signature, signaturePng)
                )
            }
        } catch (failure: Throwable) {
            decrypted.forEach { it.fill(0) }
            throw failure
        }
    }

    /**
     * The layout-only read (page tools R3c): the snapshot and the decrypted editing payload, never
     * the signature snapshot. [block] classifies the payload (`null` when the source is current) on
     * the same IO context and returns only the layout outcome, so no copy of the bytes can leave;
     * the payload is wiped in `finally` before any result crosses back to the caller. A missing or
     * malformed row, or a referenced payload that does not read, is [CommittedPageLayout.Unknown]
     * without calling [block].
     */
    suspend fun withLayoutPayload(
        documentId: Long,
        block: (revision: Long, source: DocumentPdfRef, payload: ByteArray?) -> CommittedPageLayout
    ): CommittedPageLayout = withContext(dispatchers.io) {
        val snapshot = access.revisionSnapshot(documentId) ?: return@withContext CommittedPageLayout.Unknown
        val elements = snapshot.elements ?: return@withContext block(snapshot.revision, snapshot.source, null)
        val payload = bytesOf(elements, EncryptedPayloadKind.EDITING_ELEMENTS)
            ?: return@withContext CommittedPageLayout.Unknown
        try {
            block(snapshot.revision, snapshot.source, payload)
        } finally {
            payload.fill(0)
        }
    }

    override suspend fun elements(ref: DocumentTextArtifactRef): ByteArray? = withContext(dispatchers.io) {
        bytesOf(ref, EncryptedPayloadKind.EDITING_ELEMENTS)
    }

    override suspend fun signature(ref: DocumentThumbnailRef): ByteArray? = withContext(dispatchers.io) {
        bytesOf(ref, EncryptedPayloadKind.SIGNATURE_SNAPSHOT)
    }

    private suspend fun bytesOf(ref: ArtifactRef, kind: EncryptedPayloadKind): ByteArray? {
        val record = registry.recordOf(ref)?.takeIf { it.state != ArtifactState.DELETED } ?: return null
        val storageKey = record.storageKey ?: return null
        return readPayload(storageKey, kind)
    }
}

/**
 * Decrypted owned assets named by a revision snapshot taken earlier, for a reader inside
 * [ArtifactReaderGate]: the refs come from the snapshot, never from a second row read, so the bytes
 * belong to the revision the snapshot described. `null` means unreadable; the caller wipes the bytes.
 */
interface RevisionAssetReader {
    suspend fun elements(ref: DocumentTextArtifactRef): ByteArray?
    suspend fun signature(ref: DocumentThumbnailRef): ByteArray?
}

sealed interface CommittedRevisionRead {
    data class Read(val revision: CommittedRevision) : CommittedRevisionRead
    /** Missing document, malformed row or unreadable owned asset. */
    data object Unreadable : CommittedRevisionRead
}

/** [elements] is `null` exactly when the source is current; then there is nothing to reopen. */
class CommittedRevision(
    val revision: Long,
    val source: DocumentPdfRef,
    val elements: ByteArray?,
    val signature: DocumentThumbnailRef?,
    val signaturePng: ByteArray?
) {
    override fun toString(): String = "CommittedRevision(redacted)"
}
