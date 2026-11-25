package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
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
import kotlin.coroutines.cancellation.CancellationException

/**
 * C0.9: the OCR result write decides which text files go by what the row ended up naming, never by
 * whether an exception arrived. Room can commit `updateOcrSuccessWithArtifact` and still report the
 * caller's cancellation afterwards (seen on A065 in C0.6-C0.8), so the fake DAO does exactly that.
 *
 * The files are a set: a path is "on disk" while it is in [files]. The row is [storedArtifact]; the
 * fake DAO writes it the way the real `@Transaction` does. Since D1b the write has no derived cache
 * at all, and a retired cache file on disk is the cleanup pass's, not this write's.
 */
class DocumentsRepositoryOcrWriteOutcomeTest {

    private val files = mutableSetOf<String>()
    private var storedArtifact: DocumentOcrArtifactEntity? = null
    private var savedCount = 0
    private var caller: Job? = null
    private var returned = false
    private var cancelCallerWhileSaving = false
    private val liveWrites = LiveOcrResultWrites()
    private val logger: PrivacyLogger = mock()
    private val undeletable = mutableSetOf<String>()
    private val liveAtSave = mutableListOf<Boolean>()
    private val liveAtSettle = mutableListOf<Boolean>()

    private lateinit var dao: DocumentsDao
    private lateinit var repository: DocumentOcrStateImpl

    @Before
    fun setup() {
        dao = mock()
        val artifactDao: DocumentOcrArtifactDao = mock()
        val documentStore: SecureDocumentStore = mock()
        val registry: ArtifactRegistry = mock()
        val locators = LegacyArtifactLocatorResolver()
        val artifactPaths = DocumentArtifactPaths(
            locators,
            ArtifactStoragePathResolver(registry, documentStore)
        )
        val dispatchers = CoroutineDispatchers(
            main = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined
        )

        whenever(documentStore.saveTextArtifact(any(), any(), any())).thenAnswer { invocation ->
            val kind = invocation.arguments[1] as SecureTextArtifactKind
            liveAtSave += liveWrites.isLive(DOCUMENT_ID)
            if (cancelCallerWhileSaving) checkNotNull(caller).cancel()
            "/files/text/new_${kind.name.lowercase()}_${++savedCount}.bdtxt".also { files += it }
        }
        whenever(documentStore.deleteTextArtifact(anyOrNull())).thenAnswer { invocation ->
            liveAtSettle += liveWrites.isLive(DOCUMENT_ID)
            val ref = invocation.arguments[0] as? String
            if (ref != null && ref !in undeletable) files.remove(ref)
            ref == null || ref !in files
        }
        artifactDao.stub { onBlocking { getByDocumentId(DOCUMENT_ID) } doSuspendableAnswer { storedArtifact } }

        repository = DocumentOcrStateImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = documentStore,
            artifactPaths = artifactPaths,
            liveWrites = liveWrites,
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock,
            privacyLogger = logger
        )
    }

    @Test
    fun aCancellationReportedAfterTheCommitKeepsTheFilesTheRowNowNames() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact ->
            commit(artifact)
            cancelCallerAfterCommit()
        }

        val job = launchCaller { writeResult() }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("every file the row names is still there", emptySet<String>(), missingFilesOfTheRow())
    }

    @Test
    fun aCancellationReportedAfterTheCommitRemovesTheFilesTheRowNoLongerNames() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact ->
            commit(artifact)
            cancelCallerAfterCommit()
        }

        val job = launchCaller { writeResult() }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("only files the row names are left", namedByTheRow() + RETIRED_CACHE, files.toSet())
    }

    /** D1b: the write neither builds a cache nor settles a retired one; the cleanup pass owns it. */
    @Test
    fun aCommittedWriteLeavesARetiredCacheFileToItsCleanup() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact -> commit(artifact) }

        writeResult()

        assertTrue(RETIRED_CACHE in files)
        assertTrue(
            "no derived kind is written",
            files.none { it.contains("ocr_derived") && it != RETIRED_CACHE }
        )
    }

    @Test
    fun aFailureBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        daoWrite { throw IllegalStateException("write") }

        val thrown = runCatching { writeResult() }.exceptionOrNull()

        assertEquals("write", thrown?.message)
        assertEquals(earlierFiles, files.toSet())
        assertEquals(emptySet<String>(), missingFilesOfTheRow())
    }

    @Test
    fun aCancellationBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        daoWrite {
            checkNotNull(caller).cancel()
            throw CancellationException("cancelled_before_commit")
        }

        val job = launchCaller { writeResult() }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals(earlierFiles, files.toSet())
    }

    @Test
    fun aCancellationWhileTheFilesAreWrittenStopsBeforeTheRow() = runTest {
        givenAnEarlierResult()
        val earlierFiles = files.toSet()
        cancelCallerWhileSaving = true
        daoWrite { artifact -> commit(artifact) }

        val job = launchCaller { writeResult() }

        assertTrue("the cancellation reaches the caller", job.isCancelled)
        assertFalse("the write does not return as if nothing happened", returned)
        assertEquals("the row keeps the earlier result", OLD_LAYOUT, storedArtifact?.layoutJson)
        assertEquals(earlierFiles, files.toSet())
    }

    @Test
    fun aCommittedWriteKeepsTheNewFilesAndRemovesTheEarlierOnes() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact -> commit(artifact) }

        writeResult()

        assertEquals(emptySet<String>(), missingFilesOfTheRow())
        assertEquals("only files the row names are left", namedByTheRow() + RETIRED_CACHE, files.toSet())
    }

    /** SEC2j criterion 5: the sweep sees the document as live from before its first file until settled. */
    @Test
    fun aCommittedWriteHoldsTheDocumentLiveFromTheFirstFileUntilItsFilesAreSettled() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact -> commit(artifact) }

        writeResult()

        assertLiveThroughoutAndReleased()
    }

    @Test
    fun aFailedWriteHoldsTheDocumentLiveUntilItsFilesAreSettled() = runTest {
        givenAnEarlierResult()
        daoWrite { throw IllegalStateException("write") }

        runCatching { writeResult() }

        assertLiveThroughoutAndReleased()
    }

    @Test
    fun aCancelledWriteHoldsTheDocumentLiveUntilItsFilesAreSettled() = runTest {
        givenAnEarlierResult()
        cancelCallerWhileSaving = true
        daoWrite { artifact -> commit(artifact) }

        val job = launchCaller { writeResult() }

        assertTrue(job.isCancelled)
        assertLiveThroughoutAndReleased()
    }

    @Test
    fun aWriteThatFailsBeforeItsFirstFileStillLeavesTheRegistry() = runTest {
        val artifactDao = mock<DocumentOcrArtifactDao>()
        artifactDao.stub { onBlocking { getByDocumentId(DOCUMENT_ID) } doSuspendableAnswer { error("db closed") } }
        val failing = DocumentOcrStateImpl(
            dao = dao,
            artifactDao = artifactDao,
            documentStore = mock(),
            artifactPaths = mock(),
            liveWrites = liveWrites,
            dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
            clock = SystemDefaultZoneClock,
            privacyLogger = logger
        )

        runCatching { writeResult(failing) }

        assertFalse(liveWrites.isLive(DOCUMENT_ID))
    }

    /** SEC2j criterion 2: a file the settle cannot delete never fails the result; it is counted once. */
    @Test
    fun aCommittedResultWhoseEarlierFilesStayStillSucceedsAndCountsThemOnce() = runTest {
        givenAnEarlierResult()
        undeletable += setOf(OLD_LAYOUT, OLD_SNAPSHOT)
        daoWrite { artifact -> commit(artifact) }

        writeResult()

        assertTrue(files.containsAll(setOf(OLD_LAYOUT, OLD_SNAPSHOT)))
        assertEquals(emptySet<String>(), missingFilesOfTheRow())
        assertEquals(listOf("ocr_result_file_delete_failed count=2"), loggedWarnings())
    }

    @Test
    fun aFailedWriteWhoseNewFilesStayReportsItsOwnFailureAndCountsThem() = runTest {
        givenAnEarlierResult()
        documentStoreForUndeletableNewFiles()
        daoWrite { throw IllegalStateException("write") }

        val thrown = runCatching { writeResult() }.exceptionOrNull()

        assertEquals("write", thrown?.message)
        assertEquals(listOf("ocr_result_file_delete_failed count=2"), loggedWarnings())
    }

    @Test
    fun aSettleThatDeletesEverythingLogsNothing() = runTest {
        givenAnEarlierResult()
        daoWrite { artifact -> commit(artifact) }

        writeResult()

        assertEquals(emptyList<String>(), loggedWarnings())
    }

    private fun assertLiveThroughoutAndReleased() {
        assertTrue("files were written", liveAtSave.isNotEmpty())
        assertTrue("files were settled", liveAtSettle.isNotEmpty())
        assertTrue("live while the files are written", liveAtSave.all { it })
        assertTrue("live while the files are settled", liveAtSettle.all { it })
        assertFalse("released after the settle", liveWrites.isLive(DOCUMENT_ID))
    }

    /** Every new file this write saves refuses to go. */
    private fun documentStoreForUndeletableNewFiles() {
        undeletable += (1..10).flatMap { n ->
            SecureTextArtifactKind.entries.map { kind -> "/files/text/new_${kind.name.lowercase()}_$n.bdtxt" }
        }
    }

    /** Code and metadata of every `warn` call; the metadata is the count-only log form. */
    private fun loggedWarnings(): List<String> =
        org.mockito.Mockito.mockingDetails(logger).invocations
            .filter { it.method.name.startsWith("warn") }
            .map { "${it.arguments[0]} ${(it.arguments[1] as com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata).asLogString()}" }

    private fun givenAnEarlierResult() {
        storedArtifact = DocumentOcrArtifactEntity(
            documentId = DOCUMENT_ID,
            status = DocumentOcrArtifactStatus.READY,
            artifactVersion = 1,
            layoutVersion = 1,
            readingOrderVersion = 1,
            derivedTextVersion = 1,
            layoutJson = OLD_LAYOUT,
            extractedTextSnapshot = OLD_SNAPSHOT,
            createdAt = 1L,
            updatedAt = 1L
        )
        files += setOf(OLD_LAYOUT, OLD_SNAPSHOT, RETIRED_CACHE)
    }

    private suspend fun TestScope.launchCaller(block: suspend () -> Unit): Job =
        launch(start = CoroutineStart.LAZY) {
            block()
            returned = true
        }.also { job ->
            caller = job
            job.join()
        }

    /**
     * Room's order: the transaction has committed, the caller's job is cancelled meanwhile, and the
     * call reports that cancellation only where the calling context can see it. Under
     * `NonCancellable` the write returns, and the caller meets the cancellation at its next check.
     */
    private suspend fun cancelCallerAfterCommit() {
        checkNotNull(caller).cancel()
        currentCoroutineContext().ensureActive()
    }

    private fun commit(artifact: DocumentOcrArtifactEntity) {
        storedArtifact = artifact
    }

    private fun daoWrite(write: suspend (DocumentOcrArtifactEntity) -> Unit) {
        dao.stub {
            onBlocking {
                updateOcrSuccessWithArtifact(
                    any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(),
                    anyOrNull(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any()
                )
            } doSuspendableAnswer { invocation ->
                write(invocation.getArgument(ARTIFACT_ARGUMENT))
            }
        }
    }

    private suspend fun writeResult(target: DocumentOcrStateImpl = repository) {
        target.updateOcrSuccessWithArtifact(
            id = DOCUMENT_ID,
            text = "new text",
            category = "bank",
            suggestedName = null,
            analysisType = "BANK",
            analysisIssuer = null,
            analysisDate = null,
            analysisConfidence = 0.7f,
            analysisSignalFingerprint = "fingerprint",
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
                layoutHash = "new-layout-hash",
                extractedTextHash = "new-text-hash",
                qualitySummaryJson = null,
                layoutJson = """{"layoutVersion":1}""",
                extractedTextSnapshot = "new text"
            )
        )
    }

    private fun namedByTheRow(): Set<String> = setOfNotNull(
        storedArtifact?.layoutJson,
        storedArtifact?.extractedTextSnapshot,
        storedArtifact?.qualitySummaryJson
    )

    private fun missingFilesOfTheRow(): Set<String> = namedByTheRow() - files

    private companion object {
        const val DOCUMENT_ID = 7L
        const val ARTIFACT_ARGUMENT = 12
        const val OLD_LAYOUT = "/files/text/old_layout.bdtxt"
        const val OLD_SNAPSHOT = "/files/text/old_snapshot.bdtxt"
        const val RETIRED_CACHE = "/files/text/document_7_ocr_derived_entities.bdtxt"
    }
}
