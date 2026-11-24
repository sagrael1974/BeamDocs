package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The in-process half of the ref-first commit (S0-c1). The crash half — a journal row that outlives
 * the process — is pinned by `ArtifactCommitJournalRecoveryTest`; both run against the same
 * hand-built database state, because the rollback here goes through the very same
 * [ArtifactCommitJournalRecovery.retireReserved] a later background pass would use.
 *
 * Every case asserts three things together: what the owning row ended up holding, which artifacts
 * survived on disk, and whether the journal is empty. A commit that satisfies two of the three is
 * exactly the ambiguity the journal exists to remove.
 */
class DocumentArtifactCommitterTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var committer: DocumentArtifactCommitter

    @Before
    fun setUp() {
        database = FakeArtifactCommitDatabase(clock = { NOW })
        documentStore = FakeSecureDocumentStore()
        documentStore.produce(PDF_SOURCE)
        documentStore.produce(THUMBNAIL_SOURCE)
        committer = DocumentArtifactCommitter(
            liveIntents = database.liveIntents,
            store = database,
            recovery = ArtifactCommitJournalRecovery(
                liveIntents = database.liveIntents,
                journal = database,
                documentStore = documentStore,
                dispatchers = dispatchers(),
                clock = { NOW },
                graceWindowMillis = 0L
            ),
            documentStore = documentStore,
            dispatchers = dispatchers(),
            intentIds = { INTENT_ID }
        )
    }

    @Test
    fun `missing thumbnail still rolls back a declined session claim`() = runTest(dispatcher) {
        val result = committer.commitThumbnail<Long>(null) {
            database.writeOwningRow("promoted-pdf", null)
            null
        }
        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertTrue(database.ownerColumns.isEmpty())
        assertTrue(database.openIntents().isEmpty())
        assertTrue(database.states().isEmpty())
    }

    @Test
    fun `commit hands the row fresh refs and removes the plaintext sources`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(2, database.ownerColumns.size)
        assertTrue(
            "the row must own encoded refs, never a path",
            database.ownerColumns.all { ArtifactRefCodec.looksLikeRef(it) }
        )
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(documentStore.storageKeyPaths(), documentStore.existingFiles())
        assertTrue(
            "the plaintext sources are duplicates once the row owns the copies",
            documentStore.deleted.containsAll(listOf(PDF_SOURCE, THUMBNAIL_SOURCE))
        )
    }

    @Test
    fun `a thumbnail-only commit adopts the one artifact it was given`() = runTest(dispatcher) {
        // The thumbnail-replacement shape: the PDF is already ref-shaped before the row exists, so only the
        // thumbnail is adopted here.
        val result = committer.commitThumbnail(THUMBNAIL_SOURCE) { thumbnailRef ->
            database.writeOwningRow(requireNotNull(thumbnailRef), null)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(THUMBNAIL_SOURCE in documentStore.deleted)
        assertTrue(
            "the PDF was never this call's to touch",
            documentStore.exists(PDF_SOURCE)
        )
    }

    @Test
    fun `nothing to adopt reserves nothing and still writes the row`() = runTest(dispatcher) {
        // A missing thumbnail must not cost the caller its document, and a commit with no artifact
        // has no journal row to close.
        val result = committer.commitThumbnail(null) { thumbnailRef ->
            assertNull(thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a failed copy retires every reserved ref and leaves nothing behind`() = runTest(dispatcher) {
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
            error("the row must not be written after a failed copy")
        }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSourceIndex = 1), result)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a declined row rolls the commit back and takes the copies with it`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ -> null }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a throwing row propagates and still takes the copies back`() = runTest(dispatcher) {
        val thrown = runCatching {
            committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
                throw IllegalStateException("database unavailable")
            }
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a cancelled row write propagates rather than becoming a commit failure`() = runTest(dispatcher) {
        val thrown = runCatching {
            committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
                throw CancellationException("scope cancelled")
            }
        }.exceptionOrNull()

        assertTrue("cancellation must not become a business outcome", thrown is CancellationException)
        assertEquals(emptySet<String>(), database.ownerColumns)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `cancellation that arrives after the transaction committed keeps the committed document`() =
        runTest(dispatcher) {
            lateinit var caller: Job
            caller = launch {
                committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { pdfRef, thumbnailRef ->
                    database.writeOwningRow(pdfRef, thumbnailRef)
                    // The screen goes away while the transaction is committing.
                    caller.cancel()
                    DOCUMENT_ID
                }
            }
            caller.join()

            assertTrue(caller.isCancelled)
            assertEquals(2, database.ownerColumns.size)
            assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertEquals(2, documentStore.storageKeyFilesLeft().size)
            // The decision follows the row the transaction returned, not the exception that arrived
            // with it: nothing is taken back, and the committed document's plaintext duplicates go.
            assertEquals("a committed row's artifacts are never offered for take-back", 0, database.claims)
            assertTrue(
                "the plaintext sources are duplicates once the row owns the copies",
                documentStore.deleted.containsAll(listOf(PDF_SOURCE, THUMBNAIL_SOURCE))
            )
        }

    /**
     * SEC2h-0: a commit with nothing to adopt runs its transaction to the end like every other
     * commit. A cancellation that arrives inside it - here observed at the row's next suspension
     * point, as a Room DAO call would - neither aborts the row nor overtakes it: the caller gets the
     * cancellation only once the row is committed, so its cleanup reads a database that shows it.
     */
    @Test
    fun `an empty commit cancelled inside the transaction commits the row before the cancellation`() =
        runTest(dispatcher) {
            val emptyCommits = listOf<suspend (writeRow: suspend () -> Long?) -> Unit>(
                { writeRow -> committer.commitArtifacts(emptyList()) { writeRow() } },
                { writeRow -> committer.commitThumbnail(null) { writeRow() } }
            )
            emptyCommits.forEachIndexed { index, emptyCommit ->
                val owner = "row-$index"
                lateinit var caller: Job
                caller = launch {
                    emptyCommit {
                        caller.cancel()
                        currentCoroutineContext().ensureActive()
                        database.ownerColumns += owner
                        DOCUMENT_ID
                    }
                }
                caller.join()

                assertTrue("the cancellation still reaches the caller", caller.isCancelled)
                assertTrue("empty commit $index must commit its row", owner in database.ownerColumns)
            }
            assertEquals(emptyList<ArtifactState>(), database.states())
        }

    @Test
    fun `cancellation that arrives with a declined row still takes the copies back`() =
        runTest(dispatcher) {
            lateinit var caller: Job
            caller = launch {
                committer.commit<Long>(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
                    caller.cancel()
                    null
                }
            }
            caller.join()

            assertTrue(caller.isCancelled)
            assertEquals(emptySet<String>(), database.ownerColumns)
            assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
            assertSourcesKept()
        }

    @Test
    fun `a source that refuses to be deleted still leaves a committed document`() = runTest(dispatcher) {
        documentStore.refuseDeletionOf(PDF_SOURCE)

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(
            "the stale source is not worth failing a committed document",
            documentStore.exists(PDF_SOURCE)
        )
    }

    @Test
    fun `a reservation that fails creates neither a ref nor a journal row`() = runTest(dispatcher) {
        database.reserveFailure = IllegalStateException("registry unavailable")

        val result = committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE) { _, _ ->
            error("the row must not be written without reserved refs")
        }

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED), result)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertSourcesKept()
    }

    @Test
    fun `a document without a thumbnail reserves the pdf ref only`() = runTest(dispatcher) {
        val result = committer.commit(PDF_SOURCE, thumbnailSourcePath = null) { pdfRef, thumbnailRef ->
            assertNull("no thumbnail source means no thumbnail ref", thumbnailRef)
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals(setOf(ArtifactKind.DOCUMENT_PDF), documentStore.copiedKinds.toSet())
        assertEquals(emptyList<String>(), database.openIntents())
    }

    private fun assertSourcesKept() {
        assertTrue(
            "a failed commit never deletes what the caller produced",
            documentStore.exists(PDF_SOURCE) && documentStore.exists(THUMBNAIL_SOURCE)
        )
    }

    private fun dispatchers() = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    private companion object {
        const val INTENT_ID = "intent-1"
        const val NOW = 1_000L
        const val DOCUMENT_ID = 42L
        const val PDF_SOURCE = "/plain/copy.pdf"
        const val THUMBNAIL_SOURCE = "/plain/copy-thumb.jpg"
    }
}
