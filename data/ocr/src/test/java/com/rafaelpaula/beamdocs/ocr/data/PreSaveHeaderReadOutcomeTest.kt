package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class PreSaveHeaderReadOutcomeTest {

    @Test
    fun `success passes the recognised result through untouched`() {
        val recognised = PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.READY,
            documentType = "INVOICE",
            confidenceBand = PreSaveHeaderConfidenceBand.HIGH
        )

        val result = PreSaveHeaderReadOutcome.of(ArtifactReadResult.Success(recognised))

        assertSame(recognised, result)
    }

    @Test
    fun `missing artifact is no signal`() {
        val result = PreSaveHeaderReadOutcome.of(ArtifactReadResult.Missing)

        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, result.status)
    }

    @Test
    fun `unreadable artifact is no signal`() {
        val result = PreSaveHeaderReadOutcome.of(
            ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE)
        )

        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, result.status)
    }

    @Test
    fun `every other read failure is no signal too`() {
        val statuses = listOf(
            ArtifactFailure.IO_ERROR,
            ArtifactFailure.ACCESS_DENIED,
            ArtifactFailure.OUT_OF_SPACE
        ).map { PreSaveHeaderReadOutcome.of(ArtifactReadResult.Failed(it)).status }

        assertEquals(List(3) { PreSaveHeaderRecognitionStatus.NO_SIGNAL }, statuses)
    }

    @Test
    fun `a read that throws is failed`() = runTest {
        val result = PreSaveHeaderReadOutcome.of { throw IOException("boom") }

        assertEquals(PreSaveHeaderRecognitionStatus.FAILED, result.status)
    }

    @Test
    fun `cancellation is rethrown instead of becoming a status`() = runTest {
        try {
            PreSaveHeaderReadOutcome.of { throw CancellationException("cancelled") }
            fail("expected the cancellation to propagate")
        } catch (cancellation: CancellationException) {
            assertEquals("cancelled", cancellation.message)
        }
    }

    @Test
    fun `a successful read is mapped through the suspending entry point as well`() = runTest {
        val recognised = PreSaveHeaderRecognitionResult(
            status = PreSaveHeaderRecognitionStatus.NO_SIGNAL
        )

        val result = PreSaveHeaderReadOutcome.of { ArtifactReadResult.Success(recognised) }

        assertSame(recognised, result)
    }
}
