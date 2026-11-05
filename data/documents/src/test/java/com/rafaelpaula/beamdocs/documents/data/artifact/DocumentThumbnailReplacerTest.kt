package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentReadResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionOrphanSweep
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecords
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking

/**
 * Who owns what after each exit of a thumbnail replacement, proved without a device: the column, the
 * ref the commit reserved, the rendered file and the old file's intent.
 * `DocumentThumbnailRepairAndroidTest` proves the same exits against real Room.
 */
class DocumentThumbnailReplacerTest {

    private val dispatcher = StandardTestDispatcher()
    private val layout = object : LegacyDeletionStorageLayout {
        private val root = Files.createTempDirectory("beamdocs-thumbnail").toFile()
        override fun legacyRoots(): List<File> = listOf(File(root, "Thumbnails"))
        override fun payloadDir(): File = File(root, "Intents")
        override fun textArtifactDir(): File = File(root, "Text")
    }
    private val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    private val database = FakeArtifactCommitDatabase(clock = { NOW })
    private val documentStore = FakeSecureDocumentStore()
    private val rows = FakeRows()
    private val intents = FakeIntentStore()
    private val readers = ArtifactReaderGate()
    private val legacyRecords = mock<LegacyDeletionRecords>()
    private var minted = 0

    private val recovery = ArtifactCommitJournalRecovery(
        journal = database,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = { NOW },
        graceWindowMillis = 0L,
        readers = readers
    )
    private val replacer = DocumentThumbnailReplacer(
        artifacts = DocumentArtifactCommitter(
            store = database,
            recovery = recovery,
            documentStore = documentStore,
            dispatchers = dispatchers,
            intentIds = { "commit-${++minted}" }
        ),
        rows = rows,
        documentStore = documentStore,
        retirement = ArtifactRetirement(
            intents,
            recovery,
            LegacyArtifactDeletionRecovery(
                records = legacyRecords,
                intentStore = intents,
                targetPolicy = LegacyDeletionTargetPolicy(layout),
                documentStore = documentStore,
                orphanTextSweep = OrphanTextArtifactSweep(
                    store = FileSystemOrphanTextArtifactStore(layout),
                    // Every document counts as living: these tests never exercise the OCR sweep.
                    existingDocumentIds = { candidates -> candidates },
                    dispatchers = dispatchers,
                    clock = System::currentTimeMillis,
                    graceWindowMillis = OrphanTextArtifactSweep.DEFAULT_GRACE_WINDOW_MILLIS,
                    readers = readers
                ),
                dispatchers = dispatchers,
                readers = readers
            ),
            readers,
            object : ArtifactMaterializationScheduler {
                override fun enqueue() = Unit
            }
        ) { "retire-${++minted}" }
    )

    @Test
    fun `a won compare-and-set puts a ref on the row and publishes the old file's intent`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)

        val replaced = replacer.replace(row(), RENDERED)

        assertTrue(replaced)
        assertTrue("the column must hold a ref, never a path", ArtifactRefCodec.looksLikeRef(checkNotNull(rows.column)))
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals("the committer took the rendered file", listOf(RENDERED), documentStore.deleted)
        assertEquals(1, rows.published.size)
        assertEquals(emptyList<String>(), intents.discarded)
        verifyBlocking(legacyRecords, times(1)) { pending(any()) }
    }

    @Test
    fun `an empty column opens no intent`() = runTest(dispatcher) {
        rows.column = null
        documentStore.produce(RENDERED)

        val replaced = replacer.replace(row(thumbnail = null), RENDERED)

        assertTrue(replaced)
        assertEquals(emptyList<String>(), intents.prepared)
        assertEquals(0, rows.published.size)
        verifyBlocking(legacyRecords, never()) { pending(any()) }
    }

    @Test
    fun `a lost compare-and-set keeps the column and takes everything back`() = runTest(dispatcher) {
        rows.column = NEWER
        documentStore.produce(RENDERED)

        val replaced = replacer.replace(row(), RENDERED)

        assertFalse(replaced)
        assertEquals(NEWER, rows.column)
        assertEverythingTakenBack()
    }

    @Test
    fun `a failed copy keeps the column and takes everything back`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        documentStore.failCopyOf(ArtifactKind.DOCUMENT_THUMBNAIL)

        val replaced = replacer.replace(row(), RENDERED)

        assertFalse(replaced)
        assertEquals(OLD_PATH, rows.column)
        assertEverythingTakenBack()
    }

    @Test
    fun `an intent that cannot be prepared keeps the reference and releases the render`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        intents.result = LegacyDeletionIntentPrepareResult.Failed

        val replaced = replacer.replace(row(), RENDERED)

        assertFalse(replaced)
        assertEquals(OLD_PATH, rows.column)
        assertFalse(documentStore.exists(RENDERED))
        assertEquals("nothing was reserved", emptyList<ArtifactState>(), database.states())
    }

    @Test
    fun `a locator the policy refuses stops nothing and leaves its file alone`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        intents.result = LegacyDeletionIntentPrepareResult.Quarantined

        val replaced = replacer.replace(row(), RENDERED)

        assertTrue(replaced)
        assertEquals(0, rows.published.size)
        assertFalse(OLD_PATH in documentStore.deleted)
    }

    @Test
    fun `a failure after the write ran takes everything back and travels on`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        rows.failAfterWrite = IllegalStateException("journal insert failed")

        val failure = runCatching { replacer.replace(row(), RENDERED) }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(OLD_PATH, rows.column)
        assertEverythingTakenBack()
    }

    @Test
    fun `a cancellation before the commit takes everything back`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        lateinit var caller: Job
        rows.beforePlan = { caller.cancel() }

        caller = launch { replacer.replace(row(), RENDERED) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(OLD_PATH, rows.column)
        assertEquals("the commit never started", emptyList<ArtifactState>(), database.states())
        assertFalse(documentStore.exists(RENDERED))
        assertEquals(intents.prepared, intents.discarded)
    }

    @Test
    fun `a cancellation behind the commit keeps the published intent and finishes it`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        lateinit var caller: Job
        rows.duringWrite = { caller.cancel() }

        caller = launch { replacer.replace(row(), RENDERED) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(ArtifactRefCodec.looksLikeRef(checkNotNull(rows.column)))
        assertEquals("a discarded payload would close as Missing", emptyList<String>(), intents.discarded)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertFalse(documentStore.exists(RENDERED))
        verifyBlocking(legacyRecords, times(1)) { pending(any()) }
    }

    private fun assertEverythingTakenBack() {
        assertEquals("the reserved ref is retired", listOf(ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertFalse("the render is the caller's to release", documentStore.exists(RENDERED))
        assertEquals(intents.prepared, intents.discarded)
        assertEquals(0, rows.published.size)
        assertFalse(OLD_PATH in documentStore.deleted)
    }

    private fun row(thumbnail: String? = OLD_PATH) = DocumentEntity(
        id = DOCUMENT_ID,
        fileName = "Synthetic.pdf",
        fileUri = "ref",
        thumbnailUri = thumbnail,
        createdAt = 1L,
        pageCount = 1
    )

    /** One thumbnail column in one transaction: a failing write leaves it as it found it. */
    private inner class FakeRows : DocumentThumbnailRows {
        var column: String? = OLD_PATH
        var published = emptyList<LegacyArtifactDeleteIntent>()
        var beforePlan: (() -> Unit)? = null
        var duringWrite: (() -> Unit)? = null
        var failAfterWrite: Exception? = null

        override suspend fun legacyThumbnailOf(row: DocumentEntity): LegacyArtifactTarget? {
            beforePlan?.invoke()
            return row.thumbnailUri?.let { LegacyArtifactTarget(ArtifactKind.DOCUMENT_THUMBNAIL, it, null) }
        }

        override suspend fun replaceWithinTransaction(
            row: DocumentEntity,
            encodedRef: String,
            retirement: ArtifactRetirementPlan
        ): Boolean {
            duringWrite?.invoke()
            if (column != row.thumbnailUri) return false
            failAfterWrite?.let { throw it }
            column = encodedRef
            database.ownerColumns += encodedRef
            published = retirement.legacyIntents
            return true
        }
    }

    private class FakeIntentStore : LegacyDeletionIntentStore {
        val prepared = mutableListOf<String>()
        val discarded = mutableListOf<String>()
        var result: LegacyDeletionIntentPrepareResult = LegacyDeletionIntentPrepareResult.Prepared

        override fun prepare(intentId: String, locator: String): LegacyDeletionIntentPrepareResult {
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
        const val OLD_PATH = "/files/Thumbnails/old.jpg"
        const val RENDERED = "/files/SecureThumbnails/rendered.bdthumb"
        const val NEWER = "/files/SecureThumbnails/newer.bdthumb"
    }
}
