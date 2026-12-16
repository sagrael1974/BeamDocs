package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * `podglad-b-favourite` row 8: a saved favourite toggle in Detail says what happened, in the past tense,
 * through the ordinary message event; a failed one keeps today's error and nothing else.
 */
class DocumentDetailFavoriteMessageTest {

    private val repository: DocumentCommands = mock()
    private val errorTracker: ErrorTracker = mock()
    private val events = DocumentDetailEventEmitter()
    private val actions = DocumentDetailDocumentActions(
        repository = repository,
        smartOrganization = mock(),
        pdfCommands = mock(),
        deleteDocument = mock<DeleteDocumentUseCase>(),
        errorTracker = errorTracker
    )

    @Test
    fun `marking writes the flag and says it was marked once`() = runTest {
        val received = collectEvents()

        actions.toggleFavorite(events, DOCUMENT, isFavorite = true)

        verify(repository).updateFavorite(DOCUMENT.id, true)
        assertEquals(listOf(DocumentDetailEvent.ShowMessage(R.string.favorite_marked_message)), received)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    @Test
    fun `unmarking writes the flag and says it was removed once`() = runTest {
        val received = collectEvents()

        actions.toggleFavorite(events, DOCUMENT, isFavorite = false)

        verify(repository).updateFavorite(DOCUMENT.id, false)
        assertEquals(listOf(DocumentDetailEvent.ShowMessage(R.string.favorite_unmarked_message)), received)
    }

    @Test
    fun `a failed write shows only the save error`() = runTest {
        whenever(repository.updateFavorite(any(), any())).thenThrow(IllegalStateException("db closed"))
        val received = collectEvents()

        actions.toggleFavorite(events, DOCUMENT, isFavorite = true)

        assertEquals(listOf(DocumentDetailEvent.ShowError(R.string.error_save_changes_failed)), received)
        verify(errorTracker).logNonFatal(any(), anyOrNull())
    }

    /** Code review: a quick second tap on the star asks for the same value; it must not write or speak twice. */
    @Test
    fun `a toggle while the previous write runs is dropped`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.stub { onBlocking { updateFavorite(any(), any()) } doSuspendableAnswer { gate.await() } }
        val received = collectEvents()

        val first = launch { actions.toggleFavorite(events, DOCUMENT, isFavorite = true) }
        runCurrent()
        actions.toggleFavorite(events, DOCUMENT, isFavorite = true)
        gate.complete(Unit)
        first.join()
        actions.toggleFavorite(events, DOCUMENT, isFavorite = false)

        verify(repository, times(1)).updateFavorite(DOCUMENT.id, true)
        verify(repository, times(1)).updateFavorite(DOCUMENT.id, false)
        assertEquals(
            listOf(
                DocumentDetailEvent.ShowMessage(R.string.favorite_marked_message),
                DocumentDetailEvent.ShowMessage(R.string.favorite_unmarked_message)
            ),
            received
        )
    }

    private fun TestScope.collectEvents(): List<DocumentDetailEvent> {
        val received = mutableListOf<DocumentDetailEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }
        return received
    }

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
