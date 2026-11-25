package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactStatus
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrArtifactWrite
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

/**
 * SEC2l: in one process `updateOcrStatus` and `updateOcrSuccessWithArtifact` take the same lock
 * for a document, so a status write enters the DAO only after a result write holding that lock has
 * released it.
 *
 * The fake DAOs record each call as `<status>:<document>` and keep the row's OCR text, so a check
 * reads both the order and which write's text the row ends with. Gates inside the fake DAOs park a
 * write mid-call; everything runs on the test scheduler. No sleeps.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OcrStatusWriteOrderingTest {

    private val calls = Collections.synchronizedList(mutableListOf<String>())
    private val texts = ConcurrentHashMap<Long, String>()
    private val clearedAnalysis = Collections.synchronizedList(mutableListOf<Boolean>())
    private val gates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val failingCalls = ConcurrentHashMap.newKeySet<String>()

    private lateinit var ocrState: DocumentOcrStateImpl

    @Before
    fun setup() {
        val dao: DocumentsDao = mock()
        val documentStore: SecureDocumentStore = mock()
        val artifactDao: DocumentOcrArtifactDao = mock()
        artifactDao.stub { onBlocking { getByDocumentId(any()) } doSuspendableAnswer { null } }
        dao.stub {
            onBlocking {
                updateOcrSuccessWithArtifact(
                    any(), any(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull(),
                    anyOrNull(), anyOrNull(), anyOrNull(), any(), anyOrNull(), any()
                )
            } doSuspendableAnswer { invocation ->
                val documentId = invocation.getArgument<Long>(0)
                val call = "${OcrStatus.DONE}:$documentId"
                gates[call]?.await()
                texts[documentId] = invocation.getArgument(1)
                calls += call
            }
            onBlocking { updateOcrStatus(any(), anyOrNull(), any(), any()) } doSuspendableAnswer { invocation ->
                val documentId = invocation.getArgument<Long>(0)
                val call = "${invocation.getArgument<OcrStatus>(2)}:$documentId"
                calls += call
                gates[call]?.await()
                if (call in failingCalls) throw IllegalStateException("status write")
                val text = invocation.getArgument<String?>(1)
                if (text == null) texts.remove(documentId) else texts[documentId] = text
                clearedAnalysis += invocation.getArgument<Boolean>(3)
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
    }

    /** AC1: a cancelled result write parked in its commit; the status write waits for it. */
    @Test
    fun aNoTextStatusWaitsForACancelledResultWriteParkedInItsCommitAndClearsItsText() = runGated {
        val aCommits = gate("${OcrStatus.DONE}:$DOCUMENT_ID")
        val a = startResultWrite("A")
        runCurrent()
        a.cancel()
        startStatusWrite(null, OcrStatus.NO_TEXT)
        runCurrent()

        assertEquals("B has not entered the DAO while A holds the lock", emptyList<String>(), calls)

        aCommits.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("DONE:$DOCUMENT_ID", "NO_TEXT:$DOCUMENT_ID"), calls)
        assertNull("NO_TEXT leaves no text", texts[DOCUMENT_ID])
        assertTrue(a.isCancelled)
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    /** AC1: the analysis-failure path keeps the text it recognised; it lands after A's commit. */
    @Test
    fun aFailedStatusWithRecognisedTextLandsAfterAResultWriteParkedInItsCommit() = runGated {
        val aCommits = gate("${OcrStatus.DONE}:$DOCUMENT_ID")
        val a = startResultWrite("A")
        runCurrent()
        a.cancel()
        startStatusWrite("B", OcrStatus.FAILED)
        runCurrent()

        assertEquals("B has not entered the DAO while A holds the lock", emptyList<String>(), calls)

        aCommits.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("DONE:$DOCUMENT_ID", "FAILED:$DOCUMENT_ID"), calls)
        assertEquals("B", texts[DOCUMENT_ID])
    }

    /** AC2: a new run's PROCESSING follows the earlier DONE, never the reverse, and clears its text. */
    @Test
    fun processingFromANewRunFollowsTheEarlierResultAndClearsItsText() = runGated {
        val aCommits = gate("${OcrStatus.DONE}:$DOCUMENT_ID")
        startResultWrite("A")
        runCurrent()
        startStatusWrite(null, OcrStatus.PROCESSING)
        runCurrent()

        assertEquals(emptyList<String>(), calls)

        aCommits.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("DONE:$DOCUMENT_ID", "PROCESSING:$DOCUMENT_ID"), calls)
        assertNull(texts[DOCUMENT_ID])
        assertEquals(listOf(true), clearedAnalysis)
    }

    /** AC3: the call reaches the check under a free lock with its caller cancelled. */
    @Test
    fun aStatusWriteWhoseCallerIsAlreadyCancelledWritesNothingWhenTheLockIsFree() = runGated {
        var reachedTheCall = false
        var thrown: Throwable? = null
        launch {
            currentCoroutineContext().cancel()
            reachedTheCall = true
            try {
                ocrState.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED)
            } catch (failure: Throwable) {
                thrown = failure
                throw failure
            }
        }
        advanceUntilIdle()

        assertTrue("the coroutine ran up to the call", reachedTheCall)
        assertTrue("the call itself reported the cancellation", thrown is CancellationException)
        assertEquals(emptyList<String>(), calls)
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    /** AC3 and AC5: cancelled while it waits behind a result write; nothing written, lock released. */
    @Test
    fun aStatusWriteCancelledWhileItWaitsForTheDocumentWritesNothing() = runGated {
        val aCommits = gate("${OcrStatus.DONE}:$DOCUMENT_ID")
        startResultWrite("A")
        runCurrent()
        val b = startStatusWrite(null, OcrStatus.FAILED)
        runCurrent()
        b.cancel()
        runCurrent()
        aCommits.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("DONE:$DOCUMENT_ID"), calls)
        assertEquals("A", texts[DOCUMENT_ID])
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    /** AC4: a status write for another document does not wait for this document's writes. */
    @Test
    fun statusWritesForDifferentDocumentsDoNotWaitForEachOther() = runGated {
        gate("${OcrStatus.DONE}:$DOCUMENT_ID")
        startResultWrite("A")
        startStatusWrite(null, OcrStatus.PROCESSING, OTHER_DOCUMENT_ID)
        runCurrent()
        assertEquals(listOf("PROCESSING:$OTHER_DOCUMENT_ID"), calls)

        startStatusWrite(null, OcrStatus.PROCESSING, THIRD_DOCUMENT_ID)
        runCurrent()
        assertEquals(listOf("PROCESSING:$OTHER_DOCUMENT_ID", "PROCESSING:$THIRD_DOCUMENT_ID"), calls)
    }

    /** AC4: a status write parked in its DAO call does not hold up another document's status. */
    @Test
    fun aParkedStatusWriteDoesNotHoldUpAnotherDocument() = runGated {
        gate("${OcrStatus.PROCESSING}:$DOCUMENT_ID")
        val parked = startStatusWrite(null, OcrStatus.PROCESSING)
        startStatusWrite(null, OcrStatus.NO_TEXT, OTHER_DOCUMENT_ID)
        runCurrent()

        assertEquals(listOf("PROCESSING:$DOCUMENT_ID", "NO_TEXT:$OTHER_DOCUMENT_ID"), calls)
        assertFalse(parked.isCompleted)
    }

    /** AC5: a DAO failure releases the lock; the next write for the document completes. */
    @Test
    fun theLockIsReleasedAfterAStatusWriteFails() = runGated {
        failingCalls += "${OcrStatus.FAILED}:$DOCUMENT_ID"
        var failure: Throwable? = null
        launch {
            failure = runCatching { ocrState.updateOcrStatus(DOCUMENT_ID, null, OcrStatus.FAILED) }
                .exceptionOrNull()
        }
        advanceUntilIdle()
        assertTrue(failure is IllegalStateException)
        assertEquals(0, ocrState.resultWriteLockEntries())

        assertTheNextWriteCompletes()
    }

    /** AC5: a status write cancelled inside its DAO call releases the lock. */
    @Test
    fun theLockIsReleasedAfterAStatusWriteIsCancelledInsideItsDaoCall() = runGated {
        gate("${OcrStatus.PROCESSING}:$DOCUMENT_ID")
        val parked = startStatusWrite(null, OcrStatus.PROCESSING)
        runCurrent()
        assertEquals(1, ocrState.resultWriteLockEntries())
        parked.cancel()
        advanceUntilIdle()
        assertTrue(parked.isCancelled)
        assertEquals(0, ocrState.resultWriteLockEntries())

        assertTheNextWriteCompletes()
    }

    private fun TestScope.assertTheNextWriteCompletes() {
        val next = startStatusWrite(null, OcrStatus.NO_TEXT)
        advanceUntilIdle()
        assertTrue(next.isCompleted && !next.isCancelled)
        assertEquals("NO_TEXT:$DOCUMENT_ID", calls.last())
        assertEquals(0, ocrState.resultWriteLockEntries())
    }

    private fun TestScope.startStatusWrite(
        text: String?,
        status: OcrStatus,
        documentId: Long = DOCUMENT_ID
    ): Job = launch { ocrState.updateOcrStatus(documentId, text, status) }

    private fun TestScope.startResultWrite(label: String, documentId: Long = DOCUMENT_ID): Job = launch {
        ocrState.updateOcrSuccessWithArtifact(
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
                layoutJson = null,
                extractedTextSnapshot = null
            )
        )
    }

    private fun gate(call: String) = CompletableDeferred<Unit>().also { gates[call] = it }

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
        const val OTHER_DOCUMENT_ID = 8L
        const val THIRD_DOCUMENT_ID = 9L
    }
}
