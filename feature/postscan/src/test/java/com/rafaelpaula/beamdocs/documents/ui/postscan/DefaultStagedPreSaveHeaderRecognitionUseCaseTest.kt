package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import timber.log.Timber
import java.io.IOException

/**
 * The four `presave_header_staged_*` events are the reason this use case survived the move of the
 * readable-copy handling into the recogniser, so they are what this test pins.
 */
class DefaultStagedPreSaveHeaderRecognitionUseCaseTest {

    private val logs = RecordingTree()

    @Before
    fun setUp() {
        Timber.plant(logs)
    }

    @After
    fun tearDown() {
        Timber.uprootAll()
    }

    @Test
    fun `a session without a staged ref is no signal and never reaches the recognizer`() = runTest {
        val recognizer = FakeRecognizer()

        val result = useCase(recognizer).invoke(SESSION_ID, stagedPdfRef = null, createdAtMillis = 1L)

        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, result.status)
        assertEquals(emptyList<ArtifactRef>(), recognizer.calls)
        assertTrue("no run started, so no event at all", logs.events.isEmpty())
    }

    @Test
    fun `a ready result is reported as done with its band and source`() = runTest {
        val recognizer = FakeRecognizer(
            PreSaveHeaderRecognitionResult(
                status = PreSaveHeaderRecognitionStatus.READY,
                documentType = "INVOICE",
                confidenceBand = PreSaveHeaderConfidenceBand.HIGH
            )
        )

        val result = useCase(recognizer).invoke(SESSION_ID, STAGED_REF, createdAtMillis = 1L)

        assertEquals(PreSaveHeaderRecognitionStatus.READY, result.status)
        assertEquals(listOf<ArtifactRef>(STAGED_REF), recognizer.calls)
        assertEquals(
            listOf("presave_header_staged_started", "presave_header_staged_done"),
            logs.events
        )
        val done = logs.lines.last()
        assertTrue(done, done.contains("status=ready"))
        assertTrue(done, done.contains("confidenceBand=high"))
        assertTrue(done, done.contains("source=staged"))
        assertTrue(done, done.contains("durationMs="))
    }

    @Test
    fun `a no signal result keeps its own event`() = runTest {
        val recognizer = FakeRecognizer(
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
        )

        val result = useCase(recognizer).invoke(SESSION_ID, STAGED_REF, createdAtMillis = 1L)

        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, result.status)
        assertEquals(
            listOf("presave_header_staged_started", "presave_header_staged_no_signal"),
            logs.events
        )
    }

    @Test
    fun `a recognizer failure is failed, not a thrown error`() = runTest {
        val recognizer = FakeRecognizer(error = IOException("boom"))

        val result = useCase(recognizer).invoke(SESSION_ID, STAGED_REF, createdAtMillis = 1L)

        assertEquals(PreSaveHeaderRecognitionStatus.FAILED, result.status)
        assertEquals(
            listOf("presave_header_staged_started", "presave_header_staged_failed"),
            logs.events
        )
    }

    @Test
    fun `the caller's cancellation propagates and reports no terminal event`() = runTest {
        lateinit var caller: Job
        val recognizer = FakeRecognizer(
            error = CancellationException("cancelled"),
            beforeFailure = { caller.cancel() }
        )

        caller = launch { useCase(recognizer).invoke(SESSION_ID, STAGED_REF, createdAtMillis = 1L) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(listOf("presave_header_staged_started"), logs.events)
        assertFalse(logs.events.any { it.endsWith("_failed") })
    }

    /** A cancellation that is not the caller's is a recognition that failed, not a stopped one. */
    @Test
    fun `a foreign cancellation is a failed recognition`() = runTest {
        val recognizer = FakeRecognizer(error = CancellationException("someone else's"))

        val result = useCase(recognizer).invoke(SESSION_ID, STAGED_REF, createdAtMillis = 1L)

        assertEquals(PreSaveHeaderRecognitionStatus.FAILED, result.status)
        assertEquals(
            listOf("presave_header_staged_started", "presave_header_staged_failed"),
            logs.events
        )
    }

    private fun useCase(recognizer: PreSaveHeaderRecognizer) =
        DefaultStagedPreSaveHeaderRecognitionUseCase(
            recognizer = recognizer,
            privacyLogger = PrivacyLogger()
        )

    private class FakeRecognizer(
        private val result: PreSaveHeaderRecognitionResult = PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.NO_SIGNAL
        ),
        private val error: Throwable? = null,
        private val beforeFailure: () -> Unit = {}
    ) : PreSaveHeaderRecognizer {
        val calls = mutableListOf<ArtifactRef>()

        override suspend fun recognize(
            ref: ArtifactRef,
            createdAtMillis: Long
        ): PreSaveHeaderRecognitionResult {
            calls += ref
            error?.let {
                beforeFailure()
                throw it
            }
            return result
        }
    }

    /** Captures what [PrivacyLogger] emitted; the code is the part before the metadata. */
    private class RecordingTree : Timber.Tree() {
        val lines = mutableListOf<String>()
        val events: List<String>
            get() = lines.map { it.substringAfter("privacy_event=").substringBefore(" ") }

        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            lines += message
        }
    }

    private companion object {
        const val SESSION_ID = "session-1"
        val STAGED_REF = StagedPdfRef(ArtifactId("33333333-3333-4333-8333-333333333333"))
    }
}
