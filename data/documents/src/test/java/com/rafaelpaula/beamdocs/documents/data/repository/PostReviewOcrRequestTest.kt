package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrRequestRow
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import java.util.Collections
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

/**
 * SEC2n: after a post-scan review, `requestOcrIf` reads the OCR state, decides with the post-scan
 * rule and writes `PENDING` under the document's OCR write lock, through the real use case and the
 * real `DocumentOcrStateImpl`.
 *
 * The fake DAO keeps one row (status, text, analysis) and logs every call in [events]. Gates park a
 * worker's write inside the DAO while it holds the lock. The post-review caller runs under its own
 * `Job()`, outside the test's children, so a request that never finishes fails an assertion instead
 * of hanging the test. Everything runs on the test scheduler; no sleeps.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PostReviewOcrRequestTest {

    private data class Row(val status: OcrStatus, val text: String?, val analysis: String?)

    private val events = Collections.synchronizedList(mutableListOf<String>())
    private val gates = mutableMapOf<OcrStatus, CompletableDeferred<Unit>>()
    private val reported = mutableListOf<Throwable>()
    private var row: Row? = Row(OcrStatus.NONE, text = null, analysis = null)
    private var onRead: suspend () -> Unit = {}
    private var onPendingWrite: suspend () -> Unit = {}
    private var onFailedWrite: suspend () -> Unit = {}
    private var schedulerFailure: Throwable? = null
    private var returned = false
    private var escaped: Throwable? = null
    private lateinit var caller: Job

    private lateinit var ocrState: DocumentOcrStateImpl
    private lateinit var useCase: EnqueueDocumentOcrUseCase

    @Before
    fun setup() {
        val dao: DocumentsDao = mock()
        val documentStore: SecureDocumentStore = mock()
        val artifactDao: DocumentOcrArtifactDao = mock()
        artifactDao.stub { onBlocking { getByDocumentId(any()) } doSuspendableAnswer { null } }
        dao.stub {
            onBlocking { getOcrRequestRow(any()) } doSuspendableAnswer {
                events += "read"
                onRead()
                row?.let { DocumentOcrRequestRow(it.status, it.text) }
            }
            onBlocking { updateOcrStatus(any(), anyOrNull(), any(), any()) } doSuspendableAnswer { invocation ->
                val status = invocation.getArgument<OcrStatus>(2)
                events += status.name
                gates[status]?.await()
                if (status == OcrStatus.PENDING) onPendingWrite()
                if (status == OcrStatus.FAILED) onFailedWrite()
                val clearAnalysis = invocation.getArgument<Boolean>(3)
                row = row?.let { current ->
                    Row(status, invocation.getArgument(1), current.analysis.takeUnless { clearAnalysis })
                }
            }
            onBlocking {
                updateOcrSuccessWithArtifact(
                    any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(),
                    anyOrNull(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any()
                )
            } doSuspendableAnswer { invocation ->
                events += "DONE"
                gates[OcrStatus.DONE]?.await()
                row = Row(OcrStatus.DONE, invocation.getArgument(1), analysis = "analysis")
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
            liveWrites = LiveOcrResultWrites(),
            dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined),
            clock = SystemDefaultZoneClock,
            privacyLogger = mock()
        )
        val scheduler = object : OcrScheduler {
            override fun enqueue(documentId: Long) {
                events += "enqueued"
                schedulerFailure?.let { throw it }
            }

            override fun cancel(documentId: Long) = throw UnsupportedOperationException("not part of a request")
        }
        useCase = EnqueueDocumentOcrUseCase(ocrState, scheduler)
    }

    /** AC1: a worker's PROCESSING write holds the lock; the request decides on it afterwards. */
    @Test
    fun aRunningRecognitionThatWrotePROCESSINGFirstIsLeftAlone() = runGated {
        gate(OcrStatus.PROCESSING)
        launch { ocrState.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PROCESSING) }
        runCurrent()
        startRequest()
        runCurrent()

        assertEquals("the request waits for the lock before reading", listOf("PROCESSING"), events)

        gates.getValue(OcrStatus.PROCESSING).complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("PROCESSING", "read"), events)
        assertEquals(OcrStatus.PROCESSING, row?.status)
        assertFinishedNormally()
    }

    /** AC2: a result write commits DONE with text under the lock; the request keeps it. */
    @Test
    fun aDoneResultCommittedFirstKeepsItsTextAndAnalysis() = runGated {
        gate(OcrStatus.DONE)
        launch { startResultWrite("result") }
        runCurrent()
        startRequest()
        runCurrent()

        assertEquals("the request waits for the lock before reading", listOf("DONE"), events)

        gates.getValue(OcrStatus.DONE).complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("DONE", "read"), events)
        assertEquals(Row(OcrStatus.DONE, "result", "analysis"), row)
        assertFinishedNormally()
    }

    /** AC3: the caller is cancelled inside the PENDING commit; the scheduler is still asked once. */
    @Test
    fun aCallerCancelledInsideThePendingCommitStillEnqueuesOnceThenIsCancelled() = runGated {
        onPendingWrite = {
            caller.cancel()
            // Room checks its caller's cancellation in its own context after committing.
            currentCoroutineContext().ensureActive()
        }
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "enqueued", "cancelled"), events)
        assertEquals(emptyList<Throwable>(), reported)
        assertEquals(OcrStatus.PENDING, row?.status)
        assertCancellationEscaped()
    }

    /** AC4: cancelled while waiting for the lock: nothing read, written or requested. */
    @Test
    fun aCallerCancelledWhileWaitingForTheLockWritesAndRequestsNothing() = runGated {
        gate(OcrStatus.PROCESSING)
        launch { ocrState.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.PROCESSING) }
        runCurrent()
        startRequest()
        runCurrent()
        caller.cancel()
        runCurrent()
        gates.getValue(OcrStatus.PROCESSING).complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("PROCESSING", "cancelled"), events)
        assertCancellationEscaped()
    }

    /** AC4: cancelled during a read that returns normally, or that fails. */
    @Test
    fun aCallerCancelledDuringTheReadWritesAndRequestsNothing() {
        listOf<suspend () -> Unit>(
            { caller.cancel() },
            {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        ).forEach { read ->
            setup()
            reset()
            onRead = read
            runGated {
                startRequest()
                advanceUntilIdle()

                assertEquals(listOf("read", "cancelled"), events)
                assertEquals(OcrStatus.NONE, row?.status)
                assertCancellationEscaped()
            }
        }
    }

    /** AC4: a caller already cancelled at the call reads at most, and writes nothing. */
    @Test
    fun aCallerCancelledBeforeTheCallWritesAndRequestsNothing() = runGated {
        caller = launch(Job()) {
            caller.cancel()
            runRequest()
        }
        advanceUntilIdle()

        assertEquals(listOf("cancelled"), events)
        assertCancellationEscaped()
    }

    /** AC5: a failed PENDING write is reported, then FAILED is written, under the held lock. */
    @Test
    fun aFailedPendingWriteIsReportedThenMarkedFailedWithoutEnqueuing() = runGated {
        val failure = IllegalStateException("db busy")
        onPendingWrite = { throw failure }
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "reported", "FAILED"), events)
        assertEquals(listOf<Throwable>(failure), reported)
        assertEquals(OcrStatus.FAILED, row?.status)
        assertFinishedNormally(expectReport = true)
    }

    /** AC5: a scheduler failure is reported, then FAILED is written. */
    @Test
    fun aSchedulerFailureIsReportedThenMarkedFailed() = runGated {
        val failure = IllegalStateException("worker unavailable")
        schedulerFailure = failure
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "enqueued", "reported", "FAILED"), events)
        assertEquals(listOf<Throwable>(failure), reported)
        assertEquals(OcrStatus.FAILED, row?.status)
        assertFinishedNormally(expectReport = true)
    }

    /** AC5: a cancellation that is not the caller's is a failure, as in SEC2m. */
    @Test
    fun aForeignCancellationFromTheSchedulerIsReportedAndMarkedFailed() = runGated {
        val foreign = CancellationException("work request cancelled")
        schedulerFailure = foreign
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "enqueued", "reported", "FAILED"), events)
        assertSame(foreign, reported.single())
        assertFinishedNormally(expectReport = true)
    }

    /** AC5: the caller cancelled while the PENDING write fails: report, FAILED, then cancellation. */
    @Test
    fun aCallerCancelledWhileThePendingWriteFailsReportsMarksFailedThenIsCancelled() = runGated {
        onPendingWrite = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "reported", "FAILED", "cancelled"), events)
        assertEquals(1, reported.size)
        assertEquals(OcrStatus.FAILED, row?.status)
        assertCancellationEscaped()
    }

    /** AC5: the caller cancelled while the FAILED write itself fails keeps the one report. */
    @Test
    fun aCallerCancelledWhileTheFailedWriteFailsKeepsTheReportThenIsCancelled() = runGated {
        schedulerFailure = IllegalStateException("worker unavailable")
        onFailedWrite = {
            caller.cancel()
            throw IllegalStateException("db closed")
        }
        startRequest()
        advanceUntilIdle()

        assertEquals(listOf("read", "PENDING", "enqueued", "reported", "FAILED", "cancelled"), events)
        assertSame(schedulerFailure, reported.single())
        assertCancellationEscaped()
    }

    /** SEC2o: a report that throws still leaves the row FAILED, then its exception reaches the caller. */
    @Test
    fun aThrowingReportStillMarksFailedThenReachesTheCaller() = runGated {
        schedulerFailure = IllegalStateException("worker unavailable")
        val reportFailure = IllegalStateException("tracker down")

        val thrown = runCatching {
            useCase.afterPostScanReview(DOCUMENT_ID) { throw reportFailure }
        }.exceptionOrNull()

        // Stack-trace recovery may hand on a copy, so the type and message identify it.
        assertTrue(thrown is IllegalStateException && thrown.message == reportFailure.message)
        assertEquals(listOf("read", "PENDING", "enqueued", "FAILED"), events)
        assertEquals(OcrStatus.FAILED, row?.status)
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    /** AC6: a read that fails or finds no row still starts OCR (C3). */
    @Test
    fun anUnreadableStateOrAMissingRowStillEnqueues() {
        listOf<() -> Unit>(
            { onRead = { throw IllegalStateException("db busy") } },
            { row = null }
        ).forEach { arrange ->
            setup()
            reset()
            arrange()
            runGated {
                startRequest()
                advanceUntilIdle()

                assertEquals(listOf("read", "PENDING", "enqueued"), events)
                assertFinishedNormally()
            }
        }
    }

    /** AC6: the post-scan rule decides on the locked read as it did on the snapshot. */
    @Test
    fun thePostScanRuleOutcomesAreUnchanged() {
        mapOf(
            Row(OcrStatus.NONE, null, null) to true,
            Row(OcrStatus.FAILED, null, null) to true,
            Row(OcrStatus.NO_TEXT, null, null) to true,
            Row(OcrStatus.DONE, " ", null) to true,
            Row(OcrStatus.PENDING, null, null) to false,
            Row(OcrStatus.PROCESSING, null, null) to false,
            Row(OcrStatus.DONE, "text", "analysis") to false
        ).forEach { (current, requested) ->
            setup()
            reset()
            row = current
            runGated {
                startRequest()
                advanceUntilIdle()

                val expected = if (requested) listOf("read", "PENDING", "enqueued") else listOf("read")
                assertEquals("$current", expected, events)
                assertFinishedNormally()
            }
        }
    }

    private fun assertFinishedNormally(expectReport: Boolean = false) {
        assertTrue("the request must finish", caller.isCompleted)
        assertTrue("the request must return", returned)
        assertNull(escaped)
        if (!expectReport) assertEquals(emptyList<Throwable>(), reported)
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    private fun assertCancellationEscaped() {
        assertTrue("the request must finish", caller.isCompleted)
        assertFalse("the call must not return", returned)
        assertTrue(escaped is CancellationException)
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    private fun TestScope.startRequest() {
        caller = launch(Job()) { runRequest() }
    }

    private suspend fun runRequest() {
        try {
            useCase.afterPostScanReview(DOCUMENT_ID) { error ->
                reported += error
                events += "reported"
            }
            returned = true
        } catch (cancellation: CancellationException) {
            escaped = cancellation
            events += "cancelled"
            throw cancellation
        }
    }

    private suspend fun startResultWrite(text: String) {
        ocrState.updateOcrSuccessWithArtifact(
            id = DOCUMENT_ID,
            text = text,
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
                layoutHash = "layout",
                extractedTextHash = "text",
                qualitySummaryJson = null,
                layoutJson = null,
                extractedTextSnapshot = null
            )
        )
    }

    private fun reset() {
        events.clear()
        gates.clear()
        reported.clear()
        row = Row(OcrStatus.NONE, text = null, analysis = null)
        onRead = {}
        onPendingWrite = {}
        onFailedWrite = {}
        schedulerFailure = null
        returned = false
        escaped = null
    }

    private fun gate(status: OcrStatus) {
        gates[status] = CompletableDeferred()
    }

    /** Opens every gate when the body ends, so a failed assertion never leaves a write waiting. */
    private fun runGated(block: suspend TestScope.() -> Unit) = runTest {
        try {
            block()
        } finally {
            gates.values.forEach { it.complete(Unit) }
        }
    }

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}
