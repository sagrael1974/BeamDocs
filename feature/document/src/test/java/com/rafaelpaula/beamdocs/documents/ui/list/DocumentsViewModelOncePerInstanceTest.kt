package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Characterization of the work [DocumentsViewModel] starts once per instance (maintainability
 * plan F1, criterion 7). F2 may move this work elsewhere; until then one instance runs it once.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModelOncePerInstanceTest {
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
    fun `prewarming the full library starts one collector however often it is called`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(documents()))
        runCurrent()
        try {
            val before = activeChildren(viewModel)

            viewModel.prewarmFullLibraryState()
            runCurrent()
            val afterFirst = activeChildren(viewModel)
            viewModel.prewarmFullLibraryState()
            viewModel.prewarmFullLibraryState()
            runCurrent()

            assertEquals(1, (afterFirst - before).size)
            assertEquals(afterFirst, activeChildren(viewModel))
        } finally {
            stopViewModel(viewModel)
        }
    }

    @Test
    fun `startup maintenance runs once per instance however often the list is entered`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(documents())
        val thumbnailRepairScheduler = FakeThumbnailRepairScheduler()
        val viewModel = createDocumentsViewModel(
            dispatcher,
            repository,
            thumbnailRepairScheduler = thumbnailRepairScheduler
        )

        advanceUntilIdle()
        assertEquals(1, repository.expiredDraftSelectionCallCount)
        assertEquals(1, thumbnailRepairScheduler.enqueueCallCount)

        viewModel.enterTopLevel(DocumentsTopLevelMode.Folders)
        viewModel.enterTopLevel(DocumentsTopLevelMode.Favorites)
        viewModel.enterDocumentList(DocumentListFilter.ALL)
        viewModel.enterTopLevel(DocumentsTopLevelMode.Home)
        advanceUntilIdle()

        assertEquals(1, repository.expiredDraftSelectionCallCount)
        assertEquals(1, thumbnailRepairScheduler.enqueueCallCount)
    }

    /**
     * The prewarm collector keeps the date context ticking towards each midnight, so runTest would
     * never go idle; a test that starts it cancels the ViewModel scope, even when an assertion fails.
     */
    private fun stopViewModel(viewModel: DocumentsViewModel) {
        viewModel.viewModelScope.cancel()
    }

    /** Direct children of the ViewModel scope; a prewarm collector is one of them. */
    private fun activeChildren(viewModel: DocumentsViewModel): Set<Job> =
        viewModel.viewModelScope.coroutineContext.job.children.filter { it.isActive }.toSet()

    private fun documents() = listOf(
        viewModelTestDocument(id = 1L, thumbnailRef = null),
        viewModelTestDocument(id = 2L, thumbnailRef = null)
    )
}
