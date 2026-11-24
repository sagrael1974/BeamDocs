package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

/**
 * A revision save, proved without a device: the row keeps its id, owns exactly the artifacts of the
 * revision it publishes, and every superseded artifact is taken back while the source never is.
 * `RoomDocumentRevisionRowsTest` (androidTest) proves the transaction itself.
 */
class DocumentRevisionCommitterTest {

    private val dispatcher = StandardTestDispatcher()
    private val database = FakeArtifactCommitDatabase(clock = { NOW })
    private val documentStore = FakeSecureDocumentStore()
    private val rows = FakeRevisionRows()
    private val payloads = mutableMapOf<String, Pair<EncryptedPayloadKind, ByteArray>>()
    private var payloadWrites = true
    private var minted = 0
    private val readers = ArtifactReaderGate()
    private var backgroundPasses = 0

    private val recovery = ArtifactCommitJournalRecovery(
        liveIntents = database.liveIntents,
        journal = database,
        documentStore = documentStore,
        dispatchers = dispatchers(),
        clock = { NOW },
        graceWindowMillis = 0L,
        readers = readers
    )
    private val artifacts = DocumentArtifactCommitter(
        liveIntents = database.liveIntents,
        store = database,
        recovery = recovery,
        documentStore = documentStore,
        dispatchers = dispatchers(),
        intentIds = { "commit-${++minted}" }
    )
    private val committer = DocumentRevisionCommitter(
        artifacts = artifacts,
        rows = rows,
        retirement = ArtifactRetirement(
            recovery,
            readers,
            object : ArtifactMaterializationScheduler {
                override fun enqueue() {
                    backgroundPasses++
                }
            }
        ) { "retire-${++minted}" },
        writePayload = { key, kind, bytes ->
            if (payloadWrites) {
                payloads[key] = kind to bytes.copyOf()
                documentStore.produce(documentStore.artifactPath(key, kind.artifactKind))
            }
            payloadWrites
        }
    )

    @Test
    fun `a first text-only save keeps the id and replaces only the current thumbnail`() = runTest(dispatcher) {
        val sourceThumbnail = seedThumbnail()
        documentStore.produce(CURRENT_PDF)
        documentStore.produce(CURRENT_THUMBNAIL)
        var payloadRevision = -1L

        val outcome = committer.commit(
            edited(RevisionSignature.None, thumbnail = CURRENT_THUMBNAIL) { revision, signature ->
                payloadRevision = revision
                assertNull(signature)
                ELEMENTS.copyOf()
            }
        )

        assertEquals(DocumentRevisionOutcome.Committed(1), outcome)
        assertEquals(1L, payloadRevision)
        val row = rows.row
        assertEquals(1L, row.revision)
        assertTrue(row.currentPdf != null && row.payload != null && row.thumbnail != null)
        assertNull(row.signature)
        assertEquals(EncryptedPayloadKind.EDITING_ELEMENTS, payloads.values.single().first)
        assertTrue("the encrypted payload holds the encoded elements", payloads.values.single().second.contentEquals(ELEMENTS))
        assertRetired(sourceThumbnail)
        assertTrue(documentStore.deleted.containsAll(listOf(CURRENT_PDF, CURRENT_THUMBNAIL)))
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a new signature becomes a document-owned snapshot named by the payload`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        var named: DocumentThumbnailRef? = null

        val outcome = committer.commit(
            edited(RevisionSignature.New(PNG), clearsSignatureRequest = true) { _, signature ->
                named = signature
                ELEMENTS.copyOf()
            }
        )

        assertEquals(DocumentRevisionOutcome.Committed(1), outcome)
        assertEquals(named, rows.row.signature)
        assertTrue(rows.lastPublication!!.clearsSignatureRequest)
        val snapshot = payloads.values.single { it.first == EncryptedPayloadKind.SIGNATURE_SNAPSHOT }
        assertTrue(snapshot.second.contentEquals(PNG))
    }

    @Test
    fun `a repeated save keeps the signature snapshot and retires the previous revision`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })
        val first = rows.row
        documentStore.produce(CURRENT_PDF)

        var named: DocumentThumbnailRef? = null
        val outcome = committer.commit(
            edited(RevisionSignature.Keep, expectedRevision = 1) { _, signature ->
                named = signature
                ELEMENTS.copyOf()
            }
        )

        assertEquals(DocumentRevisionOutcome.Committed(2), outcome)
        assertEquals(first.signature, rows.row.signature)
        assertEquals(first.signature, named)
        assertRetired(first.currentPdf!!, first.payload!!)
        assertFalse(first.signature!! in database.retiredRefs())
    }

    @Test
    fun `removing every element restores the source as current and still advances`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })
        val edited = rows.row
        documentStore.produce(CURRENT_THUMBNAIL)

        val outcome = committer.commit(
            DocumentRevisionCommit(DOCUMENT_ID, 1, DocumentRevisionOutput.Reset(CURRENT_THUMBNAIL), false)
        )

        assertEquals(DocumentRevisionOutcome.Committed(2), outcome)
        val row = rows.row
        assertEquals(2L, row.revision)
        assertNull(row.currentPdf)
        assertNull(row.payload)
        assertNull(row.signature)
        assertTrue(row.thumbnail != null)
        assertRetired(edited.currentPdf!!, edited.payload!!, edited.signature!!)
    }

    @Test
    fun `a save started from another revision publishes nothing`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)

        val outcome = committer.commit(edited(RevisionSignature.None, expectedRevision = 3) { _, _ -> ELEMENTS })

        assertEquals(DocumentRevisionOutcome.Stale, outcome)
        assertTrue(database.states().isEmpty())
        assertTrue(documentStore.exists(CURRENT_PDF))
    }

    @Test
    fun `a row that changed before the transaction rolls every reserved artifact back`() = runTest(dispatcher) {
        val sourceThumbnail = seedThumbnail()
        documentStore.produce(CURRENT_PDF)
        rows.changeBeforePublish = true

        val outcome = committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Stale, outcome)
        assertEquals(0L, rows.row.revision)
        assertEquals(sourceThumbnail, rows.row.thumbnail)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states().take(1))
        assertTrue("every reserved ref is taken back", database.states().drop(1).all { it == ArtifactState.DELETED })
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft().filterNot { it.endsWith(sourceThumbnail.id.value) })
        assertTrue("the caller still owns its output", documentStore.exists(CURRENT_PDF))
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a payload that cannot be written leaves the committed revision untouched`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
        val committed = rows.row
        documentStore.produce(CURRENT_PDF)
        payloadWrites = false

        val outcome = committer.commit(edited(RevisionSignature.None, expectedRevision = 1) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Failed, outcome)
        assertSame(committed, rows.row)
        assertFalse(committed.currentPdf!! in database.retiredRefs())
        assertFalse(committed.payload!! in database.retiredRefs())
        assertTrue(documentStore.exists(CURRENT_PDF))
    }

    @Test
    fun `cancellation inside the transaction propagates and publishes nothing`() = runTest(dispatcher) {
        rows.failPublishWith = CancellationException("left the screen")
        documentStore.produce(CURRENT_PDF)

        try {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
            fail("cancellation must reach the caller")
        } catch (_: CancellationException) {
        }

        assertEquals(0L, rows.row.revision)
        assertTrue(database.states().all { it == ArtifactState.DELETED })
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `cancellation after the publication committed still finishes the retirement`() = runTest(dispatcher) {
        val previousThumbnail = seedThumbnail()
        documentStore.produce(CURRENT_PDF)
        lateinit var caller: Job
        rows.onPublished = { caller.cancel() }

        caller = launch {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(1L, rows.row.revision)
        assertRetired(previousThumbnail)
        assertEquals(emptyList<String>(), database.openIntents())
    }

    /**
     * SEC2h-0 sibling audit: a reset without a thumbnail adopts nothing, so it takes the committer's
     * short path, where the store can commit and still hand the caller its cancellation. What the
     * retirement then takes back is only what the published row superseded.
     */
    @Test
    fun `a reset without a thumbnail cancelled after its commit retires only what it superseded`() =
        runTest(dispatcher) {
            documentStore.produce(CURRENT_PDF)
            committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })
            val edited = rows.row
            lateinit var caller: Job
            rows.onPublished = { caller.cancel() }

            caller = launch {
                committer.commit(
                    DocumentRevisionCommit(DOCUMENT_ID, 1, DocumentRevisionOutput.Reset(null), false)
                )
            }
            caller.join()

            assertTrue(caller.isCancelled)
            assertEquals(2L, rows.row.revision)
            assertRetired(edited.currentPdf!!, edited.payload!!, edited.signature!!)
            assertTrue(
                "nothing the committed row owns is retired",
                database.retiredRefs().none { retired -> ArtifactRefCodec.encode(retired) in database.ownerColumns }
            )
            assertEquals(emptyList<String>(), database.openIntents())
        }

    /**
     * The other half of the same audit: the publication ran but its transaction rolled back, and a
     * cancellation reached the caller. The `published` flag is set inside the row callback, so the
     * retirement still runs - and the owner check inside each claim keeps every artifact the
     * unchanged row still owns.
     */
    @Test
    fun `a reset without a thumbnail whose publication rolled back retires nothing the row still owns`() =
        runTest(dispatcher) {
            documentStore.produce(CURRENT_PDF)
            committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })
            val edited = rows.row
            rows.onPublished = { throw CancellationException("stopped before the commit") }

            val thrown = runCatching {
                committer.commit(
                    DocumentRevisionCommit(DOCUMENT_ID, 1, DocumentRevisionOutput.Reset(null), false)
                )
            }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            listOfNotNull(edited.currentPdf, edited.payload, edited.signature).forEach { owned ->
                assertTrue("the transaction rolled back, so the row still owns $owned", ArtifactRefCodec.encode(owned) in database.ownerColumns)
                // Only the files are asserted: unlike Room, the fake does not roll the registry
                // states of a journalled retirement back with the transaction.
                assertTrue(
                    "$owned is still owned, so its file stays",
                    documentStore.exists(documentStore.artifactPath(storageKeyOf(owned), owned.kind))
                )
            }
        }

    /**
     * The retirement after a cancelled publication runs to its end: each step may suspend, and one
     * failed step neither stops the next nor replaces the caller's cancellation.
     */
    @Test
    fun `a failed retirement step after a cancelled publication does not stop the next one`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() })
        val first = rows.row
        documentStore.produce(CURRENT_PDF)
        lateinit var caller: Job
        var thrown: Throwable? = null
        rows.onPublished = {
            caller.cancel()
            database.beforeClaim = failingOnce(IOException("claim"))
        }

        caller = launch {
            thrown = runCatching {
                committer.commit(edited(RevisionSignature.Keep, expectedRevision = 1) { _, _ -> ELEMENTS.copyOf() })
            }.exceptionOrNull()
        }
        caller.join()

        assertTrue(thrown is CancellationException)
        assertEquals(2L, rows.row.revision)
        val previousFiles = listOf(first.currentPdf!!, first.payload!!)
            .map { documentStore.artifactPath(storageKeyOf(it), it.kind) }
        assertEquals("one step failed, the other still ran", 1, previousFiles.count(documentStore::exists))
        assertEquals("the failed one stays journalled for recovery", 1, database.openIntents().size)
    }

    /** The rollback of a cancelled save takes back every reserved artifact it can, one failure aside. */
    @Test
    fun `a failed rollback step of a cancelled save does not stop the next one`() = runTest(dispatcher) {
        documentStore.produce(CURRENT_PDF)
        lateinit var caller: Job
        rows.onPublish = {
            caller.cancel()
            database.beforeClaim = failingOnce(IOException("claim"))
        }
        rows.failPublishWith = IOException("publish")

        caller = launch {
            runCatching { committer.commit(edited(RevisionSignature.New(PNG)) { _, _ -> ELEMENTS.copyOf() }) }
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(0L, rows.row.revision)
        val states = database.states()
        assertTrue("a save that reserves several artifacts", states.size > 1)
        assertEquals("one step failed, the others still ran", listOf(ArtifactState.REGISTERED), states.filter { it != ArtifactState.DELETED })
        assertEquals("the failed one stays journalled for recovery", 1, database.openIntents().size)
    }

    @Test
    fun `a save while a reader is inside keeps the superseded files until the next pass`() = runTest(dispatcher) {
        val previousThumbnail = seedThumbnail()
        documentStore.produce(CURRENT_PDF)
        val previousPath = documentStore.artifactPath(storageKeyOf(previousThumbnail), previousThumbnail.kind)

        val outcome = readers.reading {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
        }

        assertEquals(DocumentRevisionOutcome.Committed(1), outcome)
        assertTrue("a reader may still open it", documentStore.exists(previousPath))
        assertEquals(1, backgroundPasses)
        assertEquals(1, database.openIntents().size)

        recovery.recover()

        assertRetired(previousThumbnail)
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `missing and malformed rows are refused before anything is reserved`() = runTest(dispatcher) {
        rows.valid = false
        assertEquals(DocumentRevisionOutcome.Failed, committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS }))
        rows.exists = false
        assertEquals(DocumentRevisionOutcome.DocumentMissing, committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS }))
        assertEquals(
            "keeping a signature the row does not own is a stale save",
            DocumentRevisionOutcome.Stale,
            run {
                rows.exists = true
                rows.valid = true
                committer.commit(edited(RevisionSignature.Keep) { _, _ -> ELEMENTS })
            }
        )
        assertTrue(database.states().isEmpty())
    }

    private fun edited(
        signature: RevisionSignature,
        expectedRevision: Long = 0,
        clearsSignatureRequest: Boolean = false,
        thumbnail: String? = null,
        payload: (Long, DocumentThumbnailRef?) -> ByteArray?
    ) = DocumentRevisionCommit(
        documentId = DOCUMENT_ID,
        expectedRevision = expectedRevision,
        output = DocumentRevisionOutput.Edited(CURRENT_PDF, thumbnail, signature, payload),
        clearsSignatureRequest = clearsSignatureRequest
    )

    /** The thumbnail an ordinary document starts with, committed the production way. */
    private suspend fun seedThumbnail(): DocumentThumbnailRef {
        documentStore.produce(SOURCE_THUMBNAIL)
        var ref: DocumentThumbnailRef? = null
        artifacts.commitThumbnail(SOURCE_THUMBNAIL) { encoded ->
            ref = ArtifactRefCodec.decodeOrNull(encoded, ArtifactKind.DOCUMENT_THUMBNAIL) as DocumentThumbnailRef
            database.ownerColumns += encoded!!
            1L
        }
        rows.row = rows.row.copy(thumbnail = ref)
        return ref!!
    }

    private fun assertRetired(vararg refs: ArtifactRef) {
        refs.forEach { ref ->
            assertTrue("$ref must be retired", ref in database.retiredRefs())
            assertFalse(documentStore.exists(documentStore.artifactPath(storageKeyOf(ref), ref.kind)))
        }
    }

    private fun FakeArtifactCommitDatabase.retiredRefs(): Set<ArtifactRef> = rows.everOwned
        .filter { stateOf(it.id.value) == ArtifactState.DELETED }
        .toSet()

    private fun dispatchers() = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    /** Suspends at every claim, so a step that lost `NonCancellable` stops there; fails the first. */
    private fun failingOnce(failure: Exception): suspend (String) -> Unit {
        var failed = false
        return {
            yield()
            if (!failed) {
                failed = true
                throw failure
            }
        }
    }

    private fun storageKeyOf(ref: ArtifactRef) = "${ref.kind.token}-${ref.id.value}"

    private data class FakeRow(
        val revision: Long = 0,
        val currentPdf: ArtifactRef? = null,
        val payload: ArtifactRef? = null,
        val signature: DocumentThumbnailRef? = null,
        val thumbnail: DocumentThumbnailRef? = null
    )

    /**
     * The row and its owner columns. Publishing swaps which refs the fake database counts as owned,
     * which is what the journal recovery consults before it removes anything.
     */
    private inner class FakeRevisionRows : DocumentRevisionRows {
        var row = FakeRow()
        var exists = true
        var valid = true
        var changeBeforePublish = false
        var failPublishWith: Exception? = null
        var lastPublication: RevisionPublication? = null
        var lastRetirement: ArtifactRetirementPlan? = null
        var onPublished: (() -> Unit)? = null
        var onPublish: (() -> Unit)? = null
        val everOwned = mutableSetOf<ArtifactRef>()

        override suspend fun read(documentId: Long): DocumentRevisionRow? {
            if (!exists) return null
            val current = row
            return DocumentRevisionRow(
                documentId = DOCUMENT_ID,
                revision = current.revision,
                isValid = valid,
                signatureRef = current.signature,
                currentPdf = current.currentPdf?.let(::typed),
                payload = current.payload?.let(::typed),
                signature = current.signature?.let(::typed),
                thumbnail = current.thumbnail?.let(::typed),
                fingerprint = current
            )
        }

        override suspend fun publishWithinTransaction(
            expected: DocumentRevisionRow,
            publication: RevisionPublication,
            retirement: ArtifactRetirementPlan
        ): Boolean {
            onPublish?.invoke()
            failPublishWith?.let { throw it }
            if (changeBeforePublish) row = row.copy(revision = row.revision)
            if (changeBeforePublish || expected.fingerprint != row) return false
            val next = FakeRow(
                revision = publication.revision,
                currentPdf = publication.currentPdf,
                payload = publication.payload,
                signature = publication.signature,
                thumbnail = publication.thumbnail
            )
            database.ownerColumns.clear()
            database.ownerColumns += listOfNotNull(next.currentPdf, next.payload, next.signature, next.thumbnail)
                .onEach { everOwned += it }
                .map(ArtifactRefCodec::encode)
            row.thumbnail?.let { everOwned += it }
            row = next
            lastPublication = publication
            database.journalRetirement(retirement.journalIntentId, retirement.typedArtifacts)
            lastRetirement = retirement
            onPublished?.invoke()
            return true
        }

        private fun typed(ref: ArtifactRef) = TypedArtifactDeletion(ref, storageKeyOf(ref))
    }

    private companion object {
        const val NOW = 1_000L
        const val DOCUMENT_ID = 7L
        const val CURRENT_PDF = "/cache/current.pdf"
        const val CURRENT_THUMBNAIL = "/cache/current.png"
        const val SOURCE_THUMBNAIL = "/cache/source.png"
        val ELEMENTS = byteArrayOf(1, 2, 3)
        val PNG = byteArrayOf(9, 8, 7)
    }
}
