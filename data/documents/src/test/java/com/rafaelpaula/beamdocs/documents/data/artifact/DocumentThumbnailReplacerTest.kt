package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.mock

/**
 * Who owns what after each exit of a thumbnail replacement, proved without a device: the column, the
 * ref the commit reserved and the rendered file. The old value's file is never touched: since D3
 * group 2 a legacy path names nothing.
 * `DocumentThumbnailRepairAndroidTest` proves the same exits against real Room.
 */
class DocumentThumbnailReplacerTest {

    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    private val database = FakeArtifactCommitDatabase(clock = { NOW })
    private val documentStore = FakeSecureDocumentStore()
    private val rows = FakeRows()
    private val readers = ArtifactReaderGate()
    private val logger = mock<PrivacyLogger>()
    private var minted = 0

    private val recovery = ArtifactCommitJournalRecovery(
        liveIntents = database.liveIntents,
        journal = database,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = { NOW },
        graceWindowMillis = 0L,
        readers = readers
    )
    private val replacer = DocumentThumbnailReplacer(
        artifacts = DocumentArtifactCommitter(
            liveIntents = database.liveIntents,
            store = database,
            recovery = recovery,
            documentStore = documentStore,
            dispatchers = dispatchers,
            intentIds = { "commit-${++minted}" }
        ),
        rows = rows,
        documentStore = documentStore,
        privacyLogger = logger
    )

    @Test
    fun `a won compare-and-set puts a ref on the row and leaves the old path's file alone`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)

        val replaced = replacer.replace(row(), RENDERED)

        assertTrue(replaced)
        assertTrue("the column must hold a ref, never a path", ArtifactRefCodec.looksLikeRef(checkNotNull(rows.column)))
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals("the committer took the rendered file", listOf(RENDERED), documentStore.deleted)
        assertFalse("a legacy path names nothing", OLD_PATH in documentStore.deleted)
    }

    @Test
    fun `an empty column gets a ref`() = runTest(dispatcher) {
        rows.column = null
        documentStore.produce(RENDERED)

        val replaced = replacer.replace(row(thumbnail = null), RENDERED)

        assertTrue(replaced)
        assertTrue(ArtifactRefCodec.looksLikeRef(checkNotNull(rows.column)))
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
    fun `a failure after the write ran takes everything back and travels on`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        rows.failAfterWrite = IllegalStateException("journal insert failed")

        val failure = runCatching { replacer.replace(row(), RENDERED) }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(OLD_PATH, rows.column)
        assertEverythingTakenBack()
    }

    @Test
    fun `a cancellation before the write keeps the column and releases the render`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        rows.failBeforeWrite = CancellationException("left the screen")

        val failure = runCatching { replacer.replace(row(), RENDERED) }.exceptionOrNull()

        assertTrue(failure is CancellationException)
        assertEquals(OLD_PATH, rows.column)
        assertFalse(documentStore.exists(RENDERED))
        assertFalse(OLD_PATH in documentStore.deleted)
    }

    @Test
    fun `a cancellation behind the commit keeps the new ref`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        lateinit var caller: Job
        rows.duringWrite = { caller.cancel() }

        caller = launch { replacer.replace(row(), RENDERED) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(ArtifactRefCodec.looksLikeRef(checkNotNull(rows.column)))
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertFalse(documentStore.exists(RENDERED))
    }

    @Test
    fun `a release that leaves the render behind reports it once`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        documentStore.refuseDeletionOf(RENDERED)
        rows.failBeforeWrite = CancellationException("left the screen")

        runCatching { replacer.replace(row(), RENDERED) }

        assertTrue(documentStore.exists(RENDERED))
        assertEquals(listOf("thumbnail_repair_release_failed"), loggedErrors())
    }

    @Test
    fun `a release that removes the render reports nothing`() = runTest(dispatcher) {
        documentStore.produce(RENDERED)
        rows.failBeforeWrite = CancellationException("left the screen")

        runCatching { replacer.replace(row(), RENDERED) }

        assertFalse(documentStore.exists(RENDERED))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    /** Raw codes of every `error` call: [com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode] is a value class. */
    private fun loggedErrors(): List<String> =
        mockingDetails(logger).invocations
            .filter { it.method.name.startsWith("error") }
            .map { it.arguments[0].toString() }

    private fun assertEverythingTakenBack() {
        assertEquals("the reserved ref is retired", listOf(ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        assertFalse("the render is the caller's to release", documentStore.exists(RENDERED))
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
        var failBeforeWrite: Throwable? = null
        var duringWrite: (() -> Unit)? = null
        var failAfterWrite: Exception? = null

        override suspend fun replaceWithinTransaction(row: DocumentEntity, encodedRef: String): Boolean {
            failBeforeWrite?.let { throw it }
            duringWrite?.invoke()
            if (column != row.thumbnailUri) return false
            failAfterWrite?.let { throw it }
            column = encodedRef
            database.ownerColumns += encodedRef
            return true
        }
    }

    private companion object {
        const val NOW = 1_000L
        const val DOCUMENT_ID = 7L
        const val OLD_PATH = "/files/Thumbnails/old.jpg"
        const val RENDERED = "/files/SecureThumbnails/rendered.bdthumb"
        const val NEWER = "/files/SecureThumbnails/newer.bdthumb"
    }
}
