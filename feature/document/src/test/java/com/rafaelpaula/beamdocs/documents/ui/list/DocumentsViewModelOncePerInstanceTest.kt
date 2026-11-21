package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
 * plan F1, criterion 7). Startup maintenance is no longer one of them: since F4 the app shell runs
 * it once per process after the library has stayed visible and active, so the list schedules none.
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
    fun `the list schedules no startup maintenance however often it is entered`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(documents())
        val viewModel = createDocumentsViewModel(dispatcher, repository)

        // Well past the maintenance delay: nothing the list owns is waiting for it.
        advanceTimeBy(STARTUP_MAINTENANCE_WINDOW_MS)
        advanceUntilIdle()
        DocumentsTopLevelMode.entries.forEach { mode -> viewModel.enterTopLevel(mode) }
        DocumentListFilter.entries.forEach { filter -> viewModel.enterDocumentList(filter) }
        advanceTimeBy(STARTUP_MAINTENANCE_WINDOW_MS)
        advanceUntilIdle()

        assertEquals(0, repository.expiredCacheCleanupCallCount)
        assertEquals(0, repository.expiredDraftSelectionCallCount)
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

private const val STARTUP_MAINTENANCE_WINDOW_MS = 10_000L
