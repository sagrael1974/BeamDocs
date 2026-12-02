package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * The preview asks for thumbnails only while Start collects it (Security and Privacy, readable
 * caches): an unobserved preview starts no decryption, and a card Start shows after the return
 * asks for its own thumbnail as before.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomePreviewThumbnailGateTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `an unobserved preview asks for no thumbnail and the card asks once Start shows it`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(document(1L, ref = null)))
        val viewModel = prewarmedViewModel(repository)
        leaveStart(viewModel)
        advanceTimeBy(6_000)
        runCurrent()

        repository.documents.value = listOf(document(2L, ref = NEW_REF)) + repository.documents.value
        runCurrent()

        assertEquals(0, repository.resolveCallCount)
        val atReturn = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals(listOf(2L, 1L), atReturn.documents.map { it.id })
        assertEquals(NEW_REF, atReturn.documents.first().thumbnailRef)

        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        // The card on screen asks for its thumbnail, as on any first composition.
        viewModel.requestThumbnail(2L, NEW_REF)
        runCurrent()
        repository.completeResolve(NEW_REF, NEW_PATH)
        runCurrent()

        assertEquals(listOf(NEW_REF), repository.resolveRequests)
        val shown = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals(NEW_PATH, shown.documents.first { it.id == 2L }.thumbnailUri)
    }

    @Test
    fun `leaving Start between the read and the request asks for no thumbnail`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(document(1L, ref = null)))
        val viewModel = prewarmedViewModel(repository)
        val start = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        // The new read is already on its way when the last collector leaves.
        repository.documents.value = listOf(document(2L, ref = NEW_REF)) + repository.documents.value
        start.cancel()
        runCurrent()

        assertEquals(0, repository.resolveCallCount)
        val mapped = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals(listOf(2L, 1L), mapped.documents.map { it.id })
    }

    @Test
    fun `an observed preview still resolves its new thumbnails before it is emitted`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(listOf(document(1L, ref = null)))
        val viewModel = prewarmedViewModel(repository)
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        repository.documents.value = listOf(document(2L, ref = NEW_REF)) + repository.documents.value
        runCurrent()
        repository.completeResolve(NEW_REF, NEW_PATH)
        runCurrent()

        assertEquals(listOf(NEW_REF), repository.resolveRequests)
        val shown = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals(NEW_PATH, shown.documents.first().thumbnailUri)
    }

    @Test
    fun `a late preview read with the old ref does not keep the new thumbnail from the visible list`() =
        runTest(dispatcher) {
            val recent = MutableSharedFlow<List<DocumentItem>>(replay = 1)
            val repository = FakeDocumentsRepository(listOf(document(1L, ref = OLD_REF)))
            repository.recentSource = recent
            recent.emit(repository.documents.value)
            val viewModel = prewarmedViewModel(repository)
            leaveStart(viewModel)
            val list = backgroundScope.launch { viewModel.uiState.collect {} }
            // Past the library's search debounce, so the visible list has its first result.
            advanceTimeBy(1_000)
            runCurrent()
            check(viewModel.uiState.value is DocumentsUiState.Success) { "The list had no result" }

            // The library reads the new ref first and its card asks for it.
            repository.documents.value = listOf(document(1L, ref = NEW_REF))
            runCurrent()
            viewModel.requestThumbnail(1L, NEW_REF)
            runCurrent()
            // The preview's read from before the change arrives late, then the resolve ends.
            recent.emit(listOf(document(1L, ref = OLD_REF)))
            runCurrent()
            repository.completeResolve(NEW_REF, NEW_PATH)
            runCurrent()
            recent.emit(repository.documents.value)
            runCurrent()

            val library = viewModel.uiState.value as DocumentsUiState.Success
            assertEquals(NEW_PATH, library.documents.single().thumbnailUri)
            list.cancel()
        }

    @Test
    fun `before the library prewarm a document added while Start was away keeps the thumbnail its card asks for`() =
        runTest(dispatcher) {
            val repository = FakeDocumentsRepository(listOf(document(1L, ref = null)))
            // Start was left before its first reveal, so the library was never prewarmed.
            val viewModel = endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository))
            leaveStart(viewModel)

            repository.documents.value = listOf(document(2L, ref = NEW_REF)) + repository.documents.value
            runCurrent()
            assertEquals(0, repository.resolveCallCount)

            backgroundScope.launch { viewModel.homeUiState.collect {} }
            runCurrent()
            viewModel.requestThumbnail(2L, NEW_REF)
            runCurrent()
            repository.completeResolve(NEW_REF, NEW_PATH)
            runCurrent()

            val shown = viewModel.homeUiState.value as DocumentsUiState.Success
            assertEquals(NEW_PATH, shown.documents.first { it.id == 2L }.thumbnailUri)
        }

    private fun TestScope.prewarmedViewModel(repository: FakeDocumentsRepository): DocumentsViewModel =
        endWithTest(createDocumentsViewModel(dispatcher = dispatcher, repository = repository)).also {
            it.prewarmFullLibraryState()
        }

    private fun TestScope.leaveStart(viewModel: DocumentsViewModel) {
        val start = backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        // A thumbnail the preview asked for holds it at most this long.
        advanceTimeBy(PREVIEW_THUMBNAIL_WAIT_MILLIS)
        runCurrent()
        check(viewModel.homeUiState.value is DocumentsUiState.Success) { "Start had no result" }
        start.cancel()
        runCurrent()
    }

    private fun document(id: Long, ref: String?): DocumentItem = viewModelTestDocument(id = id, thumbnailRef = ref)

    private companion object {
        const val OLD_REF = "secure/old.bdthumb"
        const val NEW_REF = "secure/new.bdthumb"
        const val NEW_PATH = "cache/new.jpg"
    }
}
