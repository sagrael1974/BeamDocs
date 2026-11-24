package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.NOW
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.RENDERED_THUMBNAIL
import com.rafaelpaula.beamdocs.documents.data.artifact.PendingScanRegistrarFixture.Companion.SESSION_ID
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Finalize journals the document PDF (SEC2h-b): what a cancellation leaves behind under variant A
 * (the shared committer unchanged), the SEC2h-0 regression on the new path, and what a process
 * death mid-copy leaves for the recovery pass of the next process.
 */
class PendingScanDocumentRegistrarJournalTest {

    private val dispatcher = StandardTestDispatcher()
    private val fixture = PendingScanRegistrarFixture(dispatcher)
    private val database get() = fixture.database
    private val documentStore get() = fixture.documentStore

    @Test
    fun `cancellation during render reserves nothing and leaves the staged scan`() = runTest(dispatcher) {
        fixture.givenRowInsert()
        val entered = CompletableDeferred<Unit>()
        fixture.artifactStore.beforeRead = {
            entered.complete(Unit)
            awaitCancellation()
        }
        val job = launch { fixture.registrar.savePendingDocument(SESSION_ID) }
        entered.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertEquals(null, fixture.written)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(fixture.stagedIntact())
    }

    /**
     * `reserve` committed its transaction and the cancellation reached the committer on the way
     * out: it is rethrown without a rollback (variant A). The refs stay `REGISTERED` with open
     * journal rows until a recovery pass after the window takes them back.
     */
    @Test
    fun `cancellation after the reservation committed leaves journal rows for recovery`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        database.afterReserve = { throw CancellationException("stopped after reserve") }

        val thrown = runCatching { fixture.registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

        assertTrue("the cancellation propagates, was $thrown", thrown is CancellationException)
        assertEquals(null, fixture.written)
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(2, database.openIntents().size)
        assertEquals(emptyList<ArtifactKind>(), documentStore.copiedKinds)
        assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
        assertTrue(fixture.stagedIntact())

        val pass = fixture.recoveryWith(database.liveIntents, clock = { NOW + WINDOW + 1 }, graceWindowMillis = WINDOW)
            .recover()

        assertEquals(2, pass.recovered)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(fixture.stagedIntact())
    }

    @Test
    fun `a copy that throws cancellation retires the reserved refs and leaves the staged scan`() =
        runTest(dispatcher) {
            fixture.givenRenderableStagedPdf()
            fixture.givenRowInsert()
            documentStore.onCopy = { kind ->
                if (kind == ArtifactKind.DOCUMENT_THUMBNAIL) throw CancellationException("stopped in copy")
            }

            val thrown = runCatching { fixture.registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

            assertTrue("the cancellation propagates, was $thrown", thrown is CancellationException)
            assertEquals(null, fixture.written)
            assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
            assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
            assertTrue(fixture.stagedIntact())
        }

    /**
     * The synchronous copy cannot see a cancellation: a `Job` cancelled while the PDF copy runs gets
     * a committed document, and the cancellation reaches the caller after the commit (variant A).
     */
    @Test
    fun `a cancellation during a copy that succeeds commits the document and still propagates`() =
        runTest(dispatcher) {
            fixture.givenRenderableStagedPdf()
            fixture.givenRowInsert()
            lateinit var caller: Job
            documentStore.onCopy = { kind -> if (kind == ArtifactKind.DOCUMENT_PDF) caller.cancel() }

            caller = launch { fixture.registrar.savePendingDocument(SESSION_ID) }
            caller.join()

            assertCommittedDocumentKept(caller, adopted = 2)
        }

    /** SEC2h-0 on the new path: with a thumbnail, the committer's `ensureActive()` after the row. */
    @Test
    fun `cancellation after the row committed with a thumbnail keeps the document pdf`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        lateinit var caller: Job
        fixture.givenRowInsert(duringCommit = { caller.cancel() })

        caller = launch { fixture.registrar.savePendingDocument(SESSION_ID) }
        caller.join()

        assertCommittedDocumentKept(caller, adopted = 2)
    }

    /** SEC2h-0 on the new path: no render, a PDF-only commit, Room's cancelled hand-back. */
    @Test
    fun `cancellation after the row committed without a thumbnail keeps the document pdf`() = runTest(dispatcher) {
        lateinit var caller: Job
        fixture.givenRowInsert(duringCommit = { caller.cancel() })

        caller = launch { fixture.registrar.savePendingDocument(SESSION_ID) }
        caller.join()

        assertCommittedDocumentKept(caller, adopted = 1)
    }

    @Test
    fun `cancellation with a row the transaction rolled back takes the copies back`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        lateinit var caller: Job
        fixture.givenRowInsert(duringCommit = { caller.cancel() }, finalized = { 0 })

        caller = launch { fixture.registrar.savePendingDocument(SESSION_ID) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue("no row owns the copy", fixture.writtenPdf() !in database.ownerColumns)
        assertRolledBack()
    }

    @Test
    fun `a failure after the insert rolls the row back and takes the copies back`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert(finalized = { throw IllegalStateException("disk full") })

        val thrown = runCatching { fixture.registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

        assertTrue("the failure propagates, was $thrown", thrown is IllegalStateException)
        assertRolledBack()
    }

    /**
     * A process that dies mid-copy (an `Error` the committer does not roll back stands in for the
     * kill) leaves the PDF copy under a journalled ref. The next process starts with an empty live
     * registry: its recovery pass keeps the file inside the grace window and takes it back after.
     */
    @Test
    fun `finalize journals the pdf and a restart recovers it after the grace window`() = runTest(dispatcher) {
        fixture.givenRenderableStagedPdf()
        fixture.givenRowInsert()
        var beforeFirstCopy: List<OpenCommitIntent>? = null
        documentStore.onCopy = { kind ->
            if (beforeFirstCopy == null) beforeFirstCopy = database.openJournal()
            if (kind == ArtifactKind.DOCUMENT_THUMBNAIL) throw ProcessDeath()
        }

        val thrown = runCatching { fixture.registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

        assertTrue("the process died, was $thrown", thrown is ProcessDeath)
        val journalled = requireNotNull(beforeFirstCopy) { "no copy ran" }
        assertEquals(
            "the PDF and the thumbnail are journalled before the first byte is copied",
            listOf(ArtifactKind.DOCUMENT_PDF.token, ArtifactKind.DOCUMENT_THUMBNAIL.token),
            journalled.map { it.kind }
        )
        assertEquals("one intent", 1, journalled.map { it.intentId }.distinct().size)
        val pdfCopy = documentStore.storageKeyFilesLeft().single()
        assertEquals(2, database.openIntents().size)

        var now = NOW + WINDOW - 1
        val restarted = fixture.recoveryWith(LiveCommitIntents(), clock = { now }, graceWindowMillis = WINDOW)
        val early = restarted.recover()

        assertEquals(0, early.recovered)
        assertEquals(2, early.deferred)
        assertTrue("inside the grace window the copy stays", documentStore.exists(pdfCopy))

        now = NOW + WINDOW + 1
        val late = restarted.recover()

        assertEquals(2, late.recovered)
        assertFalse("the orphaned PDF copy is taken back", documentStore.exists(pdfCopy))
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue("recovery never touches the staged scan", fixture.stagedIntact())
    }

    private fun assertCommittedDocumentKept(caller: Job, adopted: Int) {
        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        val pdf = fixture.writtenPdf()
        assertTrue("the document row was committed", pdf in database.ownerColumns)
        assertEquals(List(adopted) { ArtifactState.REGISTERED }, database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(
            "the committed document's PDF still opens",
            documentStore.exists(fixture.committedFileOf(pdf, ArtifactKind.DOCUMENT_PDF))
        )
        assertTrue(fixture.stagedIntact())
    }

    private fun assertRolledBack() {
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
        assertTrue(fixture.stagedIntact())
    }

    /** Stands in for a kill: not an `Exception`, so no catch of the commit path rolls it back. */
    private class ProcessDeath : Error("process died")

    private companion object {
        const val WINDOW = 5 * 60 * 1000L
    }
}
