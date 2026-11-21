package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.PreSaveHeaderRecognitionSource
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/**
 * The final header recognition ends in a state the review can show. A cancellation that is not the
 * coordinator's own is a failed recognition; before, it ended the job silently and left the review
 * showing a recognition that would never finish.
 */
class PreSaveHeaderRecognitionCoordinatorTest {

    private val errorTracker: ErrorTracker = mock()

    @Test
    fun `a foreign cancellation ends as a failed recognition`() = runTest {
        val coordinator = coordinator(FakePdfAccess { throw CancellationException("someone else's") })

        coordinator.start(backgroundScope, PENDING_DOCUMENT)
        runCurrent()

        assertEquals(PreSaveHeaderRecognitionStatus.FAILED, coordinator.state.value.status)
        assertEquals(PreSaveHeaderRecognitionSource.FINAL, coordinator.state.value.source)
        verify(errorTracker).logNonFatal(any(), anyOrNull())
    }

    @Test
    fun `a recognition the coordinator stops is not a failure`() = runTest {
        val coordinator = coordinator(FakePdfAccess { awaitCancellation() })

        coordinator.start(backgroundScope, PENDING_DOCUMENT)
        runCurrent()
        coordinator.cancel(resetState = false)
        runCurrent()

        assertEquals(PreSaveHeaderRecognitionStatus.RUNNING, coordinator.state.value.status)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    private fun coordinator(pdfAccess: DocumentPdfAccess) = PreSaveHeaderRecognitionCoordinator(
        pdfCommands = mock(),
        errorTracker = errorTracker,
        privacyLogger = PrivacyLogger(),
        pdfAccess = pdfAccess,
        clock = SystemDefaultZoneClock
    )

    private class FakePdfAccess(
        private val onSelect: suspend () -> SelectedDocumentPdf?
    ) : DocumentPdfAccess {
        override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose) = onSelect()
        override suspend fun revisionSnapshot(documentId: Long) = error("not used")
        override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? = error("not used")
        override suspend fun <T> withPdf(documentId: Long, purpose: DocumentPdfPurpose, block: suspend (File) -> T) =
            error("not used")
    }

    private companion object {
        val PENDING_DOCUMENT = DocumentDetailUiModel(
            id = 10L,
            fileName = "document.pdf",
            displayName = "Document",
            formattedDate = "01 Mar 2026, 10:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            pdfRef = DocumentPdfRef(ArtifactId("11111111-1111-4111-8111-111111111111")),
            isPending = true
        )
    }
}
