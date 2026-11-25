package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

/**
 * SEC2k: one OCR result write per document at a time, from reading the earlier result until the
 * files are settled.
 *
 * The disk is modelled the way `SecureTextArtifactFiles` names files: the first name not taken by
 * a file that exists right now, starting with the unsuffixed `document_<id>_<kind>.bdtxt`. A
 * counter would give every write a fresh name and hide the reuse of a freed path, which is the
 * defect. Each write is told apart by its label, which is also its text content, so every check
 * reads what a row's files hold, not only that they exist.
 *
 * Interleavings are forced with gates in the fake DAOs (one thread, the test scheduler), or, where
 * the overlap sits inside a blocking file call, with two single-thread executors: a task queued on a
 * write's executor after the write runs only once that write has finished or suspended. No sleeps.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OcrResultWriteSerializationTest {

    private val disk = FirstFreeNameDisk()
    private val rows = Collections.synchronizedMap(HashMap<Long, DocumentOcrArtifactEntity>())
    private val reads = AtomicInteger()
    private val readGates = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()
    private val commitGates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val commitFailures = ConcurrentHashMap.newKeySet<String>()
    private val cancelAfterCommit = ConcurrentHashMap.newKeySet<String>()
    private val saveFailures = ConcurrentHashMap.newKeySet<String>()
    private val cancelWhileSaving = ConcurrentHashMap.newKeySet<String>()
    private val saved = Collections.synchronizedList(mutableListOf<String>())
    private val committed = Collections.synchronizedList(mutableListOf<String>())
    private val failures = ConcurrentHashMap<String, Throwable>()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val executors = mutableListOf<ExecutorService>()
    private val latches = Collections.synchronizedList(mutableListOf<CountDownLatch>())
    private val liveWrites = LiveOcrResultWrites()

    private lateinit var ocrState: DocumentOcrStateImpl

    @Before
    fun setup() {
        val dao: DocumentsDao = mock()
        val artifactDao: DocumentOcrArtifactDao = mock()
        val documentStore: SecureDocumentStore = mock()
        whenever(documentStore.saveTextArtifact(any(), any(), any())).thenAnswer { invocation ->
            val content = invocation.getArgument<String>(2)
            val label = content.substringBefore(':')
            if (label in cancelWhileSaving) jobs.getValue(label).cancel()
            if (label in saveFailures) {
                null
            } else {
                saved += label
                disk.save(invocation.getArgument(0), invocation.getArgument(1), content)
            }
        }
        whenever(documentStore.deleteTextArtifact(anyOrNull())).thenAnswer { invocation ->
            disk.delete(invocation.getArgument(0))
        }
        artifactDao.stub {
            onBlocking { getByDocumentId(any()) } doSuspendableAnswer { invocation ->
                val row = rows[invocation.getArgument<Long>(0)]
                readGates[reads.incrementAndGet()]?.await()
                row
            }
        }
        dao.stub {
            onBlocking {
                updateOcrSuccessWithArtifact(
                    any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(),
                    anyOrNull(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any()
                )
            } doSuspendableAnswer { invocation ->
                val label = invocation.getArgument<String>(1)
                commitGates[label]?.await()
                if (label in commitFailures) throw IllegalStateException("commit")
                rows[invocation.getArgument<Long>(0)] = invocation.getArgument(ARTIFACT_ARGUMENT)
                committed += label
                if (label in cancelAfterCommit) {
                    // Room's order: committed, then the caller's cancellation is reported.
                    jobs.getValue(label).cancel()
                    currentCoroutineContext().ensureActive()
                }
            }
        }
        ocrState = DocumentOcrStateImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = DocumentArtifactPaths(
                LegacyArtifactLocatorResolver(),
                ArtifactStoragePathResolver(mock<ArtifactRegistry>(), documentStore)
            ),
            liveWrites = liveWrites,
            dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
            clock = SystemDefaultZoneClock,
            privacyLogger = mock()
        )
    }

    @After
    fun tearDown() {
        executors.forEach { it.shutdownNow() }
    }

    /** Defect (a): B read the earlier result, A committed and freed its paths, B saved into them. */
    @Test
    fun aWriteThatReadTheEarlierResultBeforeAnOverlappingCommitKeepsEveryFileItsRowNames() = runGated {
        givenAnEarlierResult()
        val aCommits = gateCommit("A")
        val bReads = gateRead(2)

        startWrite("A")
        runCurrent()
        startWrite("B")
        runCurrent()
        aCommits.complete(Unit)
        runCurrent()
        bReads.complete(Unit)
        advanceUntilIdle()

        assertRowResolvesTo("B")
        assertEquals("nothing but the row's files is left", rowRefs(), disk.paths())
    }

    /** Defect (b): both writes picked the same free name; the cancelled older one deleted it. */
    @Test
    fun anOlderWriteCancelledWhileItWritesAFileNeverRemovesAFileTheNewerRowNames() = runGated {
        givenAnEarlierResult()
        val aChoseAName = CompletableDeferred<Unit>()
        val releaseA = latch()
        disk.onNameChosen = { label ->
            if (label == "A" && aChoseAName.complete(Unit)) releaseA.await()
        }
        val threadB = singleThread()

        val a = startWrite("A", context = singleThread())
        aChoseAName.await()
        val b = startWrite("B", context = threadB)
        withContext(threadB) {} // B has finished, or waits for the document
        a.cancel()
        releaseA.countDown()
        a.join()
        b.join()

        assertTrue("the older write was cancelled", a.isCancelled)
        assertRowResolvesTo("B")
        assertEquals("nothing but the row's files is left", rowRefs(), disk.paths())
    }

    /** The lock is held until the files are settled, not only until the row is written. */
    @Test
    fun aFollowingWriteDoesNotReadTheRowBeforeTheEarlierWriteHasSettledItsFiles() = runGated {
        givenAnEarlierResult()
        val aSettles = CompletableDeferred<Unit>()
        val releaseA = latch()
        disk.onDelete = { if (aSettles.complete(Unit)) releaseA.await() }
        val threadB = singleThread()

        val a = startWrite("A", context = singleThread())
        aSettles.await()
        val b = startWrite("B", context = threadB)
        withContext(threadB) {}
        val readsWhileASettles = reads.get()
        releaseA.countDown()
        a.join()
        b.join()

        assertEquals("only A had read the row while A settled", 1, readsWhileASettles)
        assertRowResolvesTo("B")
        assertEquals(rowRefs(), disk.paths())
    }

    @Test
    fun writesForDifferentDocumentsDoNotWaitForEachOther() = runGated {
        givenAnEarlierResult(DOCUMENT_ID)
        givenAnEarlierResult(OTHER_DOCUMENT_ID)
        val aCommits = gateCommit("A")

        val a = startWrite("A")
        runCurrent()
        val b = startWrite("B", documentId = OTHER_DOCUMENT_ID)
        runCurrent()

        assertTrue("the other document's write finished", b.isCompleted)
        assertFalse("while the first one still waits to commit", a.isCompleted)
        assertRowResolvesTo("B", OTHER_DOCUMENT_ID)
        aCommits.complete(Unit)
        advanceUntilIdle()
        assertRowResolvesTo("A")
    }

    @Test
    fun theLockIsReleasedAfterASuccessfulWrite() = runGated {
        assertTheNextWriteCompletesAfterA()
        assertEquals(listOf("A", "B"), committed.toList())
    }

    @Test
    fun theLockIsReleasedAfterAFileSaveFailure() = runGated {
        saveFailures += "A"
        assertTheNextWriteCompletesAfterA()
        assertTrue(failures["A"] is IllegalStateException)
    }

    @Test
    fun theLockIsReleasedAfterARowWriteFailure() = runGated {
        commitFailures += "A"
        assertTheNextWriteCompletesAfterA()
        assertEquals("commit", failures["A"]?.message)
    }

    @Test
    fun theLockIsReleasedAfterACancellationBeforeTheCommit() = runGated {
        cancelWhileSaving += "A"
        assertTheNextWriteCompletesAfterA()
        assertTrue(jobs.getValue("A").isCancelled)
        assertEquals(listOf("B"), committed.toList())
    }

    @Test
    fun theLockIsReleasedAfterACancellationReportedAfterTheCommit() = runGated {
        cancelAfterCommit += "A"
        assertTheNextWriteCompletesAfterA()
        assertTrue(jobs.getValue("A").isCancelled)
        assertEquals(listOf("A", "B"), committed.toList())
    }

    @Test
    fun aWriteCancelledWhileItWaitsForTheDocumentWritesNothingAndLeavesTheHolderAlone() = runGated {
        givenAnEarlierResult()
        val aCommits = gateCommit("A")

        startWrite("A")
        runCurrent()
        val b = startWrite("B")
        runCurrent()
        b.cancel()
        runCurrent()
        aCommits.complete(Unit)
        advanceUntilIdle()

        assertTrue(b.isCancelled)
        assertFalse("the waiting write saved no file", "B" in saved)
        assertEquals("only the holder committed", listOf("A"), committed.toList())
        assertRowResolvesTo("A")
        assertEquals(rowRefs(), disk.paths())
        assertEquals(0, ocrState.resultWriteLockEntries())
        assertFalse(liveWrites.isLive(DOCUMENT_ID))
    }

    /** A waiter that leaves never removes the entry a holder and a later waiter still use. */
    @Test
    fun aLockEntryStaysWhileAnyWriterHoldsOrWaitsAndGoesWithTheLast() = runGated {
        givenAnEarlierResult()
        val aCommits = gateCommit("A")

        startWrite("A")
        runCurrent()
        val b = startWrite("B")
        runCurrent()
        assertEquals(1, ocrState.resultWriteLockEntries())
        b.cancel()
        runCurrent()
        startWrite("C")
        runCurrent()

        assertEquals("C has not read the row while A holds the document", 1, reads.get())
        assertFalse("C has saved no file while A holds the document", "C" in saved)
        assertEquals(1, ocrState.resultWriteLockEntries())
        aCommits.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("A", "C"), committed.toList())
        assertRowResolvesTo("C")
        assertEquals(rowRefs(), disk.paths())
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    /**
     * A ends the way its setup says while B for the same document already waits for it; B then
     * completes and owns the row. B waits from before A ends, so a lock entry that a finished A
     * left behind cannot hide a lock A never released.
     */
    private fun TestScope.assertTheNextWriteCompletesAfterA() {
        givenAnEarlierResult()
        val aReads = gateRead(1)
        startWrite("A")
        runCurrent()
        val b = startWrite("B")
        runCurrent()
        aReads.complete(Unit)
        advanceUntilIdle()
        val bCompleted = b.isCompleted
        b.cancel() // never leave a waiter behind for runTest to wait on
        assertTrue("the following write completed", bCompleted && !b.isCancelled)
        assertRowResolvesTo("B")
        assertEquals("nothing but the row's files is left", rowRefs(), disk.paths())
        assertEquals("no lock entry is left", 0, ocrState.resultWriteLockEntries())
        assertFalse(liveWrites.isLive(DOCUMENT_ID))
    }

    private fun TestScope.startWrite(
        label: String,
        documentId: Long = DOCUMENT_ID,
        context: CoroutineContext = EmptyCoroutineContext
    ): Job = launch(context, start = CoroutineStart.LAZY) {
        try {
            write(label, documentId)
        } catch (failure: IllegalStateException) {
            if (failure is CancellationException) throw failure
            failures[label] = failure
        }
    }.also { job ->
        jobs[label] = job
        job.start()
    }

    private suspend fun write(label: String, documentId: Long) = ocrState.updateOcrSuccessWithArtifact(
        id = documentId,
        text = label,
        category = null,
        suggestedName = null,
        analysisType = null,
        analysisIssuer = null,
        analysisDate = null,
        analysisConfidence = null,
        analysisSignalFingerprint = null,
        artifact = OcrArtifactWrite(
            status = DocumentOcrArtifactStatus.READY,
            errorCode = null,
            needsReprocess = false,
            lastProcessedAt = 2L,
            sourceKind = "OCR",
            engine = "ML_KIT_TEXT_RECOGNITION_LATIN",
            engineVersion = "bundled-latin-v1",
            artifactVersion = 1,
            layoutVersion = 1,
            readingOrderVersion = 1,
            derivedTextVersion = 1,
            layoutHash = "layout-$label",
            extractedTextHash = "text-$label",
            qualitySummaryJson = null,
            layoutJson = "$label:layout",
            extractedTextSnapshot = "$label:snapshot"
        )
    )

    private fun givenAnEarlierResult(documentId: Long = DOCUMENT_ID) {
        rows[documentId] = DocumentOcrArtifactEntity(
            documentId = documentId,
            status = DocumentOcrArtifactStatus.READY,
            artifactVersion = 1,
            layoutVersion = 1,
            readingOrderVersion = 1,
            derivedTextVersion = 1,
            layoutJson = disk.save(documentId, SecureTextArtifactKind.OCR_LAYOUT, "P:layout"),
            extractedTextSnapshot = disk.save(documentId, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "P:snapshot"),
            createdAt = 1L,
            updatedAt = 1L
        )
    }

    /**
     * [runTest] that opens every gate and latch when the body ends, so a failing assertion never
     * leaves a write waiting under `NonCancellable` for runTest to wait on.
     */
    private fun runGated(block: suspend TestScope.() -> Unit) = runTest {
        try {
            block()
        } finally {
            commitGates.values.forEach { it.complete(Unit) }
            readGates.values.forEach { it.complete(Unit) }
            latches.forEach { it.countDown() }
        }
    }

    private fun latch() = CountDownLatch(1).also { latches += it }

    private fun gateCommit(label: String) = CompletableDeferred<Unit>().also { commitGates[label] = it }

    private fun gateRead(index: Int) = CompletableDeferred<Unit>().also { readGates[index] = it }

    private fun singleThread(): CoroutineContext =
        Executors.newSingleThreadExecutor().also { executors += it }.asCoroutineDispatcher()

    private fun rowRefs(documentId: Long = DOCUMENT_ID): Set<String> = rows[documentId].let { row ->
        setOfNotNull(row?.layoutJson, row?.extractedTextSnapshot, row?.qualitySummaryJson)
    }

    private fun assertRowResolvesTo(label: String, documentId: Long = DOCUMENT_ID) {
        val row = checkNotNull(rows[documentId])
        assertEquals("the row's layout file holds $label's result", "$label:layout", disk.contentOf(row.layoutJson))
        assertEquals(
            "the row's text file holds $label's result",
            "$label:snapshot",
            disk.contentOf(row.extractedTextSnapshot)
        )
    }

    /**
     * Files by path, named like `FileNamingUtils.getUniqueName`: the first of `name`, `name_1`,
     * `name_2`, ... that no existing file holds. The name is chosen before the file is written, as
     * the real check-then-create does; [onNameChosen] runs in between.
     */
    private class FirstFreeNameDisk {
        private val files = HashMap<String, String>()

        @Volatile
        var onNameChosen: (label: String) -> Unit = {}

        @Volatile
        var onDelete: () -> Unit = {}

        fun save(documentId: Long, kind: SecureTextArtifactKind, content: String): String {
            val base = "/files/text/document_${documentId}_${kind.name.lowercase()}"
            val path = synchronized(files) {
                generateSequence(0) { it + 1 }
                    .map { n -> if (n == 0) "$base.bdtxt" else "${base}_$n.bdtxt" }
                    .first { it !in files }
            }
            onNameChosen(content.substringBefore(':'))
            synchronized(files) { files[path] = content }
            return path
        }

        fun delete(path: String?): Boolean {
            onDelete()
            synchronized(files) { files.remove(path) }
            return true
        }

        fun contentOf(path: String?): String? = synchronized(files) { files[path] }

        fun paths(): Set<String> = synchronized(files) { files.keys.toSet() }
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        const val OTHER_DOCUMENT_ID = 8L
        const val ARTIFACT_ARGUMENT = 12
    }
}
