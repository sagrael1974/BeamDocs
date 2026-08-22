package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfPageOpenResult
import com.rafaelpaula.beamdocs.core.file.PdfPageRenderPriority
import com.rafaelpaula.beamdocs.core.file.PdfPageRepository
import com.rafaelpaula.beamdocs.core.file.PdfPageResult
import com.rafaelpaula.beamdocs.core.file.PdfPageWarmup
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class)
class PdfPageWarmupCoordinatorTest {
    private val dispatcher = StandardTestDispatcher()
    private val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `warming the same document twice while active opens the session once`() = runTest(dispatcher) {
        val repository = pageRepository()
        val documents = documentsRepository(10L)
        val coordinator = PdfPageWarmupCoordinator(PdfPageWarmup(repository, dispatchers), documents, dispatchers)

        // Second call lands while the first job is still active -> guarded out.
        coordinator.warmUpFirstPage(10L, targetWidthPx = 1100)
        coordinator.warmUpFirstPage(10L, targetWidthPx = 1100)
        runCurrent()

        verify(repository, times(1)).openDocument(10L, "uri-10")
        verify(repository, times(1))
            .renderPage(10L, 0, 1100, PdfPageRenderPriority.DELAYED_PRELOAD)
    }

    @Test
    fun `warming a different document cancels the previous warm-up`() = runTest(dispatcher) {
        val repository = pageRepository()
        val documents = documentsRepository(10L, 20L)
        val coordinator = PdfPageWarmupCoordinator(PdfPageWarmup(repository, dispatchers), documents, dispatchers)

        coordinator.warmUpFirstPage(10L, targetWidthPx = 1100)
        // Superseded before it ran: A is cancelled, B takes the single session.
        coordinator.warmUpFirstPage(20L, targetWidthPx = 1100)
        runCurrent()

        verify(documents, never()).getDocumentSnapshot(10L, false)
        verify(repository, never()).openDocument(10L, "uri-10")
        verify(repository, times(1)).openDocument(20L, "uri-20")
    }

    @Test
    fun `missing document ends the warm-up without opening a session`() = runTest(dispatcher) {
        val repository = pageRepository()
        val documents = mock<DocumentsRepository> {
            onBlocking { getDocumentSnapshot(30L, false) } doReturn null
        }
        val coordinator = PdfPageWarmupCoordinator(PdfPageWarmup(repository, dispatchers), documents, dispatchers)

        coordinator.warmUpFirstPage(30L, targetWidthPx = 1100)
        runCurrent()

        verify(repository, never()).openDocument(any(), any(), any())
    }

    private fun pageRepository(): PdfPageRepository = mock {
        onBlocking { openDocument(any(), any(), any()) } doReturn
            PdfPageOpenResult.Success(pageCount = 1, reusedSession = false)
        onBlocking { renderPage(any(), any(), any(), any()) } doReturn
            PdfPageResult.Error(0, PdfViewerPageRenderError.RENDER_FAILED)
    }

    private fun documentsRepository(vararg ids: Long): DocumentsRepository = mock {
        ids.forEach { id ->
            onBlocking { getDocumentSnapshot(id, false) } doReturn documentItem(id)
        }
    }

    @Test
    fun `document without a resolved path ends the warm-up without opening a session`() = runTest(dispatcher) {
        val repository = pageRepository()
        val documents = mock<DocumentsRepository> {
            onBlocking { getDocumentSnapshot(40L, false) } doReturn
                documentItem(40L).copy(pdfPath = null, isFileAvailable = false)
        }
        val coordinator = PdfPageWarmupCoordinator(PdfPageWarmup(repository, dispatchers), documents, dispatchers)

        coordinator.warmUpFirstPage(40L, targetWidthPx = 1100)
        runCurrent()

        verify(repository, never()).openDocument(any(), any(), any())
    }

    private fun documentItem(id: Long): DocumentItem = DocumentItem(
        id = id,
        fileName = "document-$id.pdf",
        fileUri = "column-$id",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        // The warm-up opens the path the data layer resolved, never the column value.
        pdfPath = "uri-$id"
    )
}
