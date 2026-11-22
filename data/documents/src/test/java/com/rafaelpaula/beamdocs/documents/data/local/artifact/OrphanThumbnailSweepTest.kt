package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailCandidate
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailListing
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/**
 * The orphan thumbnail sweep (SEC2b), one decision branch per test: a file goes only with a
 * `DELETED` thumbnail row persisting its exact key, no owner of its codec ref, no open journal row
 * and an idle reader gate. Everything else stays and is counted under its reason.
 */
class OrphanThumbnailSweepTest {

    private val now = 10_000_000L
    private val store = FakeStore()
    private val evidence = FakeEvidence()
    private val readers = ArtifactReaderGate()

    private val sweep = OrphanThumbnailSweep(
        store = store,
        evidence = evidence,
        dispatchers = testDispatchers(),
        clock = { now },
        graceWindowMillis = GRACE_WINDOW,
        readers = readers,
        privacyLogger = PrivacyLogger()
    )

    @Test
    fun `a deleted unowned unjournalled thumbnail is removed`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertEquals(emptyMap<OrphanThumbnailKeptReason, Int>(), result.kept)
        assertFalse(result.needsRetry)
        assertFalse(store.exists(orphan))
    }

    /** The grace window is the store's cutoff: a file written within it is never even a candidate. */
    @Test
    fun `the listing cutoff is now minus the grace window`() = runTest {
        sweep.run()

        assertEquals(now - GRACE_WINDOW, store.lastCutoff)
    }

    @Test
    fun `the store's counts of young, name-shaped and temporary files are reported as kept`() = runTest {
        store.young = 2
        store.notKeyShaped = 3
        store.temporary = 1

        val result = sweep.run()

        assertEquals(2, result.keptFor(OrphanThumbnailKeptReason.YOUNG))
        assertEquals(3, result.keptFor(OrphanThumbnailKeptReason.NOT_KEY_SHAPED))
        assertEquals(1, result.keptFor(OrphanThumbnailKeptReason.TEMPORARY))
        assertEquals(0, result.removed)
    }

    /** A file without a registry row is unknown, not orphaned. */
    @Test
    fun `a thumbnail with no registry row stays`() = runTest {
        val file = store.add()

        assertKept(file, OrphanThumbnailKeptReason.NO_REGISTRY_ROW)
    }

    @Test
    fun `a thumbnail whose row is live stays`() = runTest {
        listOf(
            ArtifactState.REGISTERED,
            ArtifactState.MIGRATION_PENDING,
            ArtifactState.AVAILABLE,
            ArtifactState.MISSING
        ).forEach { state ->
            val file = store.add()
            evidence.row(file, state)
        }

        val result = sweep.run()

        assertEquals(4, result.keptFor(OrphanThumbnailKeptReason.LIVE_STATE))
        assertEquals(0, result.removed)
        assertTrue(store.deleted.isEmpty())
    }

    /** A thumbnail never expires (`ArtifactRecord`), so an EXPIRED row is corrupt evidence. */
    @Test
    fun `a thumbnail whose row is expired or unknown is corrupt and stays`() = runTest {
        val expired = store.add()
        evidence.row(expired, ArtifactState.EXPIRED)
        val unknown = store.add()
        evidence.rows[unknown.artifactId.value] = entity(unknown, state = "GONE")

        val result = sweep.run()

        assertEquals(2, result.keptFor(OrphanThumbnailKeptReason.CORRUPT_STATE))
        assertTrue(store.deleted.isEmpty())
    }

    @Test
    fun `a row of another kind stays`() = runTest {
        val file = store.add()
        evidence.rows[file.artifactId.value] = entity(file, kind = "dpdf")

        assertKept(file, OrphanThumbnailKeptReason.OTHER_KIND)
    }

    @Test
    fun `a row persisting another storage key stays`() = runTest {
        val file = store.add()
        evidence.rows[file.artifactId.value] = entity(file, storageKey = "dthumb-${UUID.randomUUID()}")
        val keyless = store.add()
        evidence.rows[keyless.artifactId.value] = entity(keyless, storageKey = null)

        val result = sweep.run()

        assertEquals(2, result.keptFor(OrphanThumbnailKeptReason.STORAGE_KEY_MISMATCH))
        assertTrue(store.deleted.isEmpty())
    }

    /** The owner check is asked the codec form of the ref; the file stem matches no owner column. */
    @Test
    fun `an owned thumbnail stays and the owner check gets the codec ref`() = runTest {
        val file = store.add()
        evidence.row(file, ArtifactState.DELETED)
        evidence.owned += "dthumb:${file.artifactId.value}"

        assertKept(file, OrphanThumbnailKeptReason.OWNED)
        assertEquals(listOf("dthumb:${file.artifactId.value}"), evidence.ownerQueries)
    }

    /** An open journal row is a decision recovery has not made yet. */
    @Test
    fun `a thumbnail with an open journal row stays`() = runTest {
        val file = store.add()
        evidence.row(file, ArtifactState.DELETED)
        evidence.journalled += file.artifactId.value

        assertKept(file, OrphanThumbnailKeptReason.OPEN_JOURNAL)
    }

    @Test
    fun `a pass while a reader is inside deletes nothing and asks to come back`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)

        val held = readers.reading { sweep.run() }

        assertTrue(held.needsRetry)
        assertEquals(0, held.removed)
        assertTrue(store.exists(orphan))
        assertEquals(1, sweep.run().removed)
    }

    /** A reader entering after the pass began stops it before the next deletion. */
    @Test
    fun `a reader entering mid-pass stops the pass before it deletes`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)
        val release = CompletableDeferred<Unit>()
        evidence.beforeJournalCheck = {
            launch(start = CoroutineStart.UNDISPATCHED) { readers.reading { release.await() } }
        }

        val result = sweep.run()
        release.complete(Unit)

        assertTrue(result.needsRetry)
        assertTrue(store.exists(orphan))
    }

    @Test
    fun `a deletion the store cannot confirm is counted and not reported as removed`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)
        store.undeletable += orphan

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertEquals(1, result.keptFor(OrphanThumbnailKeptReason.DELETE_FAILED))
        assertFalse(result.needsRetry)
    }

    /** The limit bounds deletions; the rest wait for the next pass. */
    @Test
    fun `the batch limit bounds deletions`() = runTest {
        repeat(5) { evidence.row(store.add(), ArtifactState.DELETED) }

        val result = sweep.run(limit = 3)

        assertEquals(3, result.removed)
        assertEquals(2, result.keptFor(OrphanThumbnailKeptReason.BATCH_FULL))
        assertFalse(result.needsRetry)
    }

    /** Failed deletions count against the limit too, and a full batch still reports owners. */
    @Test
    fun `the batch limit bounds deletion attempts and keeps the owner reason after it is full`() = runTest {
        val stuck = (1..3).map { store.add().also { evidence.row(it, ArtifactState.DELETED) } }
        store.undeletable += stuck
        val owned = store.add()
        evidence.row(owned, ArtifactState.DELETED)
        evidence.owned += "dthumb:${owned.artifactId.value}"
        evidence.row(store.add(), ArtifactState.DELETED)

        val result = sweep.run(limit = 3)

        assertEquals(0, result.removed)
        assertEquals(3, result.keptFor(OrphanThumbnailKeptReason.DELETE_FAILED))
        assertEquals(1, result.keptFor(OrphanThumbnailKeptReason.OWNED))
        assertEquals(1, result.keptFor(OrphanThumbnailKeptReason.BATCH_FULL))
    }
    /** More live thumbnails than one batch, listed first, must not hide the orphan behind them. */
    @Test
    fun `live thumbnails beyond the batch limit do not starve an orphan`() = runTest {
        repeat(OrphanThumbnailSweep.DEFAULT_BATCH_SIZE + 6) { evidence.row(store.add(), ArtifactState.REGISTERED) }
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertFalse(store.exists(orphan))
        assertEquals(OrphanThumbnailSweep.DEFAULT_BATCH_SIZE + 6, result.keptFor(OrphanThumbnailKeptReason.LIVE_STATE))
    }

    @Test
    fun `registry rows are asked in bounded chunks`() = runTest {
        repeat(1_201) { store.add() }

        val result = sweep.run()

        assertEquals(listOf(500, 500, 201), evidence.registryQuerySizes)
        assertEquals(1_201, result.keptFor(OrphanThumbnailKeptReason.NO_REGISTRY_ROW))
    }

    /** A failure of the sweep itself is housekeeping: nothing deleted, no retry. */
    @Test
    fun `a failed sweep deletes nothing and does not ask to come back`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)
        evidence.beforeRegistryQuery = { throw IllegalStateException("db closed") }

        val result = sweep.run()

        assertEquals(0, result.removed)
        assertFalse(result.needsRetry)
        assertTrue(store.exists(orphan))
    }

    @Test
    fun `a sweep cancelled while asking the registry reaches the caller`() = runTest {
        val orphan = store.add()
        evidence.row(orphan, ArtifactState.DELETED)
        lateinit var caller: Job
        evidence.beforeRegistryQuery = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }

        caller = launch { sweep.run() }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(store.exists(orphan))
    }

    private suspend fun assertKept(file: OrphanThumbnailCandidate, reason: OrphanThumbnailKeptReason) {
        val result = sweep.run()

        assertEquals(1, result.keptFor(reason))
        assertEquals(0, result.removed)
        assertTrue(store.exists(file))
    }

    private fun entity(
        candidate: OrphanThumbnailCandidate,
        state: String = ArtifactState.DELETED.name,
        kind: String = "dthumb",
        storageKey: String? = candidate.storageKey
    ) = ArtifactRegistryEntity(
        artifactId = candidate.artifactId.value,
        kind = kind,
        state = state,
        storageKey = storageKey,
        updatedAt = 1L
    )

    private fun FakeEvidence.row(candidate: OrphanThumbnailCandidate, state: ArtifactState) {
        rows[candidate.artifactId.value] = entity(candidate, state = state.name)
    }

    /** Lists in insertion order, so a test decides what comes first. */
    private class FakeStore : OrphanThumbnailStore {
        private val files = mutableListOf<OrphanThumbnailCandidate>()
        val deleted = mutableListOf<OrphanThumbnailCandidate>()
        val undeletable = mutableSetOf<OrphanThumbnailCandidate>()
        var young = 0
        var notKeyShaped = 0
        var temporary = 0
        var lastCutoff: Long? = null

        fun add(): OrphanThumbnailCandidate {
            val id = ArtifactId(UUID.randomUUID().toString())
            return OrphanThumbnailCandidate(id, "dthumb-${id.value}", "fake/${id.value}").also { files += it }
        }

        fun exists(candidate: OrphanThumbnailCandidate) = candidate in files

        override fun list(writtenBefore: Long): OrphanThumbnailListing {
            lastCutoff = writtenBefore
            return OrphanThumbnailListing(files.toList(), young, notKeyShaped, temporary)
        }

        override fun delete(candidate: OrphanThumbnailCandidate): Boolean {
            if (candidate in undeletable) return false
            deleted += candidate
            files -= candidate
            return true
        }
    }

    private class FakeEvidence : OrphanThumbnailEvidence {
        val rows = mutableMapOf<String, ArtifactRegistryEntity>()
        val owned = mutableSetOf<String>()
        val journalled = mutableSetOf<String>()
        val ownerQueries = mutableListOf<String>()
        val registryQuerySizes = mutableListOf<Int>()
        var beforeRegistryQuery: () -> Unit = {}
        var beforeJournalCheck: () -> Unit = {}

        override suspend fun registryRows(artifactIds: List<String>): List<ArtifactRegistryEntity> {
            beforeRegistryQuery()
            registryQuerySizes += artifactIds.size
            return artifactIds.mapNotNull(rows::get)
        }

        override suspend fun isOwned(encodedRef: String): Boolean {
            ownerQueries += encodedRef
            return encodedRef in owned
        }

        override suspend fun hasOpenJournalRow(artifactId: String): Boolean {
            beforeJournalCheck()
            return artifactId in journalled
        }
    }

    private fun testDispatchers(): CoroutineDispatchers {
        val dispatcher = UnconfinedTestDispatcher()
        return CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    }

    private companion object {
        const val GRACE_WINDOW = 5L * 60L * 1_000L
    }
}
