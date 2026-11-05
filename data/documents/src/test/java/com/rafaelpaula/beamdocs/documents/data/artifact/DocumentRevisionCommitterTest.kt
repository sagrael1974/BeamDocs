package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentReadResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionOrphanSweep
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.ProviderException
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
    private val layout = object : LegacyDeletionStorageLayout {
        private val root = Files.createTempDirectory("beamdocs-revision").toFile()
        override fun legacyRoots(): List<File> = listOf(File(root, "Documents"))
        override fun payloadDir(): File = File(root, "Intents")
        override fun textArtifactDir(): File = File(root, "Text")
    }

    private val database = FakeArtifactCommitDatabase(clock = { NOW })
    private val documentStore = FakeSecureDocumentStore()
    private val rows = FakeRevisionRows()
    private val intents = FakeIntentStore()
    private val payloads = mutableMapOf<String, Pair<EncryptedPayloadKind, ByteArray>>()
    private var payloadWrites = true
    private var minted = 0
    private val readers = ArtifactReaderGate()
    private var backgroundPasses = 0

    private val recovery = ArtifactCommitJournalRecovery(
        journal = database,
        documentStore = documentStore,
        dispatchers = dispatchers(),
        clock = { NOW },
        graceWindowMillis = 0L,
        readers = readers
    )
    private val artifacts = DocumentArtifactCommitter(
        store = database,
        recovery = recovery,
        documentStore = documentStore,
        dispatchers = dispatchers(),
        intentIds = { "commit-${++minted}" }
    )
    private val legacyRecords = mock<LegacyDeletionRecords>()
    private val committer = DocumentRevisionCommitter(
        artifacts = artifacts,
        rows = rows,
        retirement = ArtifactRetirement(
            intents,
            recovery,
            legacyRecovery(),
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
    fun `cancellation inside the transaction propagates and takes the legacy intent back`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        rows.failPublishWith = CancellationException("left the screen")
        documentStore.produce(CURRENT_PDF)

        try {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
            fail("cancellation must reach the caller")
        } catch (_: CancellationException) {
        }

        assertEquals(1, intents.prepared.size)
        assertEquals(intents.prepared, intents.discarded)
        assertEquals(0L, rows.row.revision)
        assertTrue(database.states().all { it == ArtifactState.DELETED })
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `cancellation after the publication committed still finishes the retirement`() = runTest(dispatcher) {
        val previousThumbnail = seedThumbnail()
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        documentStore.produce(CURRENT_PDF)
        lateinit var caller: Job
        rows.onPublished = { caller.cancel() }

        caller = launch {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(1L, rows.row.revision)
        assertTrue("a committed intent must not lose its payload", intents.discarded.isEmpty())
        assertRetired(previousThumbnail)
        assertEquals(emptyList<String>(), database.openIntents())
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
    fun `a legacy thumbnail is journalled with the publication and not discarded`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        documentStore.produce(CURRENT_PDF)

        val outcome = committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Committed(1), outcome)
        assertEquals(intents.prepared, rows.lastRetirement!!.legacyIntents.map { it.intentId })
        assertTrue(intents.discarded.isEmpty())
    }

    /**
     * The legacy pass is best effort and turns its own failures into a report; a cancellation that is
     * not the caller's still escapes it, and must not turn a committed save into a thrown one.
     */
    @Test
    fun `a legacy pass cancelled elsewhere leaves the committed save committed`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        documentStore.produce(CURRENT_PDF)
        legacyRecords.stub { onBlocking { pending(any()) } doThrow CancellationException("legacy pass cancelled") }

        val outcome = committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Committed(1), outcome)
        assertEquals(1L, rows.row.revision)
    }

    @Test
    fun `a legacy thumbnail whose intent cannot be prepared keeps the previous revision`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        intents.result = LegacyDeletionIntentPrepareResult.Failed
        documentStore.produce(CURRENT_PDF)

        val outcome = committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Failed, outcome)
        assertEquals(0L, rows.row.revision)
        assertNull("nothing is published", rows.lastRetirement)
        assertTrue("nothing is reserved", database.states().isEmpty())
        assertTrue(payloads.isEmpty())
    }

    @Test
    fun `an unexpected failure while preparing the retirement is a failed save`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        intents.throwOnPrepare = ProviderException("keystore")
        documentStore.produce(CURRENT_PDF)

        val outcome = committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })

        assertEquals(DocumentRevisionOutcome.Failed, outcome)
        assertEquals(0L, rows.row.revision)
        assertTrue(database.states().isEmpty())
    }

    @Test
    fun `a cancellation while preparing the retirement reaches the caller unchanged`() = runTest(dispatcher) {
        rows.legacyThumbnail = LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, "/legacy/thumb.png", null)
        val cancellation = CancellationException("left the screen")
        intents.throwOnPrepare = cancellation
        documentStore.produce(CURRENT_PDF)

        val thrown = runCatching {
            committer.commit(edited(RevisionSignature.None) { _, _ -> ELEMENTS.copyOf() })
        }.exceptionOrNull()

        assertSame(cancellation, thrown)
        assertEquals(0L, rows.row.revision)
        assertTrue(database.states().isEmpty())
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

    private fun legacyRecovery() = LegacyArtifactDeletionRecovery(
        records = legacyRecords,
        intentStore = intents,
        targetPolicy = LegacyDeletionTargetPolicy(layout),
        documentStore = documentStore,
        orphanTextSweep = OrphanTextArtifactSweep(
            store = FileSystemOrphanTextArtifactStore(layout),
            // Every document counts as living: these tests never exercise the OCR sweep.
            existingDocumentIds = { candidates -> candidates },
            dispatchers = dispatchers(),
            clock = System::currentTimeMillis,
            graceWindowMillis = OrphanTextArtifactSweep.DEFAULT_GRACE_WINDOW_MILLIS,
            readers = readers
        ),
        dispatchers = dispatchers(),
        readers = readers
    )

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
        var legacyThumbnail: LegacyArtifactTarget? = null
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
                legacyThumbnail = legacyThumbnail,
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

    private class FakeIntentStore : LegacyDeletionIntentStore {
        val prepared = mutableListOf<String>()
        val discarded = mutableListOf<String>()
        var result: LegacyDeletionIntentPrepareResult = LegacyDeletionIntentPrepareResult.Prepared
        var throwOnPrepare: Throwable? = null

        override fun prepare(intentId: String, locator: String): LegacyDeletionIntentPrepareResult {
            throwOnPrepare?.let { throw it }
            if (result == LegacyDeletionIntentPrepareResult.Prepared) prepared += intentId
            return result
        }

        override fun read(intentId: String): LegacyDeletionIntentReadResult =
            LegacyDeletionIntentReadResult.Missing

        override fun discard(intentId: String) {
            discarded += intentId
        }

        override suspend fun sweepOrphans(
            liveIntentIds: suspend () -> Set<String>,
            writtenBefore: Long
        ): LegacyDeletionOrphanSweep = LegacyDeletionOrphanSweep.NONE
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
