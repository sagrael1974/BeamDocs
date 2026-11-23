package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * Drives the recovery pass against hand-built journal and registry states rather than thrown
 * exceptions, because that is what a process death actually leaves behind.
 */
class ArtifactCommitJournalRecoveryTest {

    private val journal = FakeCommitJournalStore()
    private val files = mutableSetOf<String>()
    private val undeletable = mutableSetOf<String>()

    private val documentStore: SecureDocumentStore = mock()

    init {
        whenever(documentStore.artifactPath(any(), any())) doAnswer { invocation ->
            "/artifacts/" + invocation.getArgument<String>(0)
        }
        whenever(documentStore.exists(any())) doAnswer { invocation ->
            invocation.getArgument<String>(0) in files
        }
        doAnswer { invocation ->
            val path = invocation.getArgument<String>(0)
            if (path !in undeletable) files -= path
            path !in files
        }.whenever(documentStore).deleteArtifact(any())
    }

    private fun recovery(
        scheduler: TestCoroutineScheduler,
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ) = ArtifactCommitJournalRecovery(
        journal = journal,
        documentStore = documentStore,
        dispatchers = StandardTestDispatcher(scheduler).let {
            CoroutineDispatchers(main = it, io = it, default = it)
        },
        clock = { NOW },
        graceWindowMillis = GRACE,
        readers = readers
    )

    @Test
    fun `nothing is swept while a reader is inside the gate, and the next pass finishes it`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        val readers = ArtifactReaderGate()
        val subject = recovery(testScheduler, readers)

        val held = readers.reading { subject.recover() }

        assertEquals(0, held.recovered)
        assertEquals(1, held.remaining)
        assertTrue(held.needsRetry)
        assertTrue(STORAGE_PATH in files)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])

        assertEquals(1, subject.recover().recovered)
        assertFalse(STORAGE_PATH in files)
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `an unfinished commit loses its file and its ref`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.recovered)
        assertEquals(0, result.failed)
        assertEquals(0, result.remaining)
        assertFalse(result.needsRetry)
        assertFalse(STORAGE_PATH in files)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `a ref an owner row already holds keeps its file and its state`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.ownerReferences += ENCODED_REF

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.recovered)
        assertTrue(STORAGE_PATH in files)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])
        assertTrue(journal.rows.isEmpty())
    }

    /**
     * The review's probe (C0.4). Before the claim, recovery looked for an owner in one call and
     * deleted the file in the next, so a commit landing in between lost its file. The owner check
     * now lives inside the claim; a commit that lands after the pass read the journal is seen there.
     * The other half, a commit that arrives after the claim, is refused by `commitRow` and is proven
     * on Room in `ArtifactRecoveryClaimRaceTest`.
     */
    @Test
    fun `recovery must not delete an artifact committed after the owner check`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.beforeClaim = {
            journal.ownerReferences += ENCODED_REF
            journal.rows.clear()
        }

        val result = recovery(testScheduler).recover()

        assertTrue("the committed document's file must survive", STORAGE_PATH in files)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])
        assertEquals(1, result.recovered)
    }

    @Test
    fun `an owner holding an already deleted ref keeps its file`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.refStates[ARTIFACT_ID] = ArtifactState.DELETED
        journal.ownerReferences += ENCODED_REF

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.recovered)
        assertTrue("the owner check comes before ALREADY_RETIRED", STORAGE_PATH in files)
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `a row inside the grace window is counted and left alone`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE + 1, fileOnDisk = true)

        val result = recovery(testScheduler).recover()

        assertEquals(0, result.recovered)
        assertEquals(1, result.deferred)
        assertEquals(1, result.remaining)
        assertTrue(result.needsRetry)
        assertTrue(STORAGE_PATH in files)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])
        assertEquals(1, journal.rows.size)
    }

    @Test
    fun `running the pass twice changes nothing the second time`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)

        val first = recovery(testScheduler).recover()
        val second = recovery(testScheduler).recover()

        assertEquals(1, first.recovered)
        assertEquals(
            ArtifactCommitRecoveryResult(recovered = 0, deferred = 0, failed = 0, remaining = 0),
            second
        )
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertFalse(STORAGE_PATH in files)
    }

    @Test
    fun `a committed happy path leaves no recovery work`() = runTest {
        journal.refStates[ARTIFACT_ID] = ArtifactState.REGISTERED
        journal.ownerReferences += ENCODED_REF
        files += STORAGE_PATH

        val result = recovery(testScheduler).recover()

        assertEquals(
            ArtifactCommitRecoveryResult(recovered = 0, deferred = 0, failed = 0, remaining = 0),
            result
        )
        assertFalse(result.needsRetry)
        assertTrue(STORAGE_PATH in files)
    }

    @Test
    fun `a crash before the first copy retires the reserved ref without a file`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = false)

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.recovered)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertTrue(journal.rows.isEmpty())
    }

    /** The claim is made before the file goes, so a failed delete leaves a claimed ref to finish. */
    @Test
    fun `a file that will not delete leaves a claimed ref and the journal row`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        undeletable += STORAGE_PATH

        val result = recovery(testScheduler).recover()

        assertEquals(0, result.recovered)
        assertEquals(1, result.failed)
        assertEquals(1, result.remaining)
        assertTrue(result.needsRetry)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertEquals(1, journal.rows.size)

        undeletable.clear()
        assertEquals(1, recovery(testScheduler).recover().recovered)
        assertFalse(STORAGE_PATH in files)
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `a failing claim leaves the file, the ref and the journal row`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.failingCall = "claim"

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.failed)
        assertEquals(1, result.remaining)
        assertEquals(1, journal.rows.size)
        assertTrue(STORAGE_PATH in files)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])
    }

    @Test
    fun `a journal that will not close after the file is gone is finished by the next pass`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.failingCall = "close"

        val first = recovery(testScheduler).recover()

        assertEquals(1, first.failed)
        assertFalse(STORAGE_PATH in files)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertEquals(1, journal.rows.size)

        journal.failingCall = null
        assertEquals(1, recovery(testScheduler).recover().recovered)
        assertTrue(journal.rows.isEmpty())
    }

    /**
     * Room returns from a committed transaction through `withContext`, which can report a
     * cancellation that arrived meanwhile. The claim then stands although the caller sees it fail.
     */
    @Test
    fun `a cancellation after the claim leaves a claimed ref the next pass finishes`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.afterClaim = { throw CancellationException("scope cancelled") }

        val thrown = runCatching { recovery(testScheduler).recover() }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertTrue(STORAGE_PATH in files)
        assertEquals(1, journal.rows.size)

        journal.afterClaim = null
        assertEquals(1, recovery(testScheduler).recover().recovered)
        assertFalse(STORAGE_PATH in files)
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `a ref in some other state is never swept`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.refStates[ARTIFACT_ID] = ArtifactState.AVAILABLE

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.failed)
        assertEquals(ArtifactState.AVAILABLE, journal.refStates[ARTIFACT_ID])
        assertTrue("an unexplained state keeps its file", STORAGE_PATH in files)
        assertEquals(1, journal.rows.size)
    }

    @Test
    fun `a corrupt kind retires the ref without touching any file`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true, kind = "not-a-kind")

        val result = recovery(testScheduler).recover()

        assertEquals(1, result.recovered)
        assertEquals(ArtifactState.DELETED, journal.refStates[ARTIFACT_ID])
        assertTrue(STORAGE_PATH in files)
        assertTrue(journal.rows.isEmpty())
    }

    @Test
    fun `an unreadable journal reports failure instead of a clean pass`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.failingCall = "due"

        val result = recovery(testScheduler).recover()

        assertEquals(ArtifactCommitRecoveryResult.UNREADABLE, result)
        assertTrue(result.needsRetry)
        assertTrue(STORAGE_PATH in files)
        assertEquals(1, journal.rows.size)
    }

    /**
     * A cancelled worker is not a swept journal and not a failed one. Reporting it as either would
     * let the caller carry on into materialisation on a scope that is already going away.
     */
    @Test
    fun `cancellation while reading the journal propagates instead of reporting a failed pass`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.cancelOn = "due"

        val thrown = runCatching { recovery(testScheduler).recover() }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertEquals(1, journal.rows.size)
        assertTrue(STORAGE_PATH in files)
    }

    @Test
    fun `cancellation while sweeping one row propagates instead of counting it as failed`() = runTest {
        givenOpenCommit(createdAt = NOW - GRACE - 1, fileOnDisk = true)
        journal.cancelOn = "claim"

        val thrown = runCatching { recovery(testScheduler).recover() }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertEquals(1, journal.rows.size)
        assertEquals(ArtifactState.REGISTERED, journal.refStates[ARTIFACT_ID])
        assertTrue(STORAGE_PATH in files)
    }

    private fun givenOpenCommit(
        createdAt: Long,
        fileOnDisk: Boolean,
        kind: String = ArtifactKind.DOCUMENT_PDF.token
    ) {
        journal.rows += OpenCommitIntent(
            intentId = INTENT_ID,
            artifactId = ARTIFACT_ID,
            kind = kind,
            storageKey = STORAGE_KEY,
            createdAt = createdAt
        )
        journal.refStates[ARTIFACT_ID] = ArtifactState.REGISTERED
        if (fileOnDisk) files += STORAGE_PATH
    }

    private companion object {
        const val NOW = 1_000_000L
        const val GRACE = 300_000L
        const val INTENT_ID = "intent-1"
        const val ARTIFACT_ID = "3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"
        const val STORAGE_KEY = "dpdf-3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"
        const val STORAGE_PATH = "/artifacts/dpdf-3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"
        const val ENCODED_REF = "dpdf:3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"
    }
}

/** The hand-built database state: journal rows, registry states and owner references. */
private class FakeCommitJournalStore : ArtifactCommitJournalStore {

    val rows = mutableListOf<OpenCommitIntent>()
    val refStates = mutableMapOf<String, ArtifactState>()
    val ownerReferences = mutableSetOf<String>()
    var failingCall: String? = null
    var cancelOn: String? = null

    override suspend fun due(dueBefore: Long, limit: Int): List<OpenCommitIntent> {
        gate("due")
        return rows.filter { it.createdAt <= dueBefore }.sortedBy { it.createdAt }.take(limit)
    }

    override suspend fun deferredCount(dueBefore: Long): Int {
        gate("deferredCount")
        return rows.count { it.createdAt > dueBefore }
    }

    override suspend fun openCount(): Int {
        gate("openCount")
        return rows.size
    }

    /** Runs as if it committed just before the claim's transaction began. */
    var beforeClaim: (() -> Unit)? = null

    /** Runs after the claim's transaction committed, before the caller sees its result. */
    var afterClaim: (() -> Unit)? = null

    override suspend fun claim(
        artifactId: String,
        encodedRef: String,
        updatedAt: Long
    ): ArtifactClaimOutcome {
        gate("claim")
        beforeClaim?.invoke()
        val outcome = if (encodedRef in ownerReferences) {
            ArtifactClaimOutcome.OWNED
        } else {
            when (retireRegistered(artifactId)) {
                ArtifactRetireOutcome.RETIRED -> ArtifactClaimOutcome.CLAIMED
                ArtifactRetireOutcome.ALREADY_RETIRED -> ArtifactClaimOutcome.ALREADY_RETIRED
                ArtifactRetireOutcome.STILL_LIVE -> ArtifactClaimOutcome.STILL_LIVE
            }
        }
        afterClaim?.invoke()
        return outcome
    }

    override suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome {
        gate("retireUndecodable")
        return retireRegistered(artifactId)
    }

    private fun retireRegistered(artifactId: String): ArtifactRetireOutcome =
        when (refStates[artifactId]) {
            ArtifactState.REGISTERED -> {
                refStates[artifactId] = ArtifactState.DELETED
                ArtifactRetireOutcome.RETIRED
            }
            null, ArtifactState.DELETED -> ArtifactRetireOutcome.ALREADY_RETIRED
            else -> ArtifactRetireOutcome.STILL_LIVE
        }

    override suspend fun close(intentId: String, artifactId: String) {
        gate("close")
        rows.removeAll { it.intentId == intentId && it.artifactId == artifactId }
    }

    private fun gate(call: String) {
        if (cancelOn == call) throw CancellationException("scope cancelled")
        if (failingCall == call) throw IllegalStateException("database unavailable")
    }
}
