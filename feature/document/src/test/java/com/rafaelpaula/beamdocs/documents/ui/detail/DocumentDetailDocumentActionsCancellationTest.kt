package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * A detail action whose caller is cancelled is not a failed action: it shows no error, logs no
 * non-fatal and hands the cancellation on. A cancellation that is not the caller's stays a failure.
 *
 * Every collaborator cancels the caller and then fails, which is what a cancelled screen sees from
 * a repository whose database call was interrupted.
 */
class DocumentDetailDocumentActionsCancellationTest {

    private lateinit var caller: Job
    private val errorTracker: ErrorTracker = mock()
    private val events = DocumentDetailEventEmitter()

    private val actions = DocumentDetailDocumentActions(
        repository = cancellingTheCaller(),
        smartOrganization = cancellingTheCaller(),
        pdfCommands = cancellingTheCaller(),
        deleteDocument = cancellingTheCaller(),
        errorTracker = errorTracker
    )

    @Test
    fun `a cancelled favorite toggle reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.toggleFavorite(events, DOCUMENT, isFavorite = true) }
        caller.join()

        assertCancelledSilently(received)
    }

    /** F18: the write finished, but the screen that asked is gone, so no "Oznaczono jako ważny". */
    @Test
    fun `a favorite write that completes for a cancelled caller says nothing`() = runTest {
        val repository: DocumentCommands = mock(defaultAnswer = { caller.cancel(); Unit })
        val actions = DocumentDetailDocumentActions(
            repository = repository,
            smartOrganization = mock(),
            pdfCommands = mock(),
            deleteDocument = mock<DeleteDocumentUseCase>(),
            errorTracker = errorTracker
        )
        val received = collectEvents()

        caller = launch { actions.toggleFavorite(events, DOCUMENT, isFavorite = true) }
        caller.join()

        verify(repository).updateFavorite(DOCUMENT.id, true)
        assertCancelledSilently(received)
    }

    @Test
    fun `a cancelled rename reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.rename(events, DOCUMENT, "Invoice") }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a cancelled type change reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.changeDocumentType(events, DOCUMENT, DocumentType.INVOICE) }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a cancelled A4 copy clears its progress and reports nothing`() = runTest {
        val received = collectEvents()
        val processing = mutableListOf<Boolean>()

        caller = launch { actions.createA4Copy(events, DOCUMENT.id) { processing += it } }
        caller.join()

        assertCancelledSilently(received)
        assertEquals(listOf(true, false), processing)
    }

    @Test
    fun `a cancelled delete neither leaves nor reports`() = runTest {
        val received = collectEvents()

        caller = launch { actions.delete(DOCUMENT) }
        caller.join()

        assertCancelledSilently(received)
    }

    /** A deletion that completes after its caller was cancelled hands the cancellation on. */
    @Test
    fun `a delete that completes for a cancelled caller returns no outcome`() = runTest {
        val actions = DocumentDetailDocumentActions(
            repository = mock(),
            smartOrganization = mock(),
            pdfCommands = mock(),
            deleteDocument = mock(defaultAnswer = { caller.cancel(); Unit }),
            errorTracker = errorTracker
        )
        var result: DocumentDeleteResult? = null

        caller = launch { result = actions.delete(DOCUMENT) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull("outcome for a cancelled caller", result)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    /** A failure still leaves; a cancelled caller has no screen left to leave. */
    @Test
    fun `a cancelled orphan delete does not leave`() = runTest {
        val received = collectEvents()

        caller = launch { actions.deleteOrphan(events, DOCUMENT.id) }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a foreign cancellation in a favorite toggle is reported as a failure`() = runTest {
        val repository: DocumentCommands = mock()
        whenever(repository.updateFavorite(any(), any())).thenThrow(CancellationException("someone else's"))
        val actions = DocumentDetailDocumentActions(
            repository = repository,
            smartOrganization = mock(),
            pdfCommands = mock(),
            deleteDocument = mock<DeleteDocumentUseCase>(),
            errorTracker = errorTracker
        )
        val received = collectEvents()

        actions.toggleFavorite(events, DOCUMENT, isFavorite = true)

        assertEquals(listOf(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed)), received)
        verify(errorTracker).logNonFatal(any(), anyOrNull())
    }

    /** `podglad-b-more` P4-AC3: a type write that fails says "save failed", not "saved", and learns nothing. */
    @Test
    fun `a failed type change shows the save error and records no correction`() = runTest {
        val repository: DocumentCommands = mock()
        whenever(repository.updateManualDocumentType(any(), any())).thenThrow(IllegalStateException("synthetic"))
        val smartOrganization: DocumentSmartOrganizationCommands = mock()
        val actions = DocumentDetailDocumentActions(
            repository = repository,
            smartOrganization = smartOrganization,
            pdfCommands = mock(),
            deleteDocument = mock<DeleteDocumentUseCase>(),
            errorTracker = errorTracker
        )
        val received = collectEvents()

        actions.changeDocumentType(events, DOCUMENT, DocumentType.INVOICE)

        verify(repository).updateManualDocumentType(DOCUMENT.id, DocumentType.INVOICE)
        assertEquals(listOf(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed)), received)
        verify(smartOrganization, never()).recordDocumentTypeCorrectionIfAvailable(any(), any())
    }

    private fun TestScope.collectEvents(): List<DocumentDetailEvent> {
        val received = mutableListOf<DocumentDetailEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }
        return received
    }

    private fun assertCancelledSilently(received: List<DocumentDetailEvent>) {
        assertTrue(caller.isCancelled)
        assertEquals(emptyList<DocumentDetailEvent>(), received)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    private inline fun <reified T : Any> cancellingTheCaller(): T = mock(defaultAnswer = {
        caller.cancel()
        throw IllegalStateException("db closed")
    })

    private companion object {
        val DOCUMENT = DocumentDetailUiModel(
            id = 10L,
            fileName = "document.pdf",
            displayName = "Document",
            formattedDate = "01 Mar 2026, 10:00",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "pdf:11111111-1111-4111-8111-111111111111",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        )
    }
}
