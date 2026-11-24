package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SEC2h-b0: the committer keeps its intent live from before the reservation until its commit or
 * rollback has finished, and the recovery pass sharing that registry never claims it meanwhile,
 * whatever the clock says. The committer runs on its own thread so a test can hold it inside a
 * step and run a recovery pass from the test thread, as the background worker would.
 */
class LiveCommitIntentsTest {

    @Volatile private var now = START
    private val database = FakeArtifactCommitDatabase(clock = { now })
    private val files = FakeSecureDocumentStore().apply {
        produce(PDF_SOURCE)
        produce(THUMBNAIL_SOURCE)
    }
    private val copyEntered = CountDownLatch(1)
    private val copyReleased = CountDownLatch(1)
    @Volatile private var holdCopy = false
    private val documentStore: SecureDocumentStore = object : SecureDocumentStore by files {
        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            if (holdCopy) {
                copyEntered.countDown()
                check(copyReleased.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "copy never released" }
            }
            return files.copyArtifactToStorageKey(sourcePath, storageKey, kind)
        }
    }
    private val committerThread: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val recovery = ArtifactCommitJournalRecovery(
        journal = database,
        documentStore = documentStore,
        dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
        clock = { now },
        graceWindowMillis = ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS,
        liveIntents = database.liveIntents
    )
    private val committer = DocumentArtifactCommitter(
        store = database,
        recovery = recovery,
        documentStore = documentStore,
        dispatchers = CoroutineDispatchers(committerThread, committerThread, committerThread),
        liveIntents = database.liveIntents,
        intentIds = { INTENT_ID }
    )

    @After
    fun tearDown() {
        copyReleased.countDown()
        committerThread.close()
    }

    @Test
    fun `a copy slower than the grace window is not claimed and still commits`() = runBlocking {
        holdCopy = true
        val commit = commitInBackground { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }
        assertTrue(copyEntered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover()

        assertEquals(ArtifactCommitRecoveryResult(recovered = 0, deferred = 2, failed = 0, remaining = 2), pass)
        assertEquals(0, database.claims)
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(2, database.openIntents().size)

        copyReleased.countDown()
        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), withTimeout(TIMEOUT_MILLIS) { commit.await() })
        assertEquals(listOf(ArtifactState.REGISTERED, ArtifactState.REGISTERED), database.states())
        assertEquals(2, database.ownerColumns.size)
        assertEquals(emptyList<String>(), database.openIntents())
        assertFalse(database.liveIntents.isLive(INTENT_ID))
    }

    /**
     * The reservation journals the rows; a pass that runs right after it must already see the
     * intent live. Registering after `reserve` would let it claim them.
     */
    @Test
    fun `the intent is live before its reservation is visible to recovery`() = runBlocking {
        val reserved = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        database.afterReserve = {
            reserved.complete(Unit)
            resume.await()
        }
        val commit = commitInBackground { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }
        withTimeout(TIMEOUT_MILLIS) { reserved.await() }
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover()

        assertEquals(0, pass.recovered)
        assertEquals(2, pass.deferred)
        assertEquals(0, database.claims)
        resume.complete(Unit)
        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), withTimeout(TIMEOUT_MILLIS) { commit.await() })
        assertEquals(emptyList<String>(), database.openIntents())
    }

    /**
     * The intent stays live until the rollback has finished: a pass that runs while the rollback is
     * paused inside its first claim must leave the rows to it.
     */
    @Test
    fun `the intent stays live until its rollback has finished`() = runBlocking {
        val rollbackPaused = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        var first = true
        database.beforeClaim = {
            if (first) {
                first = false
                rollbackPaused.complete(Unit)
                resume.await()
            }
        }
        val commit = commitInBackground { _, _ -> null }
        withTimeout(TIMEOUT_MILLIS) { rollbackPaused.await() }
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover()

        assertEquals(0, pass.recovered)
        assertEquals(2, pass.deferred)
        assertEquals("only the paused rollback has claimed", 1, database.claims)
        resume.complete(Unit)
        assertEquals(
            DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN),
            withTimeout(TIMEOUT_MILLIS) { commit.await() }
        )
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertFalse(database.liveIntents.isLive(INTENT_ID))
    }

    @Test
    fun `a committed intent is no longer live`() = runBlocking {
        val result = commitInBackground { pdfRef, thumbnailRef ->
            database.writeOwningRow(pdfRef, thumbnailRef)
            DOCUMENT_ID
        }.await()

        assertEquals(DocumentCommitResult.Committed(DOCUMENT_ID), result)
        assertFalse(database.liveIntents.isLive(INTENT_ID))
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a failed reservation leaves no live intent`() = runBlocking {
        database.reserveFailure = IllegalStateException("registry unavailable")

        val result = commitInBackground { _, _ -> error("no row without refs") }.await()

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED), result)
        assertFalse(database.liveIntents.isLive(INTENT_ID))
    }

    @Test
    fun `a declined row leaves no live intent and its surviving rows are recovered later`() = runBlocking {
        failEveryRollbackClaim()

        val result = commitInBackground { _, _ -> null }.await()

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN), result)
        assertFinishedIntentIsRecoveredLater()
    }

    @Test
    fun `a failed copy leaves no live intent and its surviving rows are recovered later`() = runBlocking {
        files.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)
        failEveryRollbackClaim()

        val result = commitInBackground { _, _ -> error("no row after a failed copy") }.await()

        assertEquals(DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSourceIndex = 1), result)
        assertFinishedIntentIsRecoveredLater()
    }

    @Test
    fun `a cancelled commit leaves no live intent and its surviving rows are recovered later`() = runBlocking {
        failEveryRollbackClaim()

        val thrown = runCatching {
            commitInBackground { _, _ -> throw CancellationException("scope cancelled") }.await()
        }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertFinishedIntentIsRecoveredLater()
    }

    private fun failEveryRollbackClaim() {
        database.beforeClaim = { error("claim unavailable") }
    }

    /** The rollback's claims failed, so the rows outlived the commit: plain recovery work now. */
    private suspend fun assertFinishedIntentIsRecoveredLater() {
        assertFalse(database.liveIntents.isLive(INTENT_ID))
        assertEquals(2, database.openIntents().size)
        database.beforeClaim = null
        now += ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS + 1

        val pass = recovery.recover()

        assertEquals(ArtifactCommitRecoveryResult(recovered = 2, deferred = 0, failed = 0, remaining = 0), pass)
        assertEquals(listOf(ArtifactState.DELETED, ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), files.storageKeyFilesLeft())
    }

    private fun commitInBackground(
        writeRow: suspend (pdfRef: String, thumbnailRef: String?) -> Long?
    ): Deferred<DocumentCommitResult<Long>> =
        CoroutineScope(committerThread).async { committer.commit(PDF_SOURCE, THUMBNAIL_SOURCE, writeRow) }

    private companion object {
        const val START = 1_000L
        const val INTENT_ID = "intent-1"
        const val DOCUMENT_ID = 42L
        const val PDF_SOURCE = "/plain/copy.pdf"
        const val THUMBNAIL_SOURCE = "/plain/copy-thumb.jpg"
        const val TIMEOUT_SECONDS = 30L
        const val TIMEOUT_MILLIS = 30_000L
    }
}
